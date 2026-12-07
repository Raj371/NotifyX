;;<div align="center">

# NotifyX

### A Distributed, Event-Driven Notification Backend

**Reliable notification orchestration with Kafka, PostgreSQL, Redis, and Spring Boot.**

<br/>

![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-6DB33F?logo=springboot&logoColor=white)
![Kafka](https://img.shields.io/badge/Apache%20Kafka-Event%20Streaming-231F20?logo=apachekafka&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1?logo=postgresql&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-7.4-DC382D?logo=redis&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

</div>

---

## Overview

**NotifyX** is a backend notification platform designed to accept notification requests from internal services and process them asynchronously.

Instead of making the calling service communicate directly with email or other notification providers, NotifyX exposes authenticated REST APIs, persists notification requests, and handles downstream processing through an event-driven workflow.

The project focuses on backend engineering concerns such as:

- Reliable event publication using the **Transactional Outbox Pattern**.
- Asynchronous processing with **Apache Kafka**.
- Duplicate-request protection through **API idempotency**.
- Per-user, per-channel notification preferences.
- Redis-backed caching and distributed request throttling.
- Delivery retries, failure tracking, and stale-work recovery.
- Service-to-service authentication using **JWT and scopes**.
- Operational metrics through **Spring Boot Actuator, Prometheus, and Grafana**.

> **Current provider support:** Email delivery is implemented using the Brevo API. SMS and Push are represented in the channel/preference model and provider abstraction, but production provider integrations for those channels are not included.

---

## Architecture

```mermaid
flowchart TD
    A["Internal Service"] -->|"REST + JWT"| B["NotifyX API"]
    B --> C["Authentication & Rate Limiting"]
    C --> D["Notification Service"]
    D --> E[("PostgreSQL")]
    E -->|"Notification + Outbox Event"| F["Outbox Publisher"]
    F --> G[["Kafka: notification-events"]]
    G --> H["Notification Orchestrator"]
    H --> I["User Preferences"]
    I <--> J[("Redis Cache")]
    H --> E
    H --> K[["Kafka: delivery-events"]]
    K --> L["Delivery Processor"]
    L --> M["Provider Router"]
    M --> N["Brevo Email API"]
    L --> E
    O["Retry & Recovery Schedulers"] --> E
    P["Prometheus"] --> Q["Grafana"]
    B --> P
    L --> P
```

### Notification lifecycle

1. An internal service requests an access token and calls the NotifyX REST API.
2. NotifyX validates the service identity, permissions, request, and idempotency key.
3. The notification and its outbox event are persisted in the same PostgreSQL transaction.
4. The outbox publisher publishes pending events to Kafka.
5. The orchestrator consumes the event, checks the recipient's channel preferences, and creates the required delivery records.
6. Delivery events are processed asynchronously through the provider router.
7. Failed deliveries are retried with backoff; stale in-progress deliveries are periodically recovered.
8. Notification status can be queried through the REST API.

Kafka consumers use persistent processing records and delivery records to support duplicate-event handling. The workflow is designed for **at-least-once event processing**, not a claim of end-to-end exactly-once delivery.

---

## Key Features

| Feature | Implementation |
|---|---|
| Asynchronous processing | Kafka topics and consumer groups |
| Reliable event publication | PostgreSQL Transactional Outbox |
| Duplicate request protection | Idempotency key, payload hash, and database constraints |
| Event deduplication | Persistent processed-event records |
| User preferences | Independent EMAIL, SMS, and PUSH preferences |
| Cache strategy | Redis Cache-Aside for user/profile and preference data |
| Distributed rate limiting | Atomic Redis Lua Token Bucket, keyed by service client |
| Authentication | Service credentials exchanged for short-lived JWTs |
| Authorization | Scope-based endpoint access |
| Delivery reliability | Retry scheduling, exponential backoff, stale-delivery recovery |
| Database migrations | Flyway |
| Observability | Actuator, Micrometer, Prometheus, Grafana |

### Rate-limiting policy

The current Token Bucket configuration uses:

- **Capacity:** 100 requests.
- **Refill rate:** 100 tokens per minute.
- **Identity:** Authenticated service client ID.
- **Coordination:** Atomic Lua execution in Redis.

The bucket is shared through Redis, so application instances using the same Redis deployment coordinate against the same client bucket.

### Delivery retry policy

- Maximum attempts: **3 total attempts**.
- Retry delays: **5 seconds**, then **10 seconds**.
- Retry scheduler polling interval: **5 seconds**.
- Stale `PROCESSING` delivery recovery interval: **60 seconds**.

---

## Technology Stack

**Backend**
- Java 21
- Spring Boot
- Spring Web MVC
- Spring Security
- Spring Data JPA / Hibernate
- Spring Data Redis
- Spring Kafka

**Storage and messaging**
- PostgreSQL
- Apache Kafka
- Redis
- Flyway

**Security and reliability**
- JWT (JJWT)
- Scope-based authorization
- Transactional Outbox
- API idempotency
- Redis Lua scripting

**Monitoring and infrastructure**
- Docker Compose
- Prometheus
- Grafana
- Spring Boot Actuator / Micrometer

**Email provider**
- Brevo Transactional Email API

---

## Getting Started

### Prerequisites

Install the following before running the project:

| Requirement | Version |
|---|---|
| Java JDK | 21 |
| Maven | 3.9+ recommended |
| Docker | Recent version |
| Docker Compose | v2 |

Verify your local setup:

```bash
java -version
mvn -version
docker --version
docker compose version
```

### 1. Clone the repository

```bash
git clone <YOUR_GITHUB_REPOSITORY_URL>
cd NotifyX
```

Replace the repository URL with your actual GitHub URL.

### 2. Configure environment variables

Create a `.env` file in the project root. **Never commit this file.**

Generate a Base64-encoded JWT signing secret:

```bash
openssl rand -base64 32
```

Use the generated value for `JWT_SECRET`.

Example `.env` structure:

```dotenv
# JWT signing key (Base64-encoded; generate your own)
JWT_SECRET=REPLACE_WITH_GENERATED_BASE64_SECRET

# Initial internal service registration
NOTIFYX_BOOTSTRAP_ENABLED=true
NOTIFYX_BOOTSTRAP_CLIENT_ID=order-service
NOTIFYX_BOOTSTRAP_CLIENT_SECRET=REPLACE_WITH_STRONG_CLIENT_SECRET
NOTIFYX_BOOTSTRAP_SCOPES=users:write,users:read,preferences:read,preferences:write,notifications:write,notifications:read

# Brevo API credentials used by NotifyX email delivery
BREVO_API_KEY=REPLACE_WITH_BREVO_API_KEY
BREVO_SENDER_EMAIL=YOUR_VERIFIED_SENDER_EMAIL
BREVO_SENDER_NAME=NotifyX

# Optional: SMTP settings used by Grafana email notifications in Docker Compose
BREVO_SMTP_USER=REPLACE_WITH_BREVO_SMTP_LOGIN
BREVO_SMTP_KEY=REPLACE_WITH_BREVO_SMTP_KEY
```

Notes:

- `BREVO_API_KEY` is used by the NotifyX email provider.
- `BREVO_SMTP_USER` and `BREVO_SMTP_KEY` are used by the Grafana SMTP configuration in Docker Compose.
- These are different credential fields. Configure them only if you need the corresponding integration.
- The sender email must be verified with Brevo.
- Spring Boot does not automatically load a generic `.env` file when launched directly from the shell. Export its variables before starting the application:

```bash
set -a
source .env
set +a
```

### 3. Configure the Prometheus file mount

The supplied `docker-compose.yml` mounts Prometheus configuration from:

```text
$HOME/prometheus-config/prometheus.yml
```

Create that path and copy the repository configuration:

```bash
mkdir -p "$HOME/prometheus-config"
cp prometheus.yml "$HOME/prometheus-config/prometheus.yml"
```

The included Prometheus configuration scrapes the application at `host.docker.internal:8080`. This is suitable for the usual Docker Desktop setup on macOS and Windows. On Linux, adjust the scrape target to match your host/container networking setup.

### 4. Start infrastructure

Start PostgreSQL, Kafka, Kafka UI, Redis, Prometheus, and Grafana:

```bash
docker compose up -d
```

Check container status:

```bash
docker compose ps
```

Useful local interfaces:

| Component | URL |
|---|---|
| NotifyX API | `http://localhost:8080` |
| Kafka UI | `http://localhost:8081` |
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |
| PostgreSQL | `localhost:5432` |
| Kafka | `localhost:9092` |
| Redis | `localhost:6379` |

Grafana's default local login is commonly `admin` / `admin` on a fresh volume; change the password on first login. Configure a Prometheus data source in Grafana using `http://prometheus:9090` from within the Docker network.

### 5. Run NotifyX

In a separate terminal, from the project root:

```bash
set -a
source .env
set +a

mvn spring-boot:run
```

The application starts on port `8080` by default. Flyway applies the database migrations during startup.

To build and run tests:

```bash
mvn clean test
mvn clean package
```

---

## API Walkthrough

All protected endpoints require a service JWT in the `Authorization` header.

### 1. Generate a service access token

The bootstrap configuration registers the initial service client on startup when `NOTIFYX_BOOTSTRAP_ENABLED=true`.

```bash
curl -X POST http://localhost:8080/api/v1/auth/token \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "order-service",
    "clientSecret": "REPLACE_WITH_YOUR_SERVICE_CLIENT_SECRET"
  }'
```

Copy the returned `accessToken` and use it as `YOUR_ACCESS_TOKEN` below. The token lifetime is **15 minutes**.

### 2. Create a recipient

```bash
curl -X POST http://localhost:8080/api/v1/users \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN" \
  -d '{
    "name": "NotifyX Test User",
    "email": "YOUR_VERIFIED_TEST_RECIPIENT_EMAIL",
    "phoneNumber": "9876543210"
  }'
```

Save the returned user UUID as `YOUR_USER_ID`.

### 3. Read channel preferences

```bash
curl http://localhost:8080/api/v1/users/YOUR_USER_ID/preferences \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN"
```

New users receive default preferences for the available channels. Preference reads use Redis Cache-Aside.

### 4. Update a channel preference

For example, disable email notifications:

```bash
curl -X PUT http://localhost:8080/api/v1/users/YOUR_USER_ID/preferences/EMAIL \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN" \
  -d '{
    "enabled": false
  }'
```

Supported channel values: `EMAIL`, `SMS`, `PUSH`.

### 5. Create a notification

The currently implemented email template is `ORDER_PLACED`. Its payload requires `orderId`, `amount`, and `currency`.

```bash
curl -X POST http://localhost:8080/api/v1/notifications \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN" \
  -H "Idempotency-Key: order-1001-notification" \
  -d '{
    "userId": "YOUR_USER_ID",
    "templateCode": "ORDER_PLACED",
    "payload": {
      "orderId": "ORD-1001",
      "amount": "1500",
      "currency": "INR"
    }
  }'
```

Save the returned notification UUID as `YOUR_NOTIFICATION_ID`.

**Idempotency behavior:** send the same key with the same request payload to avoid creating a duplicate notification. Reusing the same key with a different payload is rejected. A request whose matching idempotency operation is still in progress is also rejected for the caller to retry later.

### 6. Check notification status

```bash
curl http://localhost:8080/api/v1/notifications/YOUR_NOTIFICATION_ID \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN"
```

Possible notification statuses:

| Status | Meaning |
|---|---|
| `PENDING` | Notification accepted and awaiting processing |
| `PROCESSING` | At least one delivery is being processed |
| `COMPLETED` | All applicable deliveries completed successfully |
| `PARTIALLY_FAILED` | Some deliveries succeeded and at least one failed |
| `FAILED` | Delivery processing failed |

For the full set of example requests—including Redis cache checks and authentication failure cases—see [`CURL_REQUEST`](./CURL_REQUEST).

---

## API Reference

| Method | Endpoint | Required scope | Purpose |
|---|---|---|---|
| `POST` | `/api/v1/auth/token` | Public | Exchange service credentials for a JWT |
| `POST` | `/api/v1/users` | `users:write` | Create a recipient |
| `GET` | `/api/v1/users/{userId}` | `users:read` | Fetch recipient details |
| `GET` | `/api/v1/users/{userId}/preferences` | `preferences:read` | Fetch channel preferences |
| `PUT` | `/api/v1/users/{userId}/preferences/{channel}` | `preferences:write` | Update a channel preference |
| `POST` | `/api/v1/notifications` | `notifications:write` | Create a notification |
| `GET` | `/api/v1/notifications/{notificationId}` | `notifications:read` | Fetch notification status |

### Operational endpoints

| Endpoint | Purpose |
|---|---|
| `/actuator/health` | Application health |
| `/actuator/prometheus` | Prometheus metrics |

---

## Kafka Topics

NotifyX declares the following topics:

| Topic | Purpose |
|---|---|
| `notification-events` | Newly created notification events |
| `delivery-events` | Channel-specific delivery events |
| `notification-events.DLT` | Dead-letter topic for notification event processing |
| `delivery-events.DLT` | Dead-letter topic for delivery event processing |

The local Kafka configuration uses three partitions and a replication factor of one. This is a **local development setup**, not a production high-availability Kafka configuration.

---

## Project Structure

```text
NotifyX/
├── src/
│   ├── main/
│   │   ├── java/com/example/NotifyX/
│   │   │   ├── auth/             # Service authentication and JWT
│   │   │   ├── config/           # Security and application configuration
│   │   │   ├── delivery/         # Providers, delivery processing and retries
│   │   │   ├── idempotency/      # Idempotency records and reservations
│   │   │   ├── monitoring/       # Application and backlog metrics
│   │   │   ├── notification/     # Notification APIs and business logic
│   │   │   ├── orchestrator/     # Kafka consumers and orchestration
│   │   │   ├── outbox/           # Transactional outbox and publisher
│   │   │   ├── preference/       # Per-user channel preferences
│   │   │   ├── redis/            # Cache and Lua rate limiter
│   │   │   ├── serviceclient/    # Internal service registration
│   │   │   └── user/             # Recipient management
│   │   └── resources/
│   │       ├── db/migration/     # Flyway SQL migrations
│   │       └── application.yaml  # Application configuration
│   └── test/                     # Automated tests
├── docker-compose.yml
├── prometheus.yml
├── CURL_REQUEST
├── pom.xml
└── README.md
```

---

## Configuration Reference

| Variable | Required | Description |
|---|---|---|
| `JWT_SECRET` | Yes | Base64-encoded JWT signing key |
| `NOTIFYX_BOOTSTRAP_ENABLED` | For initial service setup | Enables initial service-client registration |
| `NOTIFYX_BOOTSTRAP_CLIENT_ID` | When bootstrap is enabled | Initial service client ID |
| `NOTIFYX_BOOTSTRAP_CLIENT_SECRET` | When bootstrap is enabled | Initial service client secret |
| `NOTIFYX_BOOTSTRAP_SCOPES` | When bootstrap is enabled | Comma-separated permissions |
| `BREVO_API_KEY` | For email delivery | Brevo API key |
| `BREVO_SENDER_EMAIL` | For email delivery | Verified sender email |
| `BREVO_SENDER_NAME` | No | Sender display name |
| `DB_URL` | No | Defaults to local PostgreSQL URL |
| `DB_USERNAME` | No | Defaults to `notification_user` |
| `DB_PASSWORD` | No | Defaults to `notification_pass` |
| `REDIS_HOST` | No | Defaults to `localhost` |
| `REDIS_PORT` | No | Defaults to `6379` |
| `KAFKA_BOOTSTRAP_SERVERS` | No | Defaults to `localhost:9092` |
| `SERVER_PORT` | No | Defaults to `8080` |

---

<div align="center">

**NotifyX — Decoupling notification requests from reliable delivery.**

</div>
