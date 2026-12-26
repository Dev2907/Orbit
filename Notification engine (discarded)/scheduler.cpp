#include <pqxx/pqxx>
#include "queue_message.hpp"
#include "settings.hpp"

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
#include <vector>

#include <sys/ipc.h>
#include <sys/msg.h>

namespace {
volatile std::sig_atomic_t running = 1;

void stop(int) {
    running = 0;
}

struct Claim {
    std::string id;
    std::string token;
};

int openQueue(int key) {
    int queue = msgget(static_cast<key_t>(key), IPC_CREAT | 0600);
    if (queue == -1) throw std::runtime_error(std::string("msgget: ") + std::strerror(errno));
    return queue;
}

std::vector<Claim> claimJobs(pqxx::connection& db, const SchedulerSettings& settings) {
    pqxx::work tx(db);
    // Expired claims can be recovered. Stop retrying after the attempt limit.
    tx.exec(R"(
        WITH exhausted AS (
            SELECT id FROM reminder_jobs
            WHERE status = 'CLAIMED' AND lease_expires_at <= CURRENT_TIMESTAMP
              AND attempt_count >= $1
            ORDER BY lease_expires_at
            LIMIT $2 FOR UPDATE SKIP LOCKED
        )
        UPDATE reminder_jobs j
        SET status = 'FAILED', lease_token = NULL, lease_expires_at = NULL,
            updated_at = CURRENT_TIMESTAMP
        FROM exhausted e WHERE j.id = e.id
    )", pqxx::params{settings.maxAttempts, settings.batchSize});

    auto rows = tx.exec(R"(
        WITH due AS (
            SELECT id FROM reminder_jobs
            WHERE ((status = 'PENDING' AND scheduled_at <= CURRENT_TIMESTAMP)
                OR (status = 'CLAIMED' AND lease_expires_at <= CURRENT_TIMESTAMP))
              AND attempt_count < $1
            ORDER BY scheduled_at, id
            LIMIT $2 FOR UPDATE SKIP LOCKED
        )
        UPDATE reminder_jobs j
        SET status = 'CLAIMED', lease_token = gen_random_uuid(),
            lease_expires_at = CURRENT_TIMESTAMP + $3 * INTERVAL '1 second',
            attempt_count = attempt_count + 1, updated_at = CURRENT_TIMESTAMP
        FROM due WHERE j.id = due.id
        RETURNING j.id, j.lease_token
    )", pqxx::params{settings.maxAttempts, settings.batchSize, settings.leaseSeconds});

    std::vector<Claim> claims;
    for (const auto& row : rows) {
        claims.push_back({row[0].as<std::string>(), row[1].as<std::string>()});
    }
    tx.commit();
    return claims;
}

// A send that failed never reached a worker. Release only our own claim.
void releaseClaims(pqxx::connection& db, const std::vector<Claim>& claims, std::size_t first) {
    pqxx::work tx(db);
    for (std::size_t i = first; i < claims.size(); ++i) {
        tx.exec(R"(
            UPDATE reminder_jobs
            SET status = 'PENDING', lease_token = NULL, lease_expires_at = NULL,
                attempt_count = GREATEST(attempt_count - 1, 0), updated_at = CURRENT_TIMESTAMP
            WHERE id = $1::uuid AND status = 'CLAIMED' AND lease_token = $2::uuid
        )", pqxx::params{claims[i].id, claims[i].token});
    }
    tx.commit();
}

void dispatch(pqxx::connection& db, int queue, const SchedulerSettings& settings) {
    auto claims = claimJobs(db, settings);
    for (std::size_t i = 0; i < claims.size(); ++i) {
        if (!running) {
            releaseClaims(db, claims, i);
            return;
        }
        const auto& claim = claims[i];
        QueueMessage message{reminderMessageType, {}};
        std::memcpy(message.payload.data(), claim.id.c_str(), 37);
        std::memcpy(message.payload.data() + 37, claim.token.c_str(), 37);
        int result = msgsnd(queue, &message, message.payload.size(), IPC_NOWAIT);
        if (result == -1) {
            int error = errno;
            releaseClaims(db, claims, i);
            throw std::runtime_error(std::string("msgsnd: ") + std::strerror(error));
        }
    }
    std::cout << "Dispatched " << claims.size() << " reminder(s)\n";
}

void waitForPoll(int seconds) {
    for (int i = 0; running && i < seconds * 10; ++i) {
        std::this_thread::sleep_for(std::chrono::milliseconds(100));
    }
}
} // namespace

int main(int argc, char** argv) {
    bool once = argc == 2 && std::string(argv[1]) == "--once";
    if (argc > 1 && !once) {
        std::cerr << "Usage: scheduler [--once]\n";
        return 2;
    }
    std::signal(SIGINT, stop);
    std::signal(SIGTERM, stop);
    try {
        SchedulerSettings settings;
        std::unique_ptr<pqxx::connection> db;
        while (running) {
            try {
                if (!db) db = std::make_unique<pqxx::connection>(settings.connection);
                int queue = openQueue(settings.queueKey);
                dispatch(*db, queue, settings);
            } catch (const std::exception& error) {
                std::cerr << "Scheduler error: " << error.what() << '\n';
                db.reset();
                if (once) return 1;
            }
            if (once) break;
            waitForPoll(settings.pollSeconds);
        }
    } catch (const std::exception& error) {
        std::cerr << "Configuration error: " << error.what() << '\n';
        return 1;
    }
    return 0;
}
