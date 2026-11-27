# MedConsult

### Medical Consultation Microservices Platform

A production-style reference implementation of a medical consultation system built
with **Spring Boot 3/JDK 17**, **React**, **PostgreSQL**, **RabbitMQ**, and **Kubernetes**.</br> It demonstrates real-world microservice patterns: cross-service validation, asynchronous messaging, resilient retries, live UI updates via SSE, 
horizontal autoscaling, and reproducible local/cluster deployment.


## Table of Contents

1. [Architecture](#architecture)
2. [Tech Stack](#tech-stack)
3. [Project Structure](#project-structure)
4. [Prerequisites](#prerequisites)
5. [Quick Start (Docker Compose)](#quick-start-docker-compose)
6. [Quick Start (Kubernetes)](#quick-start-kubernetes)
7. [Services Reference](#services-reference)
8. [API Reference](#api-reference)
9. [Database Schema](#database-schema)
10. [Message Flow](#message-flow)
11. [Email Delivery & Retry](#email-delivery-retry)
12. [Live UI Updates (SSE)](#live-ui-updates-sse)
13. [Configuration](#configuration)
14. [Scripts](#scripts)
15. [Kubernetes Manifests](#kubernetes-manifests)
16. [Autoscaling](#autoscaling)
17. [Troubleshooting](#troubleshooting)
18. [Known Limitations](#known-limitations)
19. [Roadmap](#roadmap)


## Architecture

**Data flow at a glance**

1. The React app fetches `/api/consultations` (via Nginx proxy).
2. `consult-service` calls `user-service` to validate the patient/doctor exist
   with the correct role and to capture their names and email addresses.
3. The consultation is persisted in `consultationdb` (database).
4. On commit, a `ConfirmationMessage` is published to RabbitMQ (topic exchange
   `consultation.exchange`, routing key `consultation.confirmed`).
5. `email-service` consumes the message and sends a confirmation email via SMTP.
6. `email-service` PATCHes the resulting delivery status (`SENT` / `FAILED`) back
   to `consult-service`.
7. `consult-service` broadcasts an SSE event, and the React page refreshes live.

## Tech Stack


| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.2 (Spring Boot 4.1 compatible), Spring Web, Spring Data JPA, Spring AMQP |
| Database | PostgreSQL 15 (one cluster, two databases: `userdb`, `consultationdb`) |
| Messaging | RabbitMQ 3.13 (management image) |
| SMTP (dev) | MailHog |
| Frontend | React 18, Vite 5, Nginx |
| Container | Docker, multi-stage builds (`eclipse-temurin:17-jre-alpine`) |
| Orchestration | Kubernetes (minikube locally) |
| Autoscaling | HorizontalPodAutoscaler (CPU-based) |
| Live updates | Server-Sent Events (SSE) |


## Project Structure

```
microservices/
\u2502
\u251c\u2500\u2500 README.md 					\u2192 Documentation
\u251c\u2500\u2500 docker-compose.yml 			\u2192 local dev: postgres, rabbitmq, mailhog
\u251c\u2500\u2500 seed.sh 					\u2192 create users + consultations
\u251c\u2500\u2500 reset.sh 					\u2192 truncate tables (compose flow)
\u251c\u2500\u2500 start.sh / stop.sh 			\u2192 local dev: all services + frontend
\u251c\u2500\u2500 start-k8s.sh / stop-k8s.sh 	\u2192 minikube deploy / teardown
\u251c\u2500\u2500 dev.sh 						\u2192 auxiliary startup script 
\u251c\u2500\u2500 redeploy.sh 				\u2192 rebuild one service image + rollout restart
\u2502
\u251c\u2500\u2500 k8s/ 							# Kubernetes manifests
\u2502 \u251c\u2500\u2500 00-namespace.yaml
\u2502 \u251c\u2500\u2500 01-secrets.yaml
\u2502 \u251c\u2500\u2500 02-postgres.yaml
\u2502 \u251c\u2500\u2500 03-rabbitmq.yaml
\u2502 \u251c\u2500\u2500 04-user-service.yaml
\u2502 \u251c\u2500\u2500 05-consult-service.yaml
\u2502 \u251c\u2500\u2500 06-email-service.yaml 		# includes MailHog
\u2502 \u251c\u2500\u2500 07-frontend.yaml
\u2502 \u251c\u2500\u2500 hpa-user-service.yaml
\u2502 \u251c\u2500\u2500 hpa-consult-service.yaml
\u2502 \u251c\u2500\u2500 hpa-email-service.yaml
\u2502 \u2514\u2500\u2500 hpa-frontend.yaml
\u2502
\u251c\u2500\u2500 user-service/ 					# CRUD for users (patients, doctors, admins)
\u2502 \u251c\u2500\u2500 Dockerfile
\u2502 \u2514\u2500\u2500 src/main/java/com/microservice/user/...
\u2502
\u251c\u2500\u2500 consult-service/ 				# CRUD for consultations (publishes AMQP events)
\u2502 \u251c\u2500\u2500 Dockerfile
\u2502 \u2514\u2500\u2500 src/main/java/com/microservice/consult/...
\u2502
\u251c\u2500\u2500 email-service/ 					# RabbitMQ consumer, sends confirmation emails
\u2502 \u251c\u2500\u2500 Dockerfile
\u2502 \u2514\u2500\u2500 src/main/java/com/microservice/email/...
\u2502
\u2514\u2500\u2500 frontend/ 						# React SPA + Nginx proxy
\u251c\u2500\u2500 Dockerfile
\u251c\u2500\u2500 nginx.conf
\u2514\u2500\u2500 src/...
```

## Prerequisites

### Local development
- JDK 17 (`java -version`)
- Maven 3.9+ (`mvn -v`)
- Node.js 20+ (`node -v`)
- Docker 24+ with Compose v2 (`docker compose version`)

### Kubernetes
- minikube 1.32+ (`minikube version`)
- kubectl 1.28+ (`kubectl version --client`)
- The `metrics-server` addon (enabled by `start-k8s.sh`)


## Quick Start (Docker Compose)

```
# 1. Start infrastructure (postgres + rabbitmq + mailhog)
docker compose up -d

# 2. Start the three Spring Boot services + React dev server
./start.sh

# 3. Seed the database
./seed.sh

# 4. Open the app
#    React    \u2192 http://localhost:5173
#    MailHog  \u2192 http://localhost:8025

# 5. Stop everything:
./stop.sh           # keep DB volume
./stop.sh --wipe    # wipe DB volume + logs
```
**Note:** start.sh backgrounds the Maven services and the Vite dev server,
tracking their PIDs in .logs/*.pid.</br> stop.sh reads those PIDs and terminates
the processes, plus sweeps for any orphan listeners on 8081\u20138083.


## Quick Start (Kubernetes)

```
# 1. Bring up minikube, build images inside its daemon, apply manifests,
#     create HPAs, and start port-forwards. Takes 1\u20133 min on a warm cache.
./start-k8s.sh

# 2. Seed via the forwarded ports
./seed.sh

# 3. Open the app
#    React    \u2192 http://localhost:8080
#    MailHog  \u2192 http://localhost:8025
#    API      \u2192 http://localhost:8082/api/consultations

# 4. Stop everything:
./stop-k8s.sh           # clear DB contents, scale apps to 0, keep namespace
./stop-k8s.sh --wipe    # delete namespace + PVCs
```

### What start-k8s.sh does? (in order)

1. minikube start (if not running) and minikube addons enable metrics-server.

2. eval $(minikube docker-env) and build four images into minikube\u2019s daemon.

3. Apply 00-namespace, 01-secrets, 02-postgres, 03-rabbitmq, ..., Wait for
their rollouts.

4. Apply the four app Deployments (no spec.replicas) and then the four HPAs.

5. Manually scale each app Deployment to 1 replica to break the
\u201cHPA cannot scale from zero\u201d deadlock.

6. Wait until each Deployment reaches its minReplicas (2).

7. Kill orphan port-forwards, start new ones for frontend, mailhog,
user-service, and consult-service, tracking PIDs in .k8s-logs/*.pid.

8. curl the frontend and consult-service as a sanity check; abort if either
is unreachable.


## Services Reference

| Service | Port | Responsibility | Stateless? |
|---------|------|----------------|------------|
| `user-service` | `8081` | CRUD for users (patients, doctors, admins). Exposes `/api/users`, `/api/seed/users` | \u2705 |
| `consult-service` | `8082` | CRUD for consultations. Validates users via HTTP. Publishes AMQP events. Exposes SSE. | \u2705 |
| `email-service` | `8083` | Consumes AMQP messages, sends SMTP emails, PATCHes delivery status back to consult-service | \u2705 |
| `frontend` | `80` (k8s) / `5173` (dev) | React SPA + Nginx reverse proxy for `/api/*` | \u2705 |
| `postgres` | `5432` | Two databases: `userdb`, `consultationdb` | \u274c Stateful |
| `rabbitmq` | `5672` / `15672` | Message broker (topic exchange) | \u274c Stateful |
| `mailhog` | `1025` / `8025` | Local SMTP sink with web UI | \u2705 |

---
### API Reference

**user-service \u2014 :8081**

| Method | Path | Description |
|---------|------|----------------|
| POST | /api/users | Create a user (validates email uniqueness) |
| GET | /api/users | List all users |
| GET | /api/users/{id} | Get one user |
| GET | /api/users/role/{role} | Filter by role (PATIENT, DOCTOR, ADMIN) |
| PUT | /api/users/{id} | Update a user |
| DELETE | /api/users/{id} | Delete a user |
| POST | /api/seed/users | Bulk-create users (skips duplicates by email) |

---
### Example \u2014 create a doctor

```
curl -X POST localhost:8081/api/users \
  -H 'Content-Type: application/json' \
  -d '{"name":"Dr. Ana Silva","email":"ana@clinic.com","role":"DOCTOR"}'
```

</br>

**consult-service \u2014 :8082**

| Method | Path | Description |
|---------|------|------------|
| POST | /api/consultations | Create (validates both users via HTTP + publishes email event) |
| GET | /api/consultations | List all |
| GET | /api/consultations/{id} | Get one |
| GET | /api/consultations/{id}/detail | Enriched with patient/doctor names |
| GET | /api/consultations/patient/{id} | Filter by patient |
| GET | /api/consultations/doctor/{id} | Filter by doctor |
| PUT | /api/consultations/{id} | Full update |
| PATCH | /api/consultations/{id}/status/{status} | Change consultation status |
| PATCH | /api/consultations/{id}/email-status/{status} | Called by email-service |
| POST | /api/consultations/{id}/retry-email | Retry a FAILED email |
| DELETE | /api/consultations/{id} | Delete |
| POST | /api/seed/consultations | Bulk-create |
| GET | /api/events/consultations | SSE stream (data:changed on every mutation) |

---
### Example \u2014 schedule a consultation

```
curl -X POST localhost:8082/api/consultations \
 -H 'Content-Type: application/json' \
 -d '{"patientId":4,"doctorId":1,"scheduledAt":"2026-12-01T10:00:00","reason":"Headache"}'
```

Error responses

All endpoints return RFC 7807-ish JSON on error:

```
{
  "timestamp": "2026-11-16T14:20:42.890Z",
  "status": 404,
  "error": "Not Found",
  "message": "User not found: 42"
}
```

| Status | Meaning |
|--------|---------|
| 400 |	Validation error (missing fields, invalid role, scheduledAt not in future) |
| 404 |	User or consultation not found |
| 409 |	Email already registered |
| 503 |	user-service unreachable from consult-service |


## Database Schema

**userdb.users**


| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | PK |
| name | varchar(120) | NOT NULL |
| email | varchar(180) | NOT NULL, UNIQUE |
| role | varchar(20) | NOT NULL, CHECK IN (PATIENT, DOCTOR, ADMIN) |
| created_at | timestamptz | NOT NULL |

---
</br>

**consultationdb.consultations**


| Column | Type | Constraints |
|--------|------|-------------|
| id | BIGSERIAL | PK |
| patient_id | bigint | NOT NULL (FK enforced app-side) |
| doctor_id | bigint | NOT NULL |
| scheduled_at | timestamp | NOT NULL |
| reason | varchar(500) | NOT NULL |
| notes | varchar(2000) | NULL |
| status | varchar(20) | NOT NULL, CHECK IN (SCHEDULED, IN_PROGRESS, COMPLETED,  CANCELLED) |
| email_status | varchar(20) | NOT NULL, DEFAULT PENDING, CHECK IN (PENDING, SENT, FAILED) |
| created_at | timestamptz | NOT NULL |

---
</br>

> Cross-database foreign keys are not enforced at the DB level.</br>
Integrity is maintained by `consult-service` validating both users via `user-service`
before every write.


## Message Flow

```
 consult-service.create()
    \u251c\u2500\u2500 HTTP GET /api/users/{patientId}  (validate PATIENT)
    \u251c\u2500\u2500 HTTP GET /api/users/{doctorId}   (validate DOCTOR)
    \u251c\u2500\u2500 DB INSERT consultations
    \u251c\u2500\u2500 after commit:
    \u2502   \u251c\u2500\u2500 SSE broadcast "changed"
    \u2502   \u2514\u2500\u2500 AMQP publish ConfirmationMessage
    \u2502
 RabbitMQ topic exchange \u2192 queue \u2192 email-service consumes
    \u251c\u2500\u2500 mailSender.send(...)
    \u2514\u2500\u2500 HTTP PATCH /api/consultations/{id}/email-status/SENT|FAILED
              \u2502
              \u2514\u2500\u2500 consult-service.afterCommit \u2192 SSE broadcast "changed"
```

#### Message payload (consultation.confirmed):

```
{
  "consultationId": 12,
  "patientName": "Jo�o Costa",
  "patientEmail": "joao@mail.com",
  "doctorName": "Dr. Ana Silva",
  "scheduledAt": "2026-12-01T10:00:00",
  "reason": "Headache"
}
```
Serialized with **_JacksonJsonMessageConverter_** (Jackson 3 / Spring AMQP 4).</br>
The record must be identical in both **_consult-service_** and **_email-service_**.


## Email Delivery & Retry

State transitions of **_emailStatus_**

      create()
         \u2502
         \u25bc
     \u250c\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2510     consumer OK          \u250c\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2510
     \u2502 PENDING \u2502 \u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500 \u25b6 \u2502 SENT  \u2502
     \u2514\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2518                          \u2514\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2518
         \u2502
         \u2502 consumer throws
         \u25bc
     \u250c\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2510       user clicks         \u250c\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2510
     \u2502 FAILED \u2502 \u2500\u2500 "Reenviar e-mail" \u2500\u2500 \u25b6 \u2502PENDING \u2502 (publish again)
     \u2514\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2518                           \u2514\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2518

. **PENDING** means \u201cin flight.\u201d It should last <5 s in the happy path. If it
persists, it usually indicates a stuck consumer (see Troubleshooting).

. **FAILED** makes the retry card appear in the sidebar.

The retry endpoint re-publishes the same message. A second **FAILED** after
retry is possible; the UI simply keeps showing the card.

### Testing the failure path

```
# Stop MailHog (SMTP down, consumer up \u2192 message fails)
kubectl scale deployment/mailhog --replicas=0 -n medconsult

# Create a consultation (status will be FAILED after ~1s)
curl -X POST localhost:8082/api/consultations \
  -H 'Content-Type: application/json' \
  -d '{"patientId":4,"doctorId":1,"scheduledAt":"2026-12-20T09:00:00","reason":"Test"}'

# Restore SMTP, click "Reenviar e-mail" in the sidebar, row flips to SENT
kubectl scale deployment/mailhog --replicas=1 -n medconsult
```

Stopping email-service (rather than MailHog) produces PENDING, not
FAILED, because the message stays unacked in RabbitMQ and is redelivered when
the consumer returns. Only SMTP errors reach the FAILED state.


## Live UI Updates (SSE)

The React page subscribes to **_/api/events/consultations_** and re-fetches the
list whenever the server sends **_data:changed_**.

Backend \u2014 ConsultationEventController keeps a CopyOnWriteArrayList of
SseEmitters and exposes broadcast(String). Every mutating service method
calls broadcast("changed") via afterCommit(...) so the browser never sees
stale data:

```
private void afterCommit(Runnable action) {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override public void afterCommit() { action.run(); }
                });
    } else {
        action.run();
    }
}
```
Nginx \u2014 the SSE stream requires proxy_http_version 1.1 and
proxy_set_header Connection '', otherwise Nginx buffers and the browser
never receives events:

```
location /api/ {
  proxy_pass http://consult-service:8082/api/;
  proxy_http_version 1.1;
  proxy_set_header Connection '';
  proxy_buffering off;
  proxy_cache off;
  proxy_read_timeout 24h;
  proxy_set_header X-Accel-Buffering no;
}
```
Frontend \u2014 App.jsx:

```
useEffect(() => {
  let alive = true;
  load();

  const es = new EventSource('/api/events/consultations');
  es.onmessage = () => { if (alive) load(true); };
  es.onerror   = (e) => console.warn('SSE error', e);

  return () => { alive = false; es.close(); };
}, []);
```
Single-replica caveat: the emitter list lives in one JVM. If you scale
consult-service to 2+ replicas, an event broadcast by replica A reaches
only the browsers connected to A. To fix, fan out \u201cchanged\u201d through a
RabbitMQ topic exchange and have each replica re-broadcast locally.


## Configuration

Each Spring Boot service has two profiles:

File	Used by	DB host	AMQP host	User-service URL
application.yml	local dev	localhost:5432	localhost:5672	localhost:8081
application-k8s.yml	Kubernetes	postgres:5432	rabbitmq:5672	http://user-service:8081
Activate the k8s profile via SPRING_PROFILES_ACTIVE=k8s (already set in the
Deployment manifests).

Secrets
The k8s Deployments read secrets via secretKeyRef from:

Secret	Keys	Used by
db-secret	username, password	postgres, user-service, consult-service
rabbitmq-secret	username, password	rabbitmq, consult-service, email-service
smtp-secret	username, password	email-service
01-secrets.yaml contains dev credentials only. In production, create the
secrets out-of-band (ExternalSecrets, SealedSecrets, Vault) \u2014 never commit
real passwords.

SMTP timeouts (critical)
Without these, a stuck SMTP connection blocks the consumer thread forever and
the row stays PENDING with no error log:

yaml
spring:
  mail:
    properties:
      mail.smtp.connectiontimeout: 5000
      mail.smtp.timeout: 5000
      mail.smtp.writetimeout: 5000


## Scripts

Script	Purpose
start.sh	Compose up + start the three Spring services and React dev server in background
stop.sh	Kill tracked PIDs + docker compose down (--wipe also removes volumes)
start-k8s.sh	minikube up + build images + apply manifests + HPAs + port-forwards
stop-k8s.sh	Kill forwards + clear DB in place (--wipe deletes the namespace)
seed.sh	Create 8 users + 8 consultations (statuses cycled) with dynamic ID lookup
reset.sh	Truncate all tables (compose flow)
redeploy.sh <svc>	Rebuild one image inside minikube + kubectl rollout restart
All scripts are idempotent, log to .logs/ (compose) or .k8s-logs/
(Kubernetes), and tolerate missing state.


## Kubernetes Manifests

File	Contains
00-namespace.yaml	Namespace/medconsult
01-secrets.yaml	Three Secrets (dev credentials)
02-postgres.yaml	ConfigMap (init.sql) + Service (headless) + StatefulSet + PVC
03-rabbitmq.yaml	Deployment + Service
04-user-service.yaml	Deployment (no replicas field) + Service
05-consult-service.yaml	Same
06-email-service.yaml	Deployment + Service for email-service, plus Deployment + Service for mailhog
07-frontend.yaml	Deployment + Service (LoadBalancer)
hpa-*.yaml	One HorizontalPodAutoscaler per stateless service
replicas policy:

Workload	spec.replicas	Managed by
user-service, consult-service, email-service, frontend	omitted	HPA
postgres (StatefulSet)	1	manual (operator when HA-ready)
rabbitmq (Deployment)	1	manual (operator when clustered)
mailhog	1	manual


> If you `kubectl apply` a Deployment with no `replicas` **and no HPA exists**, Kubernetes defaults the replica count to `0`. That is the deadlock `start-k8s.sh` prevents by scaling each Deployment to 1 right after applying the HPAs.


## Autoscaling

Each stateless service ships with a CPU-based HPA:

HPA	minReplicas	maxReplicas	Target CPU	Notes
user-service-hpa	2	5	70%	
consult-service-hpa	2	6	70%	Higher ceiling: user-facing API
email-service-hpa	2	4	75%	Consumers tolerate higher CPU
frontend-hpa	2	4	60%	Static content, scales early
Prerequisites:

1. metrics-server must be enabled and healthy:

```
minikube addons enable metrics-server
kubectl top pods -n medconsult   # values, not <unknown>
```

2. Each container must declare resources.requests.cpu. The HPA interprets
averageUtilization: 70 as 70% of that request. Without it, the target
column shows <unknown>.

Scale-up from zero: HPA cannot scale from 0 to non-zero with CPU metrics
(there is no Pod to measure). Break the deadlock with:

```
kubectl scale deployment/<service> --replicas=1 -n medconsult
```

start-k8s.sh does this automatically after applying the HPAs.

Verify the HPA is healthy:

```
kubectl describe hpa consult-service-hpa -n medconsult
# ScalingActive  True
# AbleToScale    True
```
 
## Troubleshooting

ErrImagePull / ImagePullBackOff
The image isn't inside minikube's Docker daemon. Rebuild:

```
eval $(minikube docker-env)
docker build -q -t user-service:1.0.0 ./user-service
kubectl rollout restart deployment/user-service -n medconsult
```

The eval only affects the current terminal; if you open a new one, re-run
it before building.

READY 0/0 on a Deployment
The Deployment has no spec.replicas and no HPA (or the HPA is disabled
because the target is at 0). Fix:

```
kubectl scale deployment/<service> --replicas=1 -n medconsult
```

#### HPA TARGETS: <unknown>/70%
Two causes:

1. metrics-server not ready \u2192 kubectl top pods -n medconsult also fails.
Fix: minikube addons enable metrics-server and wait 60 s.

2. Container has no resources.requests.cpu \u2192 add it and re-apply.

#### Email stuck at PENDING
. Consumer is down: kubectl logs deployment/email-service -n medconsult
shows nothing for that consultation.

. Consumer is hung: rabbitmqctl list_queues shows messages_unacknowledged: 1.
Add the SMTP timeouts (see Configuration) and rebuild email-service.

. PATCH back to consult-service failed: the logs show
Could not update email status for N. The row stays PENDING; fix with:

```
curl -X PATCH localhost:8082/api/consultations/N/email-status/SENT
```

### Page doesn't update live

1. curl -N http://localhost:8082/api/events/consultations \u2014 direct to
consult-service. If it emits data:changed on a mutation, backend is fine.

2. curl -N http://localhost:8080/api/events/consultations \u2014 through Nginx.
If it hangs, nginx.conf is missing proxy_http_version 1.1 /
proxy_set_header Connection ''. Rebuild frontend.

### Namespace not found
stop-k8s.sh --wipe deletes it. Recreate with ./start-k8s.sh.

### Service "frontend" has no running pods from minikube service
The frontend Deployment has 0 replicas. See READY 0/0 above. Use
kubectl port-forward svc/frontend 8080:80 -n medconsult as an alternative.


## Known Limitations

These are conscious choices for a learning/demo project, not production gaps
that went unnoticed:

. Secrets in Git: 01-secrets.yaml contains dev passwords. Production must
use a secret manager.

. Single-node stateful services: Postgres and RabbitMQ run as single
instances. True HA requires CloudNativePG (Postgres) and RabbitMQ Cluster
Operator respectively.

. SSE broadcaster is in-JVM: consult-service at 2+ replicas will only
reach browsers connected to the same replica. Fan-out via RabbitMQ needed for
multi-replica SSE.

. No authentication: endpoints are open. Production must add Spring
Security + OAuth2 (Keycloak).

. No ingress / TLS: the frontend Service is LoadBalancer; on minikube it
stays <pending> and is reached via port-forward.

. No distributed tracing: OpenTelemetry instrumentation is not wired up.

. N+1 in the frontend: App.jsx fetches /api/consultations/{id}/detail
per row. A batch endpoint (/api/consultations/batch-detail) would cut
requests by ~16� for 8 rows.

. ddl-auto: update: convenient for dev, dangerous in production. Use
Flyway or Liquibase before any real deployment.


## Roadmap

Ordered by value/cost ratio for the next iteration:

1. Batch detail endpoint in consult-service and a corresponding
user-service /api/users/batch \u2014 removes the N+1 in the frontend.

2. Flyway migrations for both databases.

3. SMTP timeouts + retry-with-backoff in email-service\u2019s updateStatus
\u2014 closes the \u201cstuck PENDING\u201d failure mode.

4. Spring Security + Keycloak \u2014 protect the APIs and add a login screen.

5. OpenTelemetry \u2014 traces across the four services with Jaeger.

6. RabbitMQ Cluster Operator and CloudNativePG \u2014 real HA for the
stateful services.

7. KEDA on queue depth for email-service \u2014 scale on messages-ready
instead of CPU.

8. Ingress + cert-manager \u2014 replace LoadBalancer with a proper
Ingress, TLS, and rate limiting.

          
## License

MIT (or your preferred license). This is a learning project; use it as a
starting point, not as a production template.

### How to use this file

Save it as `README.md` at the project root (`microservices/README.md`). It is the first thing a new contributor sees when they open the repository on GitHub/GitLab, so keep it in sync with the code \u2014 in particular, update the **Roadmap** and **Known Limitations** sections whenever you actually implement one of those items, and bump the versions in **Tech Stack** when Spring Boot or React moves.

If you want to split this into a docs site later, the sections map cleanly to `docs/architecture.md`, `docs/api.md`, `docs/kubernetes.md`, etc., with the README becoming a shorter landing page that links to each one.
             
