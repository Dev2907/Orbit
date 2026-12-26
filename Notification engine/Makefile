CXX ?= g++
CPPFLAGS += $(shell pkg-config --cflags libpqxx)
CXXFLAGS += -std=c++17 -Wall -Wextra -Wpedantic -O2
# Prefer the archive when available. The local Ubuntu libpqxx shared build
# exhibited a double-free at shutdown during the integration test.
PQXX_ARCHIVE := $(shell pkg-config --variable=libdir libpqxx)/libpqxx.a
PQXX_LIBS ?= $(if $(wildcard $(PQXX_ARCHIVE)),$(PQXX_ARCHIVE) $(shell pkg-config --libs libpq),$(shell pkg-config --libs libpqxx))
LDLIBS += $(PQXX_LIBS)

.PHONY: all test clean
all: build/scheduler build/consumer

build/scheduler: scheduler.cpp queue_message.hpp settings.hpp
	mkdir -p build
	$(CXX) $(CPPFLAGS) $(CXXFLAGS) $< -o $@ $(LDFLAGS) $(LDLIBS)

build/consumer: consumer.cpp queue_message.hpp settings.hpp
	mkdir -p build
	$(CXX) $(CPPFLAGS) $(CXXFLAGS) $< -o $@ $(LDFLAGS) $(LDLIBS)

test: build/scheduler build/consumer
	python3 tests/test_scheduler.py

clean:
	rm -f build/scheduler build/consumer
