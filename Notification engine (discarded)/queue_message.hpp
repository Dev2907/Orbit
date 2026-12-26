#pragma once

#include <array>

// System V sends the payload size separately from the leading message type.
struct QueueMessage {
    long type;
    std::array<char, 74> payload;
};

constexpr long reminderMessageType = 1;
