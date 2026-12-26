# Notification scheduler

The scheduler and consumer use C++17, libpqxx and Linux System V message queues. The scheduler claims due rows in `reminder_jobs`, commits the claims, then sends job IDs and lease tokens to the queue. The consumer validates each claim and creates the in-app notification.

## Build and run

On Ubuntu, install `g++`, `make`, `pkg-config`, `libpqxx-dev` and `libpq-dev`.

```bash
make
export PGPASSWORD=orbit_local_dev
./build/scheduler
```

Run the consumer in a second terminal with the same database settings and OS user.

```bash
export PGPASSWORD=orbit_local_dev
./build/consumer
```

`./build/consumer --once` receives at most one message and exits, including when the queue is empty.

Use `./build/scheduler --once` to claim and dispatch one batch. Stop the continuous process with Ctrl+C or SIGTERM. PostgreSQL must already contain the Orbit schema and reminder jobs.

The default connection targets `127.0.0.1:5432/orbit` as user `orbit`. Set `ORBIT_DB_CONNINFO` to override the libpq connection string. Keep passwords in `PGPASSWORD` or a PostgreSQL password file.

| Setting | Default | Purpose |
| --- | --- | --- |
| `ORBIT_QUEUE_KEY` | `1330790996` | System V queue key, shared by scheduler and consumer |
| `ORBIT_POLL_SECONDS` | 5 | Delay between polls |
| `ORBIT_LEASE_SECONDS` | 60 | Claim lifetime |
| `ORBIT_BATCH_SIZE` | 100 | Maximum jobs per poll |
| `ORBIT_MAX_ATTEMPTS` | 5 | Maximum claims before failure |

The scheduler creates the queue with permissions `0600`. Run the worker under the same OS user and in the same IPC namespace. The queue survives process exits until explicitly removed or the host reboots. The scheduler never removes a shared queue on shutdown.

## Worker message format

The System V message type is `1`. Its payload is 74 bytes containing two consecutive NUL-terminated ASCII UUIDs, each 37 bytes long. The first is the job ID and the second is the lease token. The size passed to `msgrcv` excludes the leading `long` message type.

The worker must check the current token, lease expiry and source validity before inserting the notification and completing the job in one database transaction. Ignore missing, cancelled or superseded jobs. Clear the lease fields when leaving `CLAIMED`.

Expired claims are reclaimed with a new token. Expired claims at the attempt limit become `FAILED`. Queue sends use `IPC_NOWAIT` and unsent claims are released when possible. If the process or database fails, lease expiry provides recovery.

## Integration test

```bash
PGPASSWORD=orbit_local_dev make test
```

The test requires PostgreSQL client tools, Python 3 and permission to create a temporary database. It creates and removes its own database and private test queue. It checks concurrent claims, future jobs, expired leases, exhausted attempts, stale tokens, duplicate messages and archived sources.

The Makefile prefers the libpqxx static archive when available because the locally installed shared library crashed at shutdown during testing. Override `PQXX_LIBS` if your environment requires different linkage.
