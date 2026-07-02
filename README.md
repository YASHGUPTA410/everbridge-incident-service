# Everbridge Incident Intake Service

An enterprise-ready, Spring Boot-based backend service designed to intake and manage the lifecycle of emergency field incidents (e.g., facility outages, weather events, security breaches) with high observability, request tracing, and structured JSON logs.

---

## Production-Grade Senior Features

1. **Request Tracing & Log Correlation (MDC Tracing)**:
   * Integrates a servlet filter (`CorrelationIdFilter`) that intercepts every request.
   * Extracts or generates a unique Correlation ID (UUID) for each request, injecting it into the SLF4J **MDC (Mapped Diagnostic Context)** and returning it in the response header (`X-Correlation-ID`).
   * Logback automatically appends this ID as a top-level JSON key (`correlationId`) in all logs produced during the request, allowing downstream engines (Splunk/ELK) to trace request life cycles end-to-end.
2. **Interactive API Documentation (OpenAPI / Swagger UI)**:
   * Fully integrated with Springdoc OpenAPI.
   * Swagger UI dashboard is available locally at: `http://localhost:8080/swagger-ui/index.html`.
   * Models and controller mappings are fully documented with annotations (`@Operation`, `@Schema`, etc.) describing constraints, payloads, and expected HTTP status codes.
3. **Database Schema Control (`schema.sql`)**:
   * Explicitly defines database tables, DDL constraints, and indexes in [schema.sql](file:///c:/Users/Dell/Desktop/Everbridge/src/main/resources/schema.sql).
   * Spring Boot runs this script at startup, and Hibernate's `ddl-auto` validation is set to `validate` to guarantee entity mappings match the SQL definitions precisely.
4. **Pagination & Sorting**:
   * Enhances `GET /incidents` to support paginated queries using Spring Data `Pageable` parameters (defaulting to page size 20, sorted by `createdAt` in descending order).
   * Returns a standard Spring Data `Page<IncidentResponse>` format.
5. **Idempotent Incident Intake (`POST /incidents`)**:
   * Gracefully processes duplicate requests containing `externalReferenceId`.
   * Returns `200 OK` (marked with header `X-Incident-Duplicate: true`) if details match an existing incident.
   * Returns `409 Conflict` if the details differ.
6. **Lifecycle Transitions (`PATCH /incidents/{id}/status`)**:
   * Validates status flow: `REPORTED` -> `INVESTIGATING` -> `RESOLVED` -> `CLOSED`.
   * Only allows forward progress transitions and rejects modifications on `CLOSED` incidents, returning a structured `422 Unprocessable Entity` error.

---

## Tech Stack & Architecture

* **Java 17** & **Spring Boot 3.3.1**
* **Spring Data JPA** & **H2 In-Memory Database**
* **Springdoc OpenAPI / Swagger UI** (v2.5.0)
* **Lombok**
* **Logstash Logback Encoder** (for structured JSON logging)
* **JUnit 5 & Mockito** (for robust unit and integration test coverage)

---

## Setup and Running Instructions

The project uses the Maven Wrapper (`mvnw`), so you only need a Java 17+ JDK installed locally.

### Running the Application

To start the application locally:
```bash
# Windows
.\mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

Once started:
* The server runs on `http://localhost:8080`.
* The **Swagger UI** is available at: `http://localhost:8080/swagger-ui/index.html`
* The **H2 In-Memory Database Console** is available at: `http://localhost:8080/h2-console`
  * **JDBC URL**: `jdbc:h2:mem:incidentdb`
  * **Username**: `sa`
  * **Password**: *(leave blank)*

### Running the Tests

To run the complete test suite (unit and integration tests):
```bash
# Windows
.\mvnw.cmd clean test

# Linux / macOS
./mvnw clean test
```

---

## API Documentation

### 1. Create Incident Report
* **Endpoint**: `POST /incidents`
* **Headers**:
  * `Content-Type: application/json`
  * `X-Correlation-ID: optional-correlation-uuid`
* **Body**:
```json
{
  "title": "Power outage in building A",
  "severity": "CRITICAL",
  "reportedBy": "Operator-7",
  "externalReferenceId": "REF-POWER-OUT"
}
```
* **Responses**:
  * `201 Created` - On successful intake.
  * `200 OK` (with header `X-Incident-Duplicate: true`) - On idempotent retry of identical report.
  * `409 Conflict` - On duplicate reference ID with mismatched details.
  * `400 Bad Request` - On validation failure (e.g. missing title).

### 2. Retrieve Incident Detail (with Audit Trail)
* **Endpoint**: `GET /incidents/{id}`
* **Response (`200 OK`)**:
```json
{
  "incident": {
    "id": "e2d5c3fa-7c98-4c8d-8a29-4a0b63b218f4",
    "title": "Power outage in building A",
    "severity": "CRITICAL",
    "reportedBy": "Operator-7",
    "externalReferenceId": "REF-POWER-OUT",
    "status": "REPORTED",
    "createdAt": "2026-07-02T17:21:22.473Z",
    "updatedAt": "2026-07-02T17:21:22.473Z"
  },
  "history": [
    {
      "id": "a1f9d2e7-cf89-4e20-9111-2b8a4f938c4d",
      "incidentId": "e2d5c3fa-7c98-4c8d-8a29-4a0b63b218f4",
      "action": "CREATED",
      "description": "Incident intake completed. Initial severity: CRITICAL",
      "previousValue": null,
      "newValue": "REPORTED",
      "performedBy": "Operator-7",
      "timestamp": "2026-07-02T17:21:22.473Z"
    }
  ]
}
```

### 3. Update Incident Status
* **Endpoint**: `PATCH /incidents/{id}/status`
* **Body**:
```json
{
  "status": "INVESTIGATING",
  "updatedBy": "Dispatcher-2"
}
```
* **Responses**:
  * `200 OK` - On successful transition.
  * `422 Unprocessable Entity` - On illegal state transition (e.g. CLOSED -> INVESTIGATING).

### 4. Paginated & Filtered Incidents List
* **Endpoint**: `GET /incidents`
* **Query Parameters** (all optional):
  * `severity` (e.g. `CRITICAL`)
  * `status` (e.g. `REPORTED`)
  * `reportedBy` (e.g. `Operator` - partial case-insensitive text match)
  * `page` (default `0`)
  * `size` (default `20`)
  * `sort` (default `createdAt,desc`)
* **Response (`200 OK`)**: Paginated Spring Data `Page` JSON structure.
