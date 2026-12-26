#include <pqxx/pqxx>
#include "queue_message.hpp"
#include "settings.hpp"

#include <algorithm>
#include <array>
#include <cerrno>
#include <chrono>
#include <climits>
#include <csignal>
#include <cstdlib>
#include <cstring>
#include <iostream>
#include <memory>
#include <stdexcept>
#include <string>
#include <thread>

#include <sys/ipc.h>
#include <sys/msg.h>

namespace {
volatile std::sig_atomic_t running = 1;
void stop(int) { running = 0; }

bool validUuid(const char* text) {
    for (int i = 0; i < 36; ++i) {
        if (i == 8 || i == 13 || i == 18 || i == 23) {
            if (text[i] != '-') return false;
        } else if (!((text[i] >= '0' && text[i] <= '9') ||
                     (text[i] >= 'a' && text[i] <= 'f') ||
                     (text[i] >= 'A' && text[i] <= 'F'))) return false;
    }
    return text[36] == '\0';
}

// Spring changes the source before its reminder job. Follow the same lock
// order to avoid a cycle where each transaction waits for the other.
void process(pqxx::connection& db, const std::string& id, const std::string& token) {
    pqxx::work tx(db);
    // Read the source IDs without locking the job. We need to know whether
    // to lock a task or an event first.
    auto source = tx.exec(
        "SELECT task_id, event_id FROM reminder_jobs WHERE id = $1::uuid",
        pqxx::params{id});
    if (source.empty()) return;
    bool task = !source[0][0].is_null();
    std::string sourceId = source[0][task ? 0 : 1].c_str();
    // Prevent edits and deletion of the source until this transaction ends.
    // It may already have been deleted since the first query.
    auto lockedSource = tx.exec(task
        ? "SELECT id FROM tasks WHERE id = $1::uuid FOR SHARE"
        : "SELECT id FROM events WHERE id = $1::uuid FOR SHARE", pqxx::params{sourceId});
    if (lockedSource.empty()) return;

    // Now lock the job and check the token again. The scheduler may have
    // reclaimed it while we were waiting for the source lock.
    auto claim = tx.exec(R"(
        SELECT lease_expires_at FROM reminder_jobs
        WHERE id = $1::uuid AND status = 'CLAIMED' AND lease_token = $2::uuid
        FOR UPDATE
    )", pqxx::params{id, token});
    if (claim.empty()) return;
    // Check the clock after acquiring the lock, which may have waited.
    auto lease = tx.exec(
        "SELECT lease_expires_at > clock_timestamp() FROM reminder_jobs WHERE id = $1::uuid",
        pqxx::params{id});
    if (!lease[0][0].as<bool>()) return;

    // Recheck the current source and reminder time. A queued message may be
    // stale after an edit, completion, archive or deletion.
    auto valid = tx.exec(task ? R"(
        SELECT t.name FROM reminder_jobs j
        JOIN tasks t ON t.id = j.task_id
        JOIN calendars c ON c.id = t.calendar_id AND c.owner_user_id = j.user_id
        WHERE j.id = $1::uuid AND t.archived_at IS NULL
          AND t.status IN ('OPEN', 'IN_PROGRESS')
          AND (j.scheduled_at = t.deadline_at
            OR j.scheduled_at = t.deadline_at - INTERVAL '10 minutes'
            OR j.scheduled_at = t.deadline_at - t.remind_before_minutes * INTERVAL '1 minute')
    )" : R"(
        SELECT e.name FROM reminder_jobs j
        JOIN events e ON e.id = j.event_id
        JOIN calendars c ON c.id = e.calendar_id AND c.owner_user_id = j.user_id
        WHERE j.id = $1::uuid AND e.archived_at IS NULL
          AND j.scheduled_at = e.starts_at - e.remind_before_minutes * INTERVAL '1 minute'
    )", pqxx::params{id});

    if (valid.empty()) {
        tx.exec(R"(
            UPDATE reminder_jobs SET status = 'CANCELLED', lease_token = NULL,
                lease_expires_at = NULL, updated_at = CURRENT_TIMESTAMP
            WHERE id = $1::uuid AND lease_token = $2::uuid
        )", pqxx::params{id, token});
        tx.commit();
        return;
    }

    // Insert and complete atomically. The unique reminder_job_id also
    // protects against duplicate delivery.
    std::string message = std::string(task ? "Task reminder: " : "Event reminder: ") + valid[0][0].c_str();
    tx.exec(R"(
        INSERT INTO notifications (user_id, reminder_job_id, task_id, event_id, message)
        SELECT user_id, id, task_id, event_id, $2 FROM reminder_jobs WHERE id = $1::uuid
        ON CONFLICT (reminder_job_id) DO NOTHING
    )", pqxx::params{id, message});
    tx.exec(R"(
        UPDATE reminder_jobs SET status = 'COMPLETED', lease_token = NULL,
            lease_expires_at = NULL, updated_at = CURRENT_TIMESTAMP
        WHERE id = $1::uuid AND lease_token = $2::uuid
    )", pqxx::params{id, token});
    tx.commit();
    std::cout << "Completed reminder " << id << '\n';
}

// Receive one message without blocking shutdown. The extra byte lets us
// detect oversized messages even when MSG_NOERROR truncates them.
bool receive(int queue, pqxx::connection& db) {
    struct Buffer { long type; std::array<char, 75> payload; } message{};
    ssize_t size = msgrcv(queue, &message, message.payload.size(), reminderMessageType,
                          IPC_NOWAIT | MSG_NOERROR);
    if (size == -1) {
        if (errno == ENOMSG || errno == EINTR) return false;
        throw std::runtime_error(std::string("msgrcv: ") + std::strerror(errno));
    }
    if (size != 74 || !validUuid(message.payload.data()) || !validUuid(message.payload.data() + 37)) {
        std::cerr << "Discarded malformed queue message\n";
        return true;
    }
    process(db, std::string(message.payload.data(), 36), std::string(message.payload.data() + 37, 36));
    return true;
}
} // namespace

int main(int argc, char** argv) {
    bool once = argc == 2 && std::string(argv[1]) == "--once";
    if (argc > 1 && !once) {
        std::cerr << "Usage: consumer [--once]\n";
        return 2;
    }
    std::signal(SIGINT, stop);
    std::signal(SIGTERM, stop);
    try {
        EngineSettings settings;
        std::unique_ptr<pqxx::connection> db;
        while (running) {
            try {
                if (!db) db = std::make_unique<pqxx::connection>(settings.connection);
                int queue = msgget(static_cast<key_t>(settings.queueKey), IPC_CREAT | 0600);
                if (queue == -1) throw std::runtime_error(std::string("msgget: ") + std::strerror(errno));
                bool received = receive(queue, *db);
                if (once) break;
                if (!received) std::this_thread::sleep_for(std::chrono::milliseconds(250));
            } catch (const std::exception& error) {
                std::cerr << "Consumer error: " << error.what() << '\n';
                db.reset();
                if (once) return 1;
                // A received job remains recoverable after its lease expires.
                std::this_thread::sleep_for(std::chrono::seconds(1));
            }
        }
    } catch (const std::exception& error) {
        std::cerr << "Configuration error: " << error.what() << '\n';
        return 1;
    }
    return 0;
}
