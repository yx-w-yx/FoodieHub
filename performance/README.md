# FoodieHub Performance Benchmark

## Overview

This benchmark evaluates the impact of caching on restaurant and menu
retrieval APIs by comparing three configurations:

- No Cache: Direct PostgreSQL queries
- Caffeine: In-process JVM caching
- Redis: Distributed caching with JSON serialization

## Test Environment

| Component | Technology |
|-----------|------------|
| Backend | Spring Boot 4.1.0 |
| Java | Java 21 |
| Database | PostgreSQL 15 |
| Local Cache | Caffeine |
| Distributed Cache | Redis 7 |
| Load Testing | Grafana k6 |
| Containerization | Docker |
| Operating System | Windows |

## Test Methodology

All three configurations were tested using the same API response
structure, dataset, and load testing script.

| Parameter | Configuration |
|-----------|---------------|
| Virtual Users | 100 |
| Test Duration | 2 minutes per run |
| Warm-up | 10 VUs for 30 seconds |
| Test Runs | 3 per configuration |
| Interval Between Runs | 15 seconds |
| User Think Time | 1 second |
| Menu Cache TTL | 60 seconds |
| Restaurants | 3 |
| Menu Items | 30 |

Each virtual user executes the following requests sequentially:

1. GET /restaurants/menu
2. GET /restaurant/1/menu
3. Sleep for 1 second

Each response is validated for HTTP status 200 and a non-empty JSON array.

Reported metrics represent the median of three independent test runs
for each configuration.

## Performance Results

| Metric | No Cache | Caffeine | Redis |
|--------|---------:|---------:|------:|
| Average Latency | 9.24 ms | 3.42 ms | 5.61 ms |
| P95 Latency | 21.44 ms | 8.59 ms | 13.00 ms |
| P99 Latency | 44.00 ms | 22.79 ms | 31.16 ms |
| Requests per Second | 194.10 | 197.32 | 197.38 |

## Latency Reduction

Relative to the no-cache baseline:

| Metric | Caffeine | Redis |
|--------|---------:|------:|
| Average Latency | 62.99% | 39.29% |
| P95 Latency | 59.93% | 39.37% |
| P99 Latency | 48.20% | 29.18% |

### P95 Latency Comparison

```text
No Cache  █████████████████████  21.44 ms
Redis     █████████████          13.00 ms
Caffeine  █████████               8.59 ms
```

## Detailed Test Results

### No Cache

| Run | Avg | P95 | P99 | RPS |
|-----|----:|----:|----:|----:|
| 1 | 9.24 ms | 21.21 ms | 47.06 ms | 195.26 |
| 2 | 8.51 ms | 21.44 ms | 39.22 ms | 194.10 |
| 3 | 9.91 ms | 26.23 ms | 44.00 ms | 193.90 |

### Caffeine

| Run | Avg | P95 | P99 | RPS |
|-----|----:|----:|----:|----:|
| 1 | 3.56 ms | 9.29 ms | 20.46 ms | 197.32 |
| 2 | 3.42 ms | 8.25 ms | 22.79 ms | 197.96 |
| 3 | 3.37 ms | 8.59 ms | 26.01 ms | 178.44 |

### Redis

| Run | Avg | P95 | P99 | RPS |
|-----|----:|----:|----:|----:|
| 1 | 5.71 ms | 13.00 ms | 38.75 ms | 197.38 |
| 2 | 5.61 ms | 13.63 ms | 31.16 ms | 195.86 |
| 3 | 4.96 ms | 10.80 ms | 22.77 ms | 197.62 |

## Key Findings

- Redis reduced P95 response latency by 39.37% compared with
  direct PostgreSQL queries.
- Caffeine reduced P95 response latency by 59.93% and achieved
  the lowest latency in the single-instance environment.
- Redis completed 71,246 HTTP requests across three runs
  without recorded HTTP request failures.
- Caffeine avoids network communication and serialization overhead,
  while Redis supports shared caching across multiple application
  instances.

## Cache Implementation

### Caffeine

- In-process caching using Spring Cache annotations.
- Maximum cache size of 500 entries.
- Expiration after 60 seconds.

### Redis

- RedisCacheManager integrated with Spring Cache.
- JSON serialization with explicit DTO types.
- Application-specific cache key prefixes.
- Transaction-aware cache management.
- TTL-based expiration and explicit cache eviction.

| Cache | TTL | Key |
|-------|-----|-----|
| Restaurants | 60 seconds | Default Spring cache key |
| Menus | 60 seconds | Restaurant ID |
| Cart | 30 seconds | Customer ID |

Shopping cart caches are invalidated when items are added,
updated, removed, or checked out.

Inventory updates remain in PostgreSQL to preserve transactional
consistency and prevent overselling.

## Limitations

- Tests were conducted in a local development environment.
- The dataset contains 3 restaurants and 30 menu items.
- The one-second think time limits the achievable request rate.
  These tests measure latency rather than maximum throughput.
- Occasional connection timeouts occurred during the no-cache
  and Caffeine runs. All runs passed the configured thresholds.
- HTTP request duration excludes connection establishment time.
- Multi-instance deployment was not evaluated.

## Running the Tests

Start the backend with the desired cache configuration.

Run the following commands from the project root using PowerShell.

### Smoke Test

```powershell
docker run --rm -v "${PWD}\performance\k6:/scripts:ro" grafana/k6 run /scripts/smoke-test.js
```

### Warm-up

```powershell
docker run --rm -v "${PWD}\performance\k6:/scripts:ro" grafana/k6 run --vus 10 --duration 30s /scripts/load-test.js
```

### Load Test

```powershell
docker run --rm -v "${PWD}\performance\k6:/scripts:ro" grafana/k6 run --vus 100 --duration 2m /scripts/load-test.js
```

## Raw Results

Raw k6 test results are available in the [results](./results/) directory.

The following filename prefixes correspond to the configurations
used in the final comparison:

- `no-cache-dto-100vu`
- `caffeine-optimized-100vu`
- `redis-100vu`