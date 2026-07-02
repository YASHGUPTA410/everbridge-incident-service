# AI Usage Report

This document outlines how AI-assisted development tools were leveraged to build, test, verify, and document the Everbridge Incident Intake Service, demonstrating responsible AI usage, validation, and transition from baseline MVP to enterprise-ready design.

---

## 1. AI Tools Used

* **Antigravity IDE**: Primary agentic runtime to manage dependencies, verify JDK 17 environments, execute test scopes, evaluate logs, and orchestrate the filesystem.
* **Gemini 3.5 Flash (High)**: Code reasoning engine used to design schemas, implement thread-safe MDC filters, and write type-safe Criteria filters.

---

## 2. Where AI Helped and Where It Didn't

### Where AI Helped
* **JPA Criteria Specification**: Generated the boilerplate CriteriaBuilder code for dynamic, combinable filtering.
* **MockMvc Test Scaffolding**: Rapidly generated API testing mocks, reducing manual testing boilerplates.
* **Filter Pattern Implementation**: Formulated the `OncePerRequestFilter` structure with thread context cleaning (`MDC.remove()`) to trace requests reliably.

### Where AI Didn't (Required Human Intervention)
* **Maven Surefire Naming Scope**: The AI generated integration tests with `*IT.java` naming, which Maven skipped by default. I renamed the class to `IncidentControllerTest.java` to guarantee automated execution during `./mvnw test`.
* **Outdated Dependency Scaffolding**: Initializer returned bad parent version tags and obsolete starters. I reconfigured the `pom.xml` to Spring Boot 3.3.1 parent and valid starters.
* **Database ddl-auto Alignment**: AI suggested keeping `ddl-auto=update` while writing a manual `schema.sql`. I altered this configuration to `ddl-auto=validate` to enforce schema constraints and prevent Hibernate from modifying our DB table structure implicitly.

---

## 3. Workflow & Prompt Example

> **Prompt:**
> "Create a servlet filter `CorrelationIdFilter.java` inheriting Spring's `OncePerRequestFilter`. It must check if an incoming HTTP request contains the header `X-Correlation-ID`. If absent, generate a new random UUID. Put this value into the SLF4J MDC using the key `correlationId` and write it into the HTTP response header `X-Correlation-ID`. In the `finally` block of the filter, remove the MDC key to prevent thread pool leaks."

---

## 4. Rejections & Modifications of AI Suggestions

1. **JPA Implicit Schemas**: Rejected JPA's implicit table generation. I created a robust [schema.sql](file:///c:/Users/Dell/Desktop/Everbridge/src/main/resources/schema.sql) defining primary/foreign keys, VARCHAR lengths, and performance indexes, while locking Hibernate down to `validate` mode.
2. **Pageable Integration**: Instead of returning an unbounded array on incident list searches, I refactored the listing APIs in the controller and service to bind standard `Pageable` attributes, returning a structured `Page` representation.
3. **MDC Tracing Cleanup**: Ensure that the correlation filter removes the thread-bound correlation key in a `finally` block to protect servlet container threads from cross-talk memory leaks.

---

## 5. Verification Process

1. **Automated Testing Suite**: Ran `./mvnw clean test` to execute all 18 unit and integration tests. Assertions were updated to verify:
   * Presence of the `X-Correlation-ID` header on all API calls.
   * Return of the paginated Spring Data `Page` JSON structure rather than a flat array.
2. **Interactive UI Verification**: Booted the service via `.\mvnw.cmd spring-boot:run` and opened the browser subagent to verify the Swagger UI at `http://localhost:8080/swagger-ui/index.html`. Confirmed that all models, schemas, and endpoints render cleanly.
3. **JSON MDC Log Verification**: Inspected startup and request logs to confirm the `correlationId` key is correctly outputted as a top-level attribute on every log line.

---

## 6. What I Would Do Differently for Production

If this service were being deployed to a production environment:

1. **Database Persistence**: Swap the H2 in-memory DB configuration for a clustered instance of PostgreSQL or MySQL.
2. **Database Migrations**: Integrate a tool like **Flyway** or **Liquibase** to manage incremental SQL schema updates and migrations.
3. **Spring Security**: Add authentication filters (OAuth2/JWT) and retrieve reporting operators (`reportedBy`) directly from the security context principal rather than parsing them from client request bodies.
4. **Log Shifting**: Configure Logback to ship JSON logs directly to a central collector (like Splunk or Logstash) via a network appender, rather than printing solely to stdout.
