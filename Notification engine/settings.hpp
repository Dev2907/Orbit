#pragma once

#include <cerrno>
#include <climits>
#include <cstdlib>
#include <stdexcept>
#include <string>

constexpr int defaultQueueKey = 1330790996;

inline int positiveSetting(const char* name, int fallback, int maximum) {
    const char* value = std::getenv(name);
    if (!value) return fallback;
    char* end = nullptr;
    errno = 0;
    long number = std::strtol(value, &end, 0);
    if (errno || end == value || *end != '\0' || number < 1 || number > maximum) {
        throw std::runtime_error(std::string("Invalid setting: ") + name);
    }
    return static_cast<int>(number);
}

struct EngineSettings {
    int queueKey = positiveSetting("ORBIT_QUEUE_KEY", defaultQueueKey, INT_MAX);
    std::string connection;

    EngineSettings() {
        const char* value = std::getenv("ORBIT_DB_CONNINFO");
        connection = value ? value : "dbname=orbit user=orbit host=127.0.0.1 port=5432 connect_timeout=5";
    }
};

struct SchedulerSettings : EngineSettings {
    int pollSeconds = positiveSetting("ORBIT_POLL_SECONDS", 5, 3600);
    int leaseSeconds = positiveSetting("ORBIT_LEASE_SECONDS", 60, 86400);
    int batchSize = positiveSetting("ORBIT_BATCH_SIZE", 100, 1000);
    int maxAttempts = positiveSetting("ORBIT_MAX_ATTEMPTS", 5, 100);
};
