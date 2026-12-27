# FoodieHub

[![FoodieHub CI](https://github.com/yx-w-yx/FoodieHub/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/yx-w-yx/FoodieHub/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![React](https://img.shields.io/badge/React-18-61DAFB)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-4169E1)
![Redis](https://img.shields.io/badge/Redis-7-DC382D)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

FoodieHub is a full-stack food ordering platform built with React,
Spring Boot, PostgreSQL, and Redis. Users can browse restaurants,
manage shopping carts, place orders, and review their order history.

The backend focuses on transactional consistency, concurrent inventory
management, idempotent checkout, and API performance optimization.

## Engineering Highlights

- **Transactional checkout:** Order creation, inventory deduction,
  and cart clearing execute within a single database transaction.
- **Concurrency control:** Atomic inventory updates prevent overselling
  when multiple customers purchase the same item.
- **Idempotency:** PostgreSQL unique constraints prevent duplicate
  orders when checkout requests are retried with the same key.
- **Caching:** Redis reduced p95 HTTP request latency by approximately
  39% under 100 virtual users in local k6 benchmarks.
- **Automated testing:** 38 tests covering unit, integration,
  database initialization, and concurrency scenarios.
- **Continuous integration:** GitHub Actions automatically builds
  the frontend and runs backend builds and tests.
- **Containerization:** A multi-stage Docker build packages the
  application for one-command startup with Docker Compose.

## Table of Contents

- [Features](#features)
- [System Architecture](#system-architecture)
- [Tech Stack](#tech-stack)
- [Getting Started](#getting-started)
- [Checkout Design](#checkout-design)
- [Caching Strategy](#caching-strategy)
- [Performance Benchmarks](#performance-benchmarks)
- [REST API](#rest-api)
- [Testing](#testing)
- [Continuous Integration](#continuous-integration)
- [Project Structure](#project-structure)

## Features

### Authentication

- User registration and login
- Session-based authentication with Spring Security
- Password hashing with BCrypt
- Authenticated access to shopping carts and orders

### Restaurant and Menu Browsing

- Browse available restaurants
- Retrieve restaurant-specific menus
- Display food images, descriptions, and prices

### Shopping Cart

- Add menu items
- Increase or decrease item quantities
- Remove individual items
- Recalculate cart totals
- Prevent conflicting cart operations in the UI

### Order Management

- Transactional checkout
- Inventory validation and deduction
- Duplicate checkout protection
- Order history
- Order details with purchase-time prices and quantities

## System Architecture

```mermaid
flowchart TD
    Browser["Web Browser"]

    subgraph Application["FoodieHub Application"]
        UI["React 18 + Ant Design"]
        Security["Spring Security"]
        Controller["REST Controllers"]
        Service["Service Layer"]
        Repository["Spring Data JDBC"]
    end

    Browser -->|HTTP| UI
    UI -->|REST API| Security
    Security --> Controller
    Controller --> Service
    Service --> Repository
    Service -->|Spring Cache| Redis[("Redis")]
    Repository -->|SQL| PostgreSQL[("PostgreSQL")]
```

The application follows a layered architecture:

| Layer | Responsibility |
|---|---|
| Frontend | User interface and API communication |
| Security | Authentication and access control |
| Controller | HTTP request handling |
| Service | Business logic and transaction management |
| Repository | Database access and custom SQL queries |
| Cache | Temporary storage for frequently accessed data |
| Database | Persistent application data and transactional consistency |

The Docker build packages the compiled React frontend into the
Spring Boot JAR. Both the frontend and REST APIs are served from
the same origin.

## Tech Stack

| Category | Technologies |
|---|---|
| Language | Java 21, JavaScript, SQL |
| Frontend | React 18, Ant Design, CSS |
| Backend | Spring Boot 4.1, Spring Web MVC |
| Authentication | Spring Security, BCrypt |
| Data Access | Spring Data JDBC |
| Database | PostgreSQL 15 |
| Caching | Redis 7, Caffeine, Spring Cache |
| Testing | JUnit 5, Mockito, Testcontainers |
| Performance Testing | Grafana k6 |
| Build Tools | Gradle, npm |
| Containerization | Docker, Docker Compose |
| CI | GitHub Actions |

## Getting Started

### Prerequisites

- Git
- Docker Desktop with Docker Compose

Local installations of Java, Node.js, PostgreSQL, and Redis
are not required when running the application with Docker Compose.

### 1. Clone the Repository

```bash
git clone https://github.com/yx-w-yx/FoodieHub.git
cd FoodieHub
```

### 2. Build and Start the Application

Run the following command from the repository root:

```bash
docker compose up --build -d
```

Docker Compose starts three services:

| Service | Description | Port |
|---|---|---|
| app | React frontend and Spring Boot backend | localhost:8080 |
| db | PostgreSQL database | 5432 (internal) |
| redis | Redis cache | 6379 (internal) |

The first build may take several minutes while Docker downloads
images and installs dependencies.

### 3. Access the Application

Open [http://localhost:8080](http://localhost:8080).

Register a new account, log in, select a restaurant, and place
an order.

The database is automatically initialized with sample restaurant
and menu data when the PostgreSQL volume is first created.

### Useful Docker Commands

Check container status:

```bash
docker compose ps
```

View application logs:

```bash
docker compose logs -f app
```

Stop and remove containers while preserving database data:

```bash
docker compose down
```

Restart the application:

```bash
docker compose up -d
```

PostgreSQL data is persisted using a named Docker volume.

## Checkout Design

### Transactional Order Processing

Checkout is implemented using Spring's `@Transactional` annotation.

Order creation, inventory deduction, order detail insertion,
cart clearing, and idempotency key association are committed
as a single database transaction.

If an operation fails, the transaction rolls back to prevent
partially completed orders.

```mermaid
flowchart TD
    A["Checkout Request"] --> B{"Claim idempotency key"}
    B -->|Existing key| C["Return existing order"]
    B -->|New key| D["Lock customer cart"]
    D --> E["Validate cart and calculate total"]
    E --> F{"Deduct inventory"}
    F -->|Insufficient stock| G["Rollback transaction"]
    F -->|Success| H["Create order and order details"]
    H --> I["Clear shopping cart"]
    I --> J["Associate key with order"]
    J --> K["Commit transaction"]
    K --> L["Return order confirmation"]
```

### Preventing Overselling

Inventory is deducted using an atomic conditional SQL update:

```sql
UPDATE menu_items
SET stock = stock - :quantity
WHERE id = :menuItemId
  AND :quantity > 0
  AND stock >= :quantity;
```

The database updates inventory only when sufficient stock is
available.

If no row is updated, checkout fails with HTTP `409 Conflict`
and the transaction is rolled back.

Additional safeguards include:

- A database constraint preventing negative inventory.
- Row-level cart locking during checkout and cart modifications.
- Consistent inventory update ordering by menu item ID to reduce
  deadlock risk.

### Idempotent Checkout

Each checkout request includes a UUID-based idempotency key.

```http
POST /cart/checkout
Idempotency-Key: 550e8400-e29b-41d4-a716-446655440000
```

PostgreSQL enforces uniqueness using a composite constraint:

```sql
UNIQUE (customer_id, idempotency_key)
```

The service attempts to claim the key before processing the order:

```sql
INSERT INTO idempotency_keys (customer_id, idempotency_key)
VALUES (:customerId, :key)
ON CONFLICT (customer_id, idempotency_key)
DO NOTHING;
```

When a completed checkout is retried with the same customer
and key, the original order is returned without deducting
inventory again.

The frontend also uses submission locks, loading states,
and disabled buttons to reduce accidental duplicate submissions.

## Caching Strategy

FoodieHub supports Redis and Caffeine through Spring Cache.

Redis is used by the Docker Compose application. Caffeine provides
an alternative in-process caching configuration for local development
and performance comparison.

### Redis Cache Configuration

| Cache | Cache Key | TTL |
|---|---|---:|
| Restaurants | Default Spring cache key | 60 seconds |
| Menus | Restaurant ID | 60 seconds |
| Shopping Cart | Customer ID | 30 seconds |

### Cache Invalidation

Shopping cart cache entries are evicted when users:

- Add an item
- Update an item quantity
- Remove an item
- Complete checkout

Inventory deductions are performed directly in PostgreSQL
rather than relying on cached inventory values.

### Redis and Caffeine Trade-offs

| Property | Caffeine | Redis |
|---|---|---|
| Storage | Application memory | External cache server |
| Network communication | No | Yes |
| Shared across application instances | No | Yes |
| Serialization required | No | Yes |
| Local benchmark latency | Lower | Higher |

Caffeine achieved lower latency in the single-instance benchmark,
while Redis supports shared caching across application instances.

## Performance Benchmarks

Grafana k6 was used to evaluate restaurant and menu retrieval
under three caching configurations.

### Test Configuration

| Parameter | Value |
|---|---|
| Virtual users | 100 |
| Duration | 2 minutes per run |
| Runs per configuration | 3 |
| Warm-up | 10 VUs for 30 seconds |
| Think time | 1 second |
| Dataset | 3 restaurants, 30 menu items |

Each virtual user requested both endpoints sequentially:

- `GET /restaurants/menu`
- `GET /restaurant/1/menu`

### Results

| Metric | No Cache | Caffeine | Redis |
|---|---:|---:|---:|
| Average latency | 9.24 ms | 3.42 ms | 5.61 ms |
| P95 latency | 21.44 ms | 8.59 ms | 13.00 ms |
| P99 latency | 44.00 ms | 22.79 ms | 31.16 ms |
| Requests per second | 194.10 | 197.32 | 197.38 |
| P95 latency reduction | Baseline | 59.93% | 39.37% |

Redis reduced p95 latency from **21.44 ms to 13.00 ms**
and completed **71,246 HTTP requests** across three runs
without recorded HTTP request failures.

Results represent the median of three run-level measurements
for each configuration. The benchmark measures combined HTTP
request latency across both endpoints in a local environment.

The one-second think time limits request throughput. These results
do not establish maximum system capacity or production performance.

[View detailed benchmark methodology and results](./performance/README.md)

[View raw k6 test results](./performance/results/)

## REST API

### Authentication

| Method | Endpoint | Description |
|---|---|---|
| POST | `/signup` | Register a customer |
| POST | `/login` | Authenticate a customer |
| POST | `/logout` | End the current session |

### Restaurants and Menus

| Method | Endpoint | Description |
|---|---|---|
| GET | `/restaurants/menu` | Retrieve restaurants and menus |
| GET | `/restaurant/{restaurantId}/menu` | Retrieve a restaurant's menu |

### Shopping Cart

| Method | Endpoint | Description |
|---|---|---|
| GET | `/cart` | Retrieve the current cart |
| POST | `/cart` | Add a menu item |
| PATCH | `/cart/items/{itemId}` | Update item quantity |
| DELETE | `/cart/items/{itemId}` | Remove an item |
| POST | `/cart/checkout` | Place an order |

### Orders

| Method | Endpoint | Description |
|---|---|---|
| GET | `/orders` | Retrieve order history |
| GET | `/orders/{orderId}` | Retrieve order details |

Cart and order endpoints require authentication.

## Testing

The backend test suite contains 38 automated tests across
six test classes.

| Test Class | Tests | Scope |
|---|---:|---|
| CartServiceTests | 12 | Shopping cart unit tests |
| DatabaseInitializationTests | 8 | Database schema and initialization |
| OnlineOrderApplicationTests | 1 | Spring application context |
| OrderConcurrencyTests | 4 | Concurrent checkout and inventory |
| OrderIntegrationTests | 10 | Order processing and transactions |
| PostgreSQLContainerTests | 3 | PostgreSQL container integration |
| **Total** | **38** | |

### Concurrency Testing

Concurrent checkout tests cover scenarios including:

- Multiple customers competing for limited inventory
- Concurrent requests using the same idempotency key
- Concurrent checkout requests against the same cart
- Inventory consistency after competing transactions

Integration and concurrency tests use Testcontainers to run
against isolated PostgreSQL databases.

### Running Backend Tests

Java 21 and a running Docker engine are required.

**Windows:**

```powershell
cd backend
.\gradlew.bat clean test
```

**macOS / Linux:**

```bash
cd backend
./gradlew clean test
```

The generated HTML test report is available at:

```text
backend/build/reports/tests/test/index.html
```

## Continuous Integration

GitHub Actions runs the CI workflow on pushes and pull requests.

The workflow executes two independent jobs:

| Job | Tasks |
|---|---|
| Backend Build and Test | Configure Java 21, verify Docker, build with Gradle, and run automated tests |
| Frontend Build | Configure Node.js, install dependencies with npm ci, and build React |

Backend test reports are uploaded as workflow artifacts when
the backend job fails.

[View CI workflow](./.github/workflows/ci.yml)

[View GitHub Actions runs](https://github.com/yx-w-yx/FoodieHub/actions)

## Project Structure

```text
FoodieHub/
├── .github/
│   └── workflows/
│       └── ci.yml
├── backend/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/
│   │   │   └── resources/
│   │   └── test/
│   ├── build.gradle
│   └── gradlew
├── frontend/
│   ├── public/
│   ├── src/
│   │   └── components/
│   ├── package.json
│   └── package-lock.json
├── performance/
│   ├── k6/
│   ├── results/
│   └── README.md
├── Dockerfile
├── compose.yaml
├── .dockerignore
└── README.md
```

## Implementation References

- [Checkout and order processing](./backend/src/main/java/com/laioffer/onlineorder/service/OrderService.java)
- [Atomic inventory updates](./backend/src/main/java/com/laioffer/onlineorder/repository/MenuItemRepository.java)
- [Idempotency key repository](./backend/src/main/java/com/laioffer/onlineorder/repository/IdempotencyKeyRepository.java)
- [Redis cache configuration](./backend/src/main/java/com/laioffer/onlineorder/config/RedisCacheConfig.java)
- [Concurrency tests](./backend/src/test/java/com/laioffer/onlineorder/OrderConcurrencyTests.java)
- [Integration tests](./backend/src/test/java/com/laioffer/onlineorder/OrderIntegrationTests.java)
- [Performance benchmarks](./performance/README.md)