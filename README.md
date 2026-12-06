# NotifyX 🚀
### Distributed Notification Backend

NotifyX is a backend notification platform built using Java and Spring Boot. It enables internal services to send notifications asynchronously through a centralized system.

The platform uses Kafka for event-driven processing, PostgreSQL for persistent storage, and Redis for caching and distributed rate limiting. It is designed with reliability, idempotency, fault handling, and observability in mind.

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot
- **Database:** PostgreSQL, Spring Data JPA
- **Messaging:** Apache Kafka
- **Caching & Rate Limiting:** Redis, Lua
- **Resilience:** Resilience4j Circuit Breaker
- **Security:** Spring Security, JWT
- **Migrations:** Flyway
- **Monitoring:** Prometheus, Grafana, Micrometer
- **Infrastructure:** Docker Compose
- **Build Tool:** Maven

## Key Features

### 1. Service Authentication & Authorization
- JWT-based service-to-service authentication.
- Client credentials stored and validated through PostgreSQL.
- Scope-based authorization for controlling API access.
- Configurable service-client bootstrap for initial setup.

### 2. Asynchronous Notification Processing
- Kafka-based event-driven notification processing.
- Notification requests are accepted through REST APIs.
- Notification events are processed asynchronously.
- Separates notification creation from actual delivery.

### 3. Transactional Outbox Pattern
- Notification and outbox event are persisted within the same database transaction.
- Prevents event loss between database commits and Kafka publishing.
- Background polling publishes pending outbox events.
- Worker ownership and concurrent claiming are handled at the database level.
- Failed publishing attempts are retried.

### 4. Idempotency
- PostgreSQL-backed idempotency records.
- Prevents duplicate notification creation for repeated requests.
- Request hash validation to detect conflicting payloads.
- Handles requests that are already in progress.

### 5. User & Notification Preferences
- User management APIs.
- Channel-specific preferences for Email, SMS, and Push.
- Default notification preferences created for new users.
- Preferences are checked before delivery processing.

### 6. Redis Caching
- Cache-Aside strategy for user profiles and notification preferences.
- Configurable cache TTL.
- Cache invalidation after successful database transactions.
- PostgreSQL fallback when Redis reads fail.
- Cache failures do not invalidate successful database operations.

### 7. Distributed Rate Limiting
- Redis-backed Token Bucket algorithm.
- Atomic token-bucket execution using Lua scripts.
- Configurable bucket capacity and refill rate.
- Per-client rate limiting.
- HTTP 429 when the request limit is exceeded.
- Fail-closed behavior: HTTP 503 when Redis cannot verify the rate limit.

### 8. Fault Tolerance & Resilience
- Shared Redis Circuit Breaker using Resilience4j.
- Circuit breaker protects Redis cache and rate-limiting operations.
- Cache reads fall back to PostgreSQL when Redis is unavailable.
- Cache writes and evictions do not fail successful database operations.
- Rate-limiter failures reject requests with HTTP 503.
- Circuit breaker supports CLOSED, OPEN, and HALF_OPEN states.

### 9. Delivery Reliability
- Asynchronous delivery processing.
- Delivery status tracking.
- Configurable retry attempts.
- Exponential backoff with jitter.
- Failed delivery tracking.
- Recovery handling for stale processing records.

### 10. Provider Integration
- Provider abstraction and routing layer.
- Email delivery implemented using Brevo.
- Extensible design for adding additional notification providers.

### 11. Monitoring & Observability
- Micrometer application metrics.
- Prometheus metrics collection.
- Grafana dashboards.
- Outbox backlog metrics.
- Delivery backlog metrics.
- Processing and notification metrics.

## Architecture

```text
             Internal Service
                    |
                    | REST API + JWT
                    v
              NotifyX API
                    |
          +---------+---------+
          |         |         |
          v         v         v
      PostgreSQL   Redis   Rate Limiter
          |
          | Transactional Outbox
          v
        Kafka
          |
          v
 Notification Orchestrator
          |
          | Check Preferences
          v
   Delivery Processing
          |
          v
     Provider Router
          |
          v
    Email Provider
        (Brevo)
```

## How It Works

1. An internal service authenticates with NotifyX and obtains a JWT.
2. The service submits a notification request through the REST API.
3. NotifyX authenticates and authorizes the request and checks idempotency.
4. The notification and corresponding outbox event are persisted in PostgreSQL within the same transaction.
5. The outbox publisher publishes pending events to Kafka.
6. The notification orchestrator consumes events and coordinates processing.
7. User notification preferences are checked to determine eligible channels.
8. Eligible deliveries are processed asynchronously through the provider layer.
9. Delivery results are persisted, and failed deliveries are retried according to the configured retry policy.
10. Application and processing metrics are exposed for monitoring.

## Getting Started

### Prerequisites

- Java 21
- Docker
- Docker Compose
- Maven (or the included Maven Wrapper)

### 1. Clone the Repository

```bash
git clone <YOUR_GITHUB_REPOSITORY_URL>
cd NotifyX
```

### 2. Configure Environment Variables

Create a `.env` file in the project root.

```env
JWT_SECRET=YOUR_BASE64_JWT_SECRET

NOTIFYX_BOOTSTRAP_ENABLED=true
NOTIFYX_BOOTSTRAP_CLIENT_ID=order-service
NOTIFYX_BOOTSTRAP_CLIENT_SECRET=YOUR_CLIENT_SECRET
NOTIFYX_BOOTSTRAP_SCOPES=users:write,users:read,preferences:read,preferences:write,notifications:write,notifications:read

BREVO_SMTP_KEY=YOUR_BREVO_API_KEY
BREVO_SMTP_EMAIL=YOUR_VERIFIED_SENDER_EMAIL
BREVO_SMTP_USER=NotifyX
```

Generate a JWT secret:

```bash
openssl rand -base64 32
```

Never commit `.env` or real credentials to GitHub.

### 3. Start Infrastructure

```bash
docker compose up -d
```

The Docker Compose setup starts:

- PostgreSQL
- Apache Kafka
- Kafka UI
- Redis
- Prometheus
- Grafana

### 4. Configure Prometheus

```bash
mkdir -p "$HOME/prometheus-config"
cp prometheus.yml "$HOME/prometheus-config/prometheus.yml"
```

### 5. Run the Application

Load environment variables and start NotifyX:

```bash
set -a
source .env
set +a

./mvnw spring-boot:run
```

The application runs at:

`http://localhost:8080`

Flyway automatically applies database migrations during startup.

## Service URLs

| Service | URL |
|---|---|
| NotifyX API | http://localhost:8080 |
| Kafka UI | http://localhost:8081 |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |
| PostgreSQL | localhost:5432 |
| Redis | localhost:6379 |

## API Testing

The project includes a `CURL_REQUEST` file containing API examples for:

- Service authentication and JWT generation
- User creation and retrieval
- Managing notification preferences
- Creating notifications
- Checking notification status
- Testing Redis caching and cache invalidation
- Authentication and authorization failures

APIs can be tested using CURL or Postman.

## Testing

Run the test suite using the Maven Wrapper:

```bash
./mvnw clean test
```

## Current Scope & Limitations

- Email delivery is implemented using the Brevo API.
- SMS and Push channels have preference support and extensible provider abstractions; actual provider integrations are not currently implemented.
- The project is backend-only and does not include a client-facing gateway.
- PostgreSQL is the source of truth for persistent application data.
- Redis is used for caching and distributed rate limiting.

---

**NotifyX — A Distributed Notification Backend built with reliability, asynchronous processing, and fault tolerance in mind.**