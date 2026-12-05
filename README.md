
# NotifyX 🚀
### Distributed Notification Backend

NotifyX is a backend notification platform built using Java and Spring Boot. It enables internal services to send notifications asynchronously through a centralized system.

It uses Kafka for event-driven processing, PostgreSQL for persistent storage, and Redis for caching and distributed rate limiting.

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot
- **Database:** PostgreSQL, Spring Data JPA
- **Messaging:** Apache Kafka
- **Caching & Rate Limiting:** Redis, Lua
- **Security:** Spring Security, JWT
- **Migrations:** Flyway
- **Monitoring:** Prometheus, Grafana
- **Infrastructure:** Docker Compose

## Key Features

- **Asynchronous Processing:** Kafka-based event-driven notification processing.
- **Reliable Event Publishing:** Transactional Outbox Pattern to prevent event loss between database transactions and Kafka publishing.
- **Idempotency:** PostgreSQL-backed request idempotency to prevent duplicate notification creation.
- **User Preferences:** Channel-specific notification preferences for Email, SMS, and Push.
- **Redis Caching:** Cache-Aside strategy for user profiles and notification preferences.
- **Distributed Rate Limiting:** Atomic Lua-based Token Bucket algorithm using Redis.
- **Delivery Reliability:** Configurable retries, exponential backoff, failure tracking, and recovery of stale deliveries.
- **Authentication & Authorization:** JWT-based service-to-service authentication with scope-based access control.
- **Monitoring:** Application and processing metrics using Prometheus and Grafana.

## Architecture

```text
Internal Service
      |
      | REST API + JWT
      v
  NotifyX API
      |
      v
  PostgreSQL ---- Redis
      |
      | Transactional Outbox
      v
     Kafka
      |
      v
 Notification Orchestrator
      |
      v
 Delivery Processing
      |
      v
  Provider Router
      |
      v
  Email Provider (Brevo)
```

## How It Works

1. An internal service authenticates with NotifyX and submits a notification request.
2. NotifyX validates the request and checks idempotency.
3. The notification and outbox event are stored in PostgreSQL within the same transaction.
4. The outbox publisher publishes events to Kafka.
5. The orchestrator processes events and checks user notification preferences.
6. Eligible deliveries are processed asynchronously through the provider layer.
7. Failed deliveries are retried with exponential backoff, and stale processing records are recovered.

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

You can test the APIs using CURL or Postman.

## Current Scope

- Email delivery is implemented using the Brevo API.
- SMS and Push channels have preference support and extensible provider abstractions; provider integrations are not currently implemented.
- The project is backend-only and intended for local development and system-design demonstration.
