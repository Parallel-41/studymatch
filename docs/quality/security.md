# Security Assessment: v1.0 vs v1.1 (#128, #129, #185)

This document records the security verification of StudyMatch across two milestones:
- **v1.0.0 (`6a2c013`, 2026-12-02):** Unauthenticated baseline prototype (#128, #129).
- **v1.1.0 (`c41601b`, 2026-12-10):** Authenticated API with opaque session tokens, role-based access control (`ADMIN`, `TEACHER`, `STUDENT`), and account lockout (`ADR-0005`, #172, #173, #185).

---

## 1. v1.0 vs v1.1 Security Posture Comparison

| Security Control | v1.0.0 (`6a2c013`) | v1.1.0 (`c41601b` + ADR-0005) | Delta / Verification Status |
|---|---|---|---|
| **Authentication** | None (open `/api/**` on localhost) | Opaque 256-bit bearer tokens stored as SHA-256 hashes (`auth_session`), BCrypt (`cost=10`) passwords | **Improved** — `401` enforced on unauthenticated requests |
| **Authorization (RBAC)** | None | `AccessRules` deny-by-default filter for `ADMIN`, `TEACHER`, `STUDENT` | **Improved** — `403` enforced on unauthorized roles & IDOR |
| **Brute-force protection** | None | Account locks for 5 minutes after 5 consecutive failed logins (`429 Too Many Requests`) | **Improved** — verified via repeated login attempts |
| **Account enumeration** | N/A | Constant-time BCrypt check (a hash of a random value made at startup, #187) on single attempts; `429` lockout applies only to existing accounts | **Documented trade-off (ADR-0005)** — verified |
| **Security response headers** | Missing `X-Content-Type-Options` and `Cache-Control: no-store` | `X-Content-Type-Options: nosniff` and `Cache-Control: no-store` emitted by `AuthFilter` | **Improved** — ZAP `10021` resolved (`WARN-NEW` reduced 3 to 2) |
| **OWASP ZAP passive scan** | Unauthenticated (`PASS: 65`, `WARN-NEW: 3`, `FAIL-NEW: 0`) | Authenticated `Bearer` session (`PASS: 66`, `WARN-NEW: 2`, `FAIL-NEW: 0`) | **Improved** — 0 high/medium findings |
| **CSV import abuse (`v1.1-B8`, #179)** | N/A | Admin only; up to 1 MB and 1000 students; cells that a spreadsheet would run are refused; all the students are saved or none; each imported student gets an account whose random initial password is returned once in the `201` (#239), never logged or stored in clear | **Verified** — see tests 7a–7g |

---

## 2. v1.1 Authenticated OWASP ZAP Passive Scan (#185)

### Execution Steps
1. Started MySQL 8.4 (`docker compose up -d`) and the Spring Boot backend with security enabled (`./mvnw spring-boot:run "-Dspring-boot.run.arguments=--studymatch.security.enabled=true"`).
2. Signed in as `admin@upt.pt` (`POST /api/auth/login`) to obtain a valid session token.
3. Ran the OWASP ZAP baseline passive scan injecting `Authorization: Bearer <token>` via ZAP's `replacer` configuration, exporting `docs/quality/zap-report-v2.html`.

### Summary of Results (v1.1 vs v1.0)
- **URLs scanned:** 6
- **Failures (`FAIL-NEW`):** 0 (unchanged)
- **Warnings (`WARN-NEW`):** **2** (down from 3 in v1.0)
- **Passed rules (`PASS`):** **66** (up from 65 in v1.0)

### Alert Analysis (v1.1)
1. **Resolved — `X-Content-Type-Options Header Missing` (`10021`):** `AuthFilter` now adds `X-Content-Type-Options: nosniff` on API responses; rule `10021` moved from `WARN-NEW` in v1.0 to `PASS` in v1.1.
2. **Remaining — `Cross-Origin-Resource-Policy Header Missing or Invalid` (`90004`, Low):** Expected in StudyMatch's architecture where the Vite frontend proxies `/api` requests as same-origin without cross-origin resource sharing.
3. **Remaining — `Non-Storable Content` (`10049`, Informational):** Triggered because `Cache-Control: no-store` prevents proxy/browser caching of authenticated student data — desirable security behavior rather than a vulnerability.

---

## 3. v1.1 Manual & Scripted Security Tests (#185)

Executed on **2026-12-10** against `http://localhost:8080` with `studymatch.security.enabled=true` using demo accounts (`admin@upt.pt`, `teacher1@upt.pt`, `teacher2@upt.pt`, and student #1).

| # | Test Scenario | Request / Input | Expected Behaviour | Observed Behaviour | Conclusion |
|---|---|---|---|---|---|
| **1** | **401 without token** | `GET /api/students` (no `Authorization` header) | HTTP `401 Unauthorized` | Returned HTTP `401 Unauthorized` | **Pass** |
| **2a** | **403 per role (`STUDENT` write)** | `POST /api/students` with `STUDENT` token | HTTP `403 Forbidden` | Returned HTTP `403 Forbidden` | **Pass** |
| **2b** | **403 per role (`TEACHER` admin delete)** | `DELETE /api/students/1` with `TEACHER` token | HTTP `403 Forbidden` | Returned HTTP `403 Forbidden` | **Pass** |
| **3a** | **Tampered token** | `GET /api/auth/me` with last 4 chars replaced by `0000` | SHA-256 hash lookup misses; HTTP `401 Unauthorized` | Returned HTTP `401 Unauthorized` | **Pass** |
| **3b** | **Expired / invalidated token** | `POST /api/auth/logout` followed by `GET /api/auth/me` with same token | Session deleted; HTTP `401 Unauthorized` | Returned HTTP `401 Unauthorized` | **Pass** |
| **4** | **IDOR across students** | Student #1 token calling `GET /api/students/1/profile` vs `GET /api/students/2/profile` | `200 OK` on own profile; `403 Forbidden` on student #2 | `200 OK` for `/students/1/profile`, `403 Forbidden` for `/students/2/profile` | **Pass** |
| **5** | **Login brute-force lock (ADR-0005)** | 6 consecutive failed `POST /api/auth/login` attempts on `teacher2@upt.pt` | Attempts 1-4 return `401`; attempt 5 locks account for 5 min and returns `429` | Attempts 1-4 returned `401`; attempts 5-6 returned `429 Too Many Requests` | **Pass** |
| **6** | **Account enumeration via lock (ADR-0005)** | 6 consecutive failed logins on non-existent `nobody-exists@upt.pt` vs existing `teacher2@upt.pt` | `429` triggers only for existing emails (ADR-0005 trade-off) | All 6 attempts for `nobody-exists@upt.pt` returned `401 Unauthorized` while `teacher2@upt.pt` locked at #5 with `429` | **Confirmed (ADR-0005)** |
| **7a** | **CSV import: role check** | `POST /api/imports/students` with a `TEACHER` and with a `STUDENT` token | HTTP `403 Forbidden` | `403` both times ("Your account cannot do this.") | **Pass** |
| **7b** | **CSV import: malformed file** | Empty file; binary file; no header; a quote that never closes; a form without boundary | HTTP `400 Bad Request` | `400` every time, with the line and the reason for the files. The form without boundary gave `500` at first: fixed in #179 | **Pass** |
| **7c** | **CSV import: oversized file** | 1 MB + 1 byte, 2 MB, 5 MB and 12 MB; 1001 students | HTTP `400 Bad Request` | `400` every time. Above 2 MB the server closed the connection without an answer at first: fixed in #179 | **Pass** |
| **7d** | **CSV import: formula injection** | A name that starts with `=`, `+`, `-`, `@`, tab or carriage return | HTTP `400 Bad Request`, not saved | `400` with the line and the column; nothing saved | **Pass** |
| **7e** | **CSV import: SQLi and XSS** | Names `Robert'); DROP TABLE student;--` and `<script>alert(1)</script>` | Stored as text | `201`; both names stored and read back as written | **Pass** |
| **7f** | **CSV import: partial failure** | A file whose second student is refused by the database | No student is saved | `409`; the first student is not saved either | **Pass** |
| **7g** | **CSV import: initial passwords** | Import two students, then sign in with a returned password | Each student has a `STUDENT` account; the password appears only in the `201` | `201` with one `initialPassword` per student; sign-in with it `200`; the passwords are not in the logs (#239) | **Pass** |

Tests 7a–7f ran on **2026-12-11** against the branch of #179, and 7g on **2026-12-12** against the branch of #239. `StudentImportApiIntegrationTest` repeats 7a–7d, 7f and 7g on every build, and `StudentImportValidatorTest` the tab and the carriage return of 7d.

---

## 4. Baseline v1.0.0 Results (#128, #129 — Historical Reference)

### 4.1 v1.0 Unauthenticated OWASP ZAP Scan (`6a2c013`)
- Report: `docs/quality/zap-report.html`
- Result: **6 URLs**, **`FAIL-NEW: 0`**, **`WARN-NEW: 3`** (`10021 X-Content-Type-Options Missing`, `90004 CORP Header Missing`, `10049 Storable and Cacheable Content`), **`PASS: 65`**.

### 4.2 v1.0 Manual API Tests (`6a2c013`)
1. **Non-existent identifier (`GET /api/students/999999`):** Returned HTTP `404 Not Found` (`"Student with id 999999 not found"`) via `ApiError` without stack trace disclosure (**Pass**).
2. **SQLi & XSS payload (`POST /api/grouping-contexts` with `"Test ' OR 1=1 -- <script>alert(1)</script>"`):** Stored literally via parameterized JPA queries (`201 Created`) without SQL execution (**Pass**).
3. **Oversized input (`POST /api/grouping-contexts` with 150-char `name` > 120 limit):** Rejected with HTTP `400 Bad Request` (`"name: name must not exceed 120 characters"`) (**Pass**).
