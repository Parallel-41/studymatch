# Security Scan and API Testing (#128, #129)

Security verification performed on **2026-12-02** against commit `6a2c013` (`main`) in accordance with brief §12.1 and §12.2.

---

## 1. Automated Passive Scan with OWASP ZAP (#128 — Brief §12.1)

### Execution Steps
1. Started the local MySQL 8.4 database (`docker compose up -d`) and the Spring Boot backend (`./mvnw spring-boot:run`) listening on `http://localhost:8080` with all Flyway migrations (`v1`–`v12`) applied.
2. Executed the official OWASP ZAP baseline passive scan via Docker against the running REST API and exported the HTML report to [`docs/quality/zap-report.html`](./zap-report.html):
   ```bash
   docker run --rm -v "${PWD}/docs/quality:/zap/wrk/:rw" -t ghcr.io/zaproxy/zaproxy:stable \
     zap-baseline.py -t [http://host.docker.internal:8080/api/students](http://host.docker.internal:8080/api/students) -r zap-report.html
   ```

### Summary of Results
- **URLs scanned:** 6
- **Failures (`FAIL-NEW`):** 0
- **Warnings (`WARN-NEW`):** 3 (all Low / Informational risk)
- **Passed rules (`PASS`):** 65 (including SQL injection passive checks, debug error disclosure, stack trace leaks, sensitive data in URLs, and vulnerable libraries)

### Alert Analysis

#### Alert 1 — `X-Content-Type-Options Header Missing` (Rule `10021`, Low)
- **Meaning:** The HTTP response does not include `X-Content-Type-Options: nosniff`, which instructs browsers not to MIME-sniff a response away from the declared `Content-Type`.
- **Affected component:** REST API endpoints (`GET http://localhost:8080/api/students`, `200 OK`).
- **Real problem or false positive:** **Low-risk real configuration gap (mostly informational for a JSON API).** Because the backend serves `application/json` payloads rather than user-uploaded HTML/scripts, MIME-sniffing exploitation is negligible here, though hardened production APIs still include `nosniff`.
- **Corrective action needed or not:** **Deferred to v1.1 (#185).** Security headers are intentionally omitted in this prototype; explicit HTTP hardening headers (`X-Content-Type-Options: nosniff`, `Cache-Control: no-store`) will be added in v1.1 (#185) alongside authentication (ADR-0005, without Spring Security).

#### Alert 2 — `Cross-Origin-Resource-Policy Header Missing or Invalid` (Rule `90004`, Low)
- **Meaning:** The response lacks a `Cross-Origin-Resource-Policy` (CORP) header restricting other origins from embedding or reading the resource via cross-origin subresource requests.
- **Affected component:** REST API endpoints (`GET http://localhost:8080/api/students`, `200 OK`).
- **Real problem or false positive:** **Expected behaviour in our local architecture (false positive).** StudyMatch has no CORS configuration: the React frontend (`http://localhost:5173`) calls the backend through the **Vite dev proxy**, making all API requests same-origin.
- **Corrective action needed or not:** **No action needed for v1.0.0.** Setting explicit cross-origin and hardening headers is left for v1.1 (#185).

#### Alert 3 — `Storable and Cacheable Content` (Rule `10049`, Informational)
- **Meaning:** Responses do not contain explicit `Cache-Control: no-store` directives, meaning intermediate proxies or browsers could cache API responses.
- **Affected component:** `GET /api/students` (`200 OK`) and `404 Not Found` responses (`/`, `/api`, `/robots.txt`, `/sitemap.xml`).
- **Real problem or false positive:** **Informational finding.** `GET /api/students` returns non-sensitive demo data in a single-user local environment, and the `404` paths are standard spider probes.
- **Corrective action needed or not:** **Deferred to v1.1 (#185).** Endpoints returning student profiles or generated groups will set `Cache-Control: no-store` once user authentication is introduced in v1.1 (#185).

---

## 2. Manual API Security Tests (#129 — Brief §12.2)

Executed against `http://localhost:8080` and saved under the **`Security — manual API tests (brief §12.2)`** folder in [`postman/StudyMatch.postman_collection.json`](../../postman/StudyMatch.postman_collection.json).

### Summary Table

| Test | Input / Request | Expected behaviour | Observed behaviour | Conclusion |
|---|---|---|---|---|
| **1. Changed / non-existent identifier** | `GET /api/students/999999` | HTTP `404 Not Found` with standard `ApiError` JSON contract and no internal stack trace | Returned HTTP `404 Not Found` (`"message": "Student with id 999999 not found"`) with clean `ApiError` fields | **Pass** |
| **2. Potentially malicious text (SQLi & XSS)** | `POST /api/grouping-contexts` with `name`: `"Test ' OR 1=1 -- <script>alert(1)</script>"` | Parameterized JPA query stores string literally without SQL execution or `500` error | Returned HTTP `201 Created` with exact literal string preserved in `name` | **Pass** |
| **3. Invalid / oversized input** | `POST /api/grouping-contexts` with 150-char `name` (> 120 limit, rule R11) | Bean Validation rejects payload with HTTP `400 Bad Request` | Returned HTTP `400 Bad Request` (`"message": "name: name must not exceed 120 characters"`) | **Pass** |

### Detailed Evidence

#### Test 1 — Changed / Non-Existent Identifier
- **Test:** Sent `GET http://localhost:8080/api/students/999999` using a non-existent student ID.
- **Expected behaviour:** The API rejects the lookup cleanly with HTTP `404 Not Found` using the standard `ApiError` JSON contract, without exposing internal stack traces or database details.
- **Observed behaviour:** Returned HTTP `404 Not Found` (`Content-Type: application/json`) with body:
  ```json
  {
    "timestamp": "2026-12-02T17:56:35.228467700Z",
    "status": 404,
    "error": "Not Found",
    "message": "Student with id 999999 not found",
    "path": "/api/students/999999"
  }
  ```
- **Conclusion:** **Pass.** `GlobalExceptionHandler` maps missing domain entities to a controlled `404` response without leaking internal implementation details.

#### Test 2 — Potentially Malicious Text (SQL Injection & XSS Payload)
- **Test:** Sent `POST http://localhost:8080/api/grouping-contexts` with SQL injection and script tags in the `name` field:
  ```json
  {
    "name": "Test ' OR 1=1 -- <script>alert(1)</script>",
    "description": "SQL and XSS probe"
  }
  ```
- **Expected behaviour:** Spring Data JPA / Hibernate binds parameters safely without executing injected SQL or throwing a `500` syntax error, storing and returning the string as literal text (which React escapes on render).
- **Observed behaviour:** Returned HTTP `201 Created` (`Location: http://localhost:8080/api/grouping-contexts/2`) with the exact literal string preserved in `name`:
  ```json
  {
    "id": 2,
    "name": "Test ' OR 1=1 -- <script>alert(1)</script>",
    "description": "SQL and XSS probe",
    "createdAt": "2026-12-02T17:57:46.045342400Z",
    "studentIds": []
  }
  ```
- **Conclusion:** **Pass.** Parameterized queries prevent SQL injection, and the REST API treats special characters and script tags as inert JSON string data.

#### Test 3 — Invalid / Oversized Input
- **Test:** Sent `POST http://localhost:8080/api/grouping-contexts` with a 150-character `name` exceeding the 120-character domain limit (business rule **R11**).
- **Expected behaviour:** Jakarta Bean Validation rejects the payload before reaching the service/database layer and returns HTTP `400 Bad Request` with a clear field error message.
- **Observed behaviour:** Returned HTTP `400 Bad Request` with body:
  ```json
  {
    "timestamp": "2026-12-02T17:57:50.946892Z",
    "status": 400,
    "error": "Bad Request",
    "message": "name: name must not exceed 120 characters",
    "path": "/api/grouping-contexts"
  }
  ```
- **Conclusion:** **Pass.** Input size constraints are enforced at the API boundary with a structured `400` validation error.

---

## 3. Known Limitations

- **No authentication or authorization in this version:** As scoped for the v1.0.0 prototype, StudyMatch does not implement user sign-in, session tokens, or role-based access control (RBAC) between teachers and students (UC-03 is deferred). The frontend accesses the backend through the Vite dev proxy (same-origin, with no CORS configuration), and all `/api/**` endpoints are openly accessible on the local host without credentials. User authentication, role checks, and HTTP security headers are planned for **v1.1 (#185)** following **ADR-0005** (custom session authentication without Spring Security).
