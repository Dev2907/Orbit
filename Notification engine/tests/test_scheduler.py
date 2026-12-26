"""Linux integration test. Creates and removes its own PostgreSQL database and IPC queue."""
import ctypes
from concurrent.futures import ThreadPoolExecutor
import os
from pathlib import Path
import secrets
import subprocess
import uuid

ROOT = Path(__file__).resolve().parents[2]
ENGINE = ROOT / "Notification engine"
SCHEMA = ROOT / "Backend/src/main/resources/db/migration/V1__create_core_schema.sql"
libc = ctypes.CDLL(None, use_errno=True)
libc.msgget.argtypes = [ctypes.c_int, ctypes.c_int]
libc.msgget.restype = ctypes.c_int
libc.msgrcv.argtypes = [ctypes.c_int, ctypes.c_void_p, ctypes.c_size_t, ctypes.c_long, ctypes.c_int]
libc.msgrcv.restype = ctypes.c_ssize_t
libc.msgsnd.argtypes = [ctypes.c_int, ctypes.c_void_p, ctypes.c_size_t, ctypes.c_int]
libc.msgsnd.restype = ctypes.c_int
libc.msgctl.argtypes = [ctypes.c_int, ctypes.c_int, ctypes.c_void_p]
IPC_CREAT, IPC_EXCL, IPC_NOWAIT, IPC_RMID = 0o1000, 0o2000, 0o4000, 0


class Message(ctypes.Structure):
    _fields_ = [("type", ctypes.c_long), ("payload", ctypes.c_char * 74)]


def run(args, env, **kwargs):
    result = subprocess.run(args, env=env, text=True, capture_output=True, **kwargs)
    if result.returncode:
        raise RuntimeError(f"{args[0]} exited with {result.returncode}: {result.stderr}")
    return result


def main():
    env = os.environ.copy()
    env.setdefault("PGHOST", "127.0.0.1")
    env.setdefault("PGPORT", "5432")
    env.setdefault("PGUSER", "orbit")
    database = "orbit_scheduler_test_" + uuid.uuid4().hex
    queue = -1
    created = False
    try:
        run(["createdb", database], env)
        created = True
        run(["psql", "-X", "-v", "ON_ERROR_STOP=1", "-d", database, "-f", str(SCHEMA)], env)
        while queue < 0:
            key = secrets.randbelow(0x7ffffffe) + 1
            queue = libc.msgget(key, IPC_CREAT | IPC_EXCL | 0o600)
            if queue < 0 and ctypes.get_errno() != 17:  # EEXIST
                raise OSError(ctypes.get_errno(), "msgget")

        def sql(statement):
            return run(["psql", "-X", "-At", "-v", "ON_ERROR_STOP=1", "-d", database, "-c", statement], env).stdout.strip()

        sql("""
            INSERT INTO users (id, email, username, password_hash)
            VALUES ('00000000-0000-0000-0000-000000000001', 'test@example.com', 'tester', 'test');
            INSERT INTO calendars (id, owner_user_id, name)
            VALUES ('00000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000001', 'Test');
            INSERT INTO tasks (id, calendar_id, created_by_user_id, name, priority)
            SELECT ('00000000-0000-0000-0000-' || lpad(n::text, 12, '0'))::uuid,
                   '00000000-0000-0000-0000-000000000002',
                   '00000000-0000-0000-0000-000000000001', 'Task ' || n, 2
            FROM generate_series(10, 13) n;
            INSERT INTO reminder_jobs (id, user_id, task_id, scheduled_at)
            SELECT ('10000000-0000-0000-0000-' || lpad(n::text, 12, '0'))::uuid,
                   '00000000-0000-0000-0000-000000000001',
                   ('00000000-0000-0000-0000-' || lpad(n::text, 12, '0'))::uuid,
                   CURRENT_TIMESTAMP + CASE WHEN n = 11 THEN INTERVAL '1 day' ELSE INTERVAL '-1 minute' END
            FROM generate_series(10, 13) n;
            UPDATE reminder_jobs SET status = 'CLAIMED', lease_token = gen_random_uuid(),
                lease_expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second', attempt_count = 1
            WHERE task_id IN ('00000000-0000-0000-0000-000000000012', '00000000-0000-0000-0000-000000000013');
            UPDATE reminder_jobs SET attempt_count = 5
            WHERE task_id = '00000000-0000-0000-0000-000000000013';
        """)
        # libpq reads the remaining connection settings from PG* variables.
        env["ORBIT_DB_CONNINFO"] = "dbname=" + database + " connect_timeout=5"
        env["ORBIT_QUEUE_KEY"] = str(key)
        # Concurrent schedulers must claim each due job only once.
        with ThreadPoolExecutor(max_workers=2) as pool:
            list(pool.map(lambda _: run([str(ENGINE / "build/scheduler"), "--once"], env), range(2)))
        messages = []
        while True:
            message = Message()
            size = libc.msgrcv(queue, ctypes.byref(message), 74, 0, IPC_NOWAIT)
            if size < 0:
                if ctypes.get_errno() == 42:  # ENOMSG on Linux
                    break
                raise OSError(ctypes.get_errno(), "msgrcv")
            assert size == 74 and message.type == 1
            payload = ctypes.string_at(ctypes.addressof(message) + ctypes.sizeof(ctypes.c_long), 74)
            messages.append((payload[:36].decode(), payload[37:73].decode()))
        assert {job for job, _ in messages} == {
            "10000000-0000-0000-0000-000000000010",
            "10000000-0000-0000-0000-000000000012",
        }
        assert len(messages) == 2
        for job, token in messages:
            assert sql(f"SELECT lease_token::text FROM reminder_jobs WHERE id = '{job}'") == token
        assert sql("SELECT status FROM reminder_jobs WHERE id = '10000000-0000-0000-0000-000000000011'") == "PENDING"
        assert sql("SELECT status FROM reminder_jobs WHERE id = '10000000-0000-0000-0000-000000000013'") == "FAILED"
        # Give the source tasks the exact reminder times stored in their jobs.
        sql("""
            UPDATE tasks t SET deadline_at = j.scheduled_at + INTERVAL '5 minutes',
                remind_before_minutes = 5
            FROM reminder_jobs j WHERE j.task_id = t.id;
        """)

        def send(job, token):
            message = Message()
            message.type = 1
            payload = job.encode() + b"\0" + token.encode() + b"\0"
            assert len(payload) == 74
            ctypes.memmove(ctypes.addressof(message) + ctypes.sizeof(ctypes.c_long), payload, 74)
            if libc.msgsnd(queue, ctypes.byref(message), 74, IPC_NOWAIT) != 0:
                raise OSError(ctypes.get_errno(), "msgsnd")

        def consume():
            run([str(ENGINE / "build/consumer"), "--once"], env)

        tokens = dict(messages)
        first = "10000000-0000-0000-0000-000000000010"
        second = "10000000-0000-0000-0000-000000000012"
        # A stale token cannot complete a current claim.
        send(first, "00000000-0000-0000-0000-000000000000")
        consume()
        assert sql(f"SELECT status FROM reminder_jobs WHERE id = '{first}'") == "CLAIMED"
        send(first, tokens[first])
        consume()
        assert sql(f"SELECT status FROM reminder_jobs WHERE id = '{first}'") == "COMPLETED"
        assert sql(f"SELECT message FROM notifications WHERE reminder_job_id = '{first}'") == "Task reminder: Task 10"
        # Replaying the same message must not create a duplicate.
        send(first, tokens[first])
        consume()
        assert sql(f"SELECT count(*) FROM notifications WHERE reminder_job_id = '{first}'") == "1"
        # A source archived after dispatch must not generate a notification.
        sql("UPDATE tasks SET archived_at = CURRENT_TIMESTAMP WHERE id = '00000000-0000-0000-0000-000000000012'")
        send(second, tokens[second])
        consume()
        assert sql(f"SELECT status FROM reminder_jobs WHERE id = '{second}'") == "CANCELLED"
        assert sql(f"SELECT count(*) FROM notifications WHERE reminder_job_id = '{second}'") == "0"
        # Exercise the event path through the scheduler and consumer as well.
        sql("""
            INSERT INTO events (id, calendar_id, created_by_user_id, name, starts_at, ends_at, remind_before_minutes)
            VALUES ('20000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000002',
                    '00000000-0000-0000-0000-000000000001', 'Exam',
                    CURRENT_TIMESTAMP - INTERVAL '1 minute', CURRENT_TIMESTAMP + INTERVAL '1 hour', 0);
            INSERT INTO reminder_jobs (id, user_id, event_id, scheduled_at)
            SELECT '10000000-0000-0000-0000-000000000020', '00000000-0000-0000-0000-000000000001',
                   id, starts_at FROM events WHERE id = '20000000-0000-0000-0000-000000000001';
        """)
        run([str(ENGINE / "build/scheduler"), "--once"], env)
        consume()
        assert sql("SELECT message FROM notifications WHERE reminder_job_id = '10000000-0000-0000-0000-000000000020'") == "Event reminder: Exam"
        print("Scheduler and consumer integration tests passed")
    finally:
        if queue >= 0:
            libc.msgctl(queue, IPC_RMID, None)
        if created:
            run(["dropdb", database], env)


if __name__ == "__main__":
    main()
