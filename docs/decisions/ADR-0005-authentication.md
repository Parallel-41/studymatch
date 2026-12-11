# ADR-0005 — Authentication: accounts, sessions and the security switch

- **Status:** Proposed — open for team comments in the PR of #172
- **Date:** 2026-12-04
- **Deciders:** Daniel, Guilherme, Erzhan, Hugo, Diego
- **Issue:** #172 (v1.1-B1); access rules per role follow in #173 (v1.1-B2)

## Context
Up to v1.0 the API is open: anyone who reaches it can read every student's history and profile and change the groups. v1.1 adds three kinds of users (admin, teacher, student) who must sign in, and #173 will then decide what each role may do.

Forces:
- The browser client (#180) and the Postman/Newman and JMeter suites call the API directly, so whatever we choose must be easy to send from all three.
- The rest of the team builds v1.1 in parallel (#173–#192). Turning authentication on breaks every request that has no token, so it must not happen in the same step as adding it.
- It is a course project: the design must be explainable and testable in a short presentation, and must not hide behaviour in framework defaults.

## Options considered
1. **Spring Security with JWT.** Standard and stateless, but tokens cannot be revoked before they expire (sign-out only deletes the token in the browser), and the full Spring Security filter chain secures every endpoint by default, which would break the open API and all tests at once.
2. **Spring Security with server-side HTTP sessions (cookie).** Easy sign-out, but cookies bring CSRF protection, and Postman, Newman and JMeter would have to carry a cookie jar.
3. **Opaque session tokens stored on the server, checked by one servlet filter; only `spring-security-crypto` for BCrypt.** (chosen)

## Decision
- **Accounts** (`user_account`, V13): e-mail (stored in lower case, unique), BCrypt password hash, role `ADMIN`/`TEACHER`/`STUDENT`, display name. A student account is always linked to exactly one student and the other roles never are (checked by the class and by a `CHECK` in the database). The link of a teacher account to a teacher record comes with #175, which creates the teacher table.
- **Sessions** (`auth_session`, V13): sign-in creates a random token of 256 bits (Base64URL, 43 characters). The database keeps **only its SHA-256**, so a copy of the database does not give working tokens. A session lasts `studymatch.security.session-duration` (default **8 h**). Sign-out deletes it; expired sessions are deleted at the next sign-in.
- **Endpoints:**
  - `POST /api/auth/login` `{email, password}` → `200 {token, expiresAt, user}`;
  - `GET /api/auth/me` → the signed-in user;
  - `POST /api/auth/logout` → `204`.

  The token is sent as `Authorization: Bearer <token>`. These three endpoints check the token themselves, so they work whether the switch below is on or off.
- **Errors** use `ApiError`:
  - `401` for a missing, unknown or expired token, and for a failed sign-in, always with the same message ("Wrong e-mail or password."), whether or not the e-mail exists;
  - `429` when the account is locked.
- **Brute force:** after **5 wrong passwords in a row** the account is locked for **5 minutes**; while locked even the right password is refused, and a successful sign-in resets the counter. When the e-mail does not exist the service still checks the password against a fixed BCrypt hash, so the response time does not reveal which e-mails exist.
- **The switch:** `AuthFilter` (a `OncePerRequestFilter` on `/api/*`) answers `401` for every request without a valid token except `GET /api/health`, `POST /api/auth/login` and `OPTIONS`. It is registered only when `studymatch.security.enabled=true`. In #172 the switch was **off** in `application.yml`, so nothing that existed changed. #173 turned it **on**, in the same pull request that adds the token to the Postman collection, the JMeter plan and the integration tests (after the sign-in page, #229).
- **Current user:** with the switch on, the filter keeps the user in the request; `CurrentUser.from(request)` gives it to the controllers (#173).
- **Access per role (#173):** after the token, the same filter checks `AccessRules` and answers `403` (`ApiError`) when the role may not do the request. One table in one class, so it is read and tested in one place (`AccessRulesTest`); anything not in it is refused for TEACHER and STUDENT, so a new endpoint needs its rule before those roles can use it.

  | Role | May |
  |---|---|
  | ADMIN | everything |
  | TEACHER | read students, their trajectories, profiles and quiz scores; read the catalogue (course units, competencies, programmes, teachers, quizzes); work on grouping contexts (owning a context is checked by #174), including the peer review summary of their contexts (#178) |
  | STUDENT | read their own student record, history and trajectory (`/history`, `/trajectory`), profile, explanations, self-assessment, quiz scores (`/quiz-scores`) and groups (`/groups`, #192: the group mates by name only, without their levels); answer their own self-assessment and quizzes (`POST /quiz-attempts`); write and read their own peer reviews (`/peer-reviews`, #178: the service also refuses teachers, who see only the summary); read the catalogue and the quizzes |
  | every role | `/api/auth/me`, `/api/auth/logout` |
- **Demo accounts** (V13, password `studymatch`): `admin@upt.pt`, `teacher1@upt.pt`, `teacher2@upt.pt` and one student account per student that exists at that migration, with the student's e-mail. They are for development and the demo only.

## Justification
- **Suitability:** revocable sign-out and a simple header work the same way for the browser, Postman, Newman and JMeter; no cookies, so no CSRF.
- **Maintainability:** one filter, one service and two tables, all in the `auth` package; the switch is one property, and the access rules of #173 plug into the same filter.
- **Testability:** the filter is tested without Spring (`MockHttpServletRequest`); the service with a fixed `Clock` for expiry and the lock; the full flow against MySQL with the switch on, as in the application; the other API integration tests sign in as the demo admin (`AdminSession`).
- **Integration and tooling:** BCrypt from `spring-security-crypto`, managed by the Spring Boot parent; no new infrastructure.

## Consequences
- **Positive:** v1.1 work can start on top of #172 without breaking anyone; passwords and tokens are never stored in plain text; sign-out really ends the session.
- **Negative:** every request with the switch on does one database lookup for the session (indexed, unique `token_hash`), measured in #186 (JMeter v1.0 vs v1.1). The browser keeps the token where JavaScript can read it (#180), so an XSS bug would expose it; the token expires after 8 h. The lock has two costs that we accept for the course and record in the security assessment (#185): anyone can block a known account for 5 minutes; and, because only accounts that exist can be locked, 5 wrong passwords that end in `429` instead of `401` **reveal that the e-mail has an account** (account enumeration). The same message for unknown e-mails and wrong passwords, and the constant-time check, only hide it until the lock.
- **Not in #172:** accounts are not kept in step with students yet. A student created after V13 (form or import) has no account, and changing a student's e-mail does not change the e-mail of their account, so they keep signing in with the old one. Creating accounts, keeping the e-mail in step and changing passwords belong to the admin area (#183) and the import (#179).
- **Revisit** if the API must be called by other services (JWT or OAuth2 would then fit better), or if the session lookup shows up in the JMeter results.
