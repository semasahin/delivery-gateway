# Delivery Management System

A highly available and fault-tolerant REST API for managing e-commerce deliveries.

## Tech Stack
- **Java 21**
- **Spring Boot 3.3.5**
- **Spring Data JPA**
- **MySQL**
- **Lombok**
- **Maven**
- **JUnit 5 & Mockito** (Unit Testing)

---

## System Architecture

The application is built using a **Layered Architecture** with **Spring Boot**:

| Layer | Components | Responsibility |
|-------|-----------|----------------|
| **Presentation** | Controllers | HTTP request handling, input validation, serialization |
| **Business Logic** | Services | Core business rules, coordination |
| **Data Access** | Repositories | Database operations via Spring Data JPA |
| **Cross-Cutting** | Filters, Interceptors | Authentication (`ApiKeyFilter`), Auditing (`AuditFilter`) |

---

## High Availability & Fault Tolerance

### Pattern: Database-Backed Durable Task Queue

This system implements a Database-Backed Durable Task Queue to ensure high availability and data integrity without the overhead of external message brokers. It guarantees that once a request is accepted, it will be processed eventually, even in the event of system failures.

The `delivery_tasks` table acts as the queue, providing the same durability guarantee without any external infrastructure.
The pattern is built on three complementary mechanisms:

---

### Mechanism 1 — Atomic Task Persistence (Zero Data Loss)

Every delivery request is first validated and persisted to the delivery_tasks table as PENDING within an atomic @Transactional block. By committing the task to the database before any processing occurs, we eliminate data loss risks during JVM crashes. The system returns an HTTP 202 Accepted response immediately after the DB commit, ensuring that the database serves as the single source of truth.

If the JVM crashes, the task remains in `PENDING` state and the reconciliation scheduler will pick it up automatically on the next run.

**No request is ever silently lost.**


---

### Mechanism 2 — Async Processing (Non-Blocking Throughput)

Once the task is securely committed, a `DeliveryTaskCreatedEvent` is published. We use a @TransactionalEventListener(phase = AFTER_COMMIT) to ensure that the asynchronous worker only starts after the database record is physically visible. This prevents race conditions where an async thread might try to read a task that hasn't been committed yet. The processing is handled via @Async methods, maximizing throughput by offloading heavy API logic from the main request threads.

---

### Mechanism 3 — Scheduler-Based Retry with SKIP LOCKED (Crash Recovery & HA)

A background scheduler acts as the system's "safety net" by periodically (every 5 minutes) scanning for stuck PENDING, FAILED, or stale PROCESSING tasks. To support multi-instance environments (e.g., multiple Kubernetes Pods), the query utilizes FOR UPDATE SKIP LOCKED. This allows each instance to claim a unique batch of tasks without double-processing or blocking other instances. The scheduler uses an `updated_at` threshold to correctly identify actively processing tasks vs. tasks that failed mid-flight, providing a robust self-healing mechanism.


#### Retry Logic

```
Every 5 minutes:
    SELECT ... FOR UPDATE SKIP LOCKED (batch of 50)

    For each task:
        IF retryCount >= 3  → log warning, skip (requires manual investigation)
        ELSE                → deserialize rawPayload → reprocess
```

Task lifecycle:

```
PENDING ──► PROCESSING ──► COMPLETED
                │
                └──► FAILED ──► (scheduler retries) ──► PROCESSING
                                         │
                                         └── retryCount >= 3: stays FAILED
                                             (requires manual investigation)
```

When `retryCount` reaches the maximum (3), the task stays `FAILED` permanently — it is never deleted. It remains visible in the database for manual investigation:

```sql
SELECT * FROM delivery_tasks
WHERE status = 'FAILED' AND retry_count >= 3;
```

---

### Failure Scenario Summary

| Scenario | What Happens | Recovery |
|----------|-------------|----------|
| JVM crash **before** async starts | Task stays `PENDING` in DB | Scheduler picks it up within 5 minutes |
| JVM crash **during** async | Task stays `PROCESSING`* | Scheduler detects stale task, resets and retries |
| Async processor throws exception | Task marked `FAILED`, retryCount++ | Scheduler retries up to 3 times |
| **Two instances poll the same tasks** | **SKIP LOCKED ensures disjoint batches** | **No duplicate processing** |
| DB temporarily unavailable | `@Transactional` rolls back, HTTP 500 returned | Client can retry; idempotency via tracking number |
| Duplicate tracking number submitted | `ConflictException` (409) | Idempotency enforced at service layer |
| Task fails 3 times consecutively | Task stays `FAILED`, scheduler skips | Manual query + investigation |

---

### Scalability Note

This pattern is well-suited for **low-to-medium throughput** (hundreds of requests per minute). The scheduler polls the DB every 5 minutes, which is efficient at this scale.

If the system needs to handle **thousands of requests per second**, DB polling would become a bottleneck. The right evolution is to introduce a **message broker (Kafka, RabbitMQ)** as the async transport layer. The `delivery_tasks` table would then become a true *Transactional Outbox*, with a relay process publishing events from it to the broker — enabling independent horizontal scaling of consumers from the API.

---


## Running the Application

1. Make sure you have **Java 21** installed on your system.
2. **Run via Docker Compose**  
   The command below will start both the MySQL database and the Spring Boot application together.
```bash
docker-compose up -d
```
*(No further steps required. The application will be available at `http://localhost:8080`)*

   ```
### Quick Start Guide

1. Onboard: New e-commerce companies are registered via the Admin API. Admin endpoints (`/admin/**`) are secured via `AdminApiKeyFilter` which requires the static `admin.api-key` (default: `admin-api-key-12345`) to be passed as `X-API-KEY` header.
2. Integrate: The Admin API generates a unique `X-API-KEY` for each integration. The `ApiKeyFilter` strictly separates company data for non-admin endpoints.
3. Authenticate: Add `X-API-KEY: {your_key}` to your headers for all `/deliveries/` requests.
4. Operations:
     - POST `/deliveries`: Create a delivery 
     - GET `/deliveries`: Search deliveries
     - GET `/deliveries/{trackingNumber}`: Track delivery status (Seamlessly queries both the async task queue and completed deliveries to return real-time status)
     - PATCH `/deliveries/{trackingNumber}/status`: Update status.
     
## Notes 
- The AuditFilter automatically intercepts all relevant traffic (/admin, /deliveries). It captures the entire request/response cycle, including HTTP status codes, full JSON payloads, and the performing company's identity.
- Users can query delivery records through a flexible DeliverySearchCriteria. And built-in support for configurable pagination ensures the system remains performant even with millions of records.
```

---

## API Testing

Once the application is running, the APIs will be available on `http://localhost:8080`.

### Option 1: Swagger UI (API Documentation)
You can view the interactive API documentation and test the endpoints directly from your browser by navigating to:
**[http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)**

### Option 2: Postman Collection
For the easiest testing experience, you can use the provided [Postman Collection](delivery-gateway.postman_collection.json).
Simply open Postman, go to **Import > File**, and upload the `delivery-gateway.postman_collection.json` file located in the root directory. This collection contains all necessary endpoints and sample payloads.

---



### Data Dictionary

- **`company`** — Registered e-commerce integrations. `api_key` is the authentication credential. Only `is_active=true` companies can submit deliveries.
- **`delivery`** — Actual delivery records. Always scoped to the authenticated company — cross-company data access is impossible.
- **`delivery_task`** — The durable task queue. Stores the full `raw_payload` (serialized JSON request) enabling any task to be replayed. Lifecycle: `PENDING → PROCESSING → COMPLETED | FAILED`.
- **`audit_log`** — Append-only record of every API request and response: method, URI, status code, request/response payloads, remote IP, and company name.
