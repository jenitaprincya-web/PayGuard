# PayGuard — Secure Payment Event & Alert Gateway

PayGuard receives payment logs, metrics, and alert webhooks from multiple payment providers. It verifies callers using HMAC-SHA256, hashed API keys, and JWT/RBAC, normalizes payloads into a canonical `PaymentEvent`, and routes events to PostgreSQL and SQS with a Dead Letter Queue (DLQ).

It also scores high-value transactions using a FastAPI and `scikit-learn` fraud detection service, with optional Amazon Bedrock explanations. Staff dashboard and audit APIs provide visibility into payment events, security, and alerts.

## Technology Stack

- Java 21 and Spring Boot 3
- PostgreSQL and Flyway
- Python, FastAPI, and scikit-learn
- AWS SQS and LocalStack
- Docker and Docker Compose
- Prometheus and Grafana
- Maven and JUnit 5
- Terraform
- GitHub Actions

## Repository Structure

- `api/` — Spring Boot payment gateway.
- `fraud-service/` — Python FastAPI fraud scoring service.
- `monitoring/` — Prometheus configuration and Grafana dashboards.
- `simulator/` — Demo payment traffic and security simulator.
- `k6/` — Load testing scripts.
- `infra/terraform/` — AWS infrastructure definitions.
- `docs/screenshots/` — Project demonstration screenshots.
- `.github/workflows/ci.yml` — GitHub Actions CI pipeline.

## Quick Start (Docker Compose)

### 1. Configure environment

If `.env` does not already exist, copy the example:

```powershell
Copy-Item .env.example .env
```

Update the placeholder values in `.env` with suitable local development secrets.

Never commit the real `.env` file to GitHub.

### 2. Start services

From the project root:

```powershell
docker compose up --build -d
```

### 3. Verify endpoints

| Service | URL |
|---|---|
| API Health | http://localhost:8080/actuator/health |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Fraud Service | http://localhost:8000/health |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |

## Demo Simulator

The simulator demonstrates payment events and security scenarios.

From the project root:

```powershell
python simulator\simulate.py
```

The demonstration includes:

- Normal UPI and card transactions.
- Payment provider outage events.
- High-value transaction fraud scoring.
- Suspicious transaction flagging.
- Tampered webhook signature rejection.

## Security Features

PayGuard includes:

- HMAC-SHA256 webhook signature verification.
- Protection against webhook replay.
- Hashed API key storage.
- JWT-based authentication.
- Role-Based Access Control (RBAC).
- Audit APIs for administrative activities.
- Restricted administrative access.

Security verification includes tests for unauthorized access to administrative audit endpoints.

## Testing

Run the Maven test suite:

```powershell
cd api
.\mvnw.cmd test
```

The project test suite verifies application functionality and security-related behavior.

The completed test run should report:

**BUILD SUCCESS**

## Monitoring and Observability

PayGuard uses Prometheus and Grafana to monitor application performance.

- Prometheus collects application metrics.
- Grafana displays monitoring dashboards.
- Spring Boot Actuator exposes health and metrics endpoints.
- HTTP request metrics support latency monitoring.

Open Grafana:

http://localhost:3000

Open Prometheus:

http://localhost:9090

## Screenshots

Project screenshots are available in `docs/screenshots/`.

| Screenshot | Description |
|---|---|
| 01-docker-containers.png | Docker containers running |
| 02-grafana-dashboard.png | Grafana monitoring dashboard |
| 03-swagger-ui.png | API documentation |
| 04-flagged-transaction.png | High-value transaction and webhook verification |
| 05-security-verification.png | Security test evidence |
| 06-maven-build-success.png | Maven test execution |
| 07-prometheus-targets.png | Prometheus target status |

## Infrastructure

Terraform definitions are available in:

`infra/terraform/`

They describe AWS infrastructure components such as:

- SQS queues and Dead Letter Queue.
- RDS PostgreSQL.
- Elastic Container Registry (ECR).

The local demonstration uses Docker Compose and LocalStack. Terraform infrastructure is included for deployment planning and is not applied as part of the local demonstration.

## Optional Amazon Bedrock Integration

Amazon Bedrock explanations can be enabled through environment configuration.

By default:

```env
BEDROCK_ENABLED=false
```

The core fraud scoring service works independently of this optional integration.

## Project Status

PayGuard demonstrates payment event processing, fraud-risk scoring, webhook security, role-based access control, automated testing, and application monitoring.