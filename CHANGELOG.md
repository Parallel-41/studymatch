# Changelog

All notable changes to StudyMatch are listed here, newest first. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/). Each sprint is one release. Numbers refer to issues and pull requests of [Parallel-41/studymatch](https://github.com/Parallel-41/studymatch).

## [Unreleased]

### Added
- "Percurso" in the student area: the student's own trajectory per academic year and semester, with the status, the final grade and the attempts of each course unit, read only (#176, from #238).

### Fixed
- The domain no longer depends on the infrastructure: the grade converter applies to every `Grade` by itself, so `Attempt` does not name it, and ArchUnit rule 1 is no longer frozen (#212).
- No more package cycle between `academic` and `student`: an enrolment keeps the student's id instead of the student, and academic checks that a student exists through `StudentDirectory`, implemented by the student feature; ArchUnit rule 4 is no longer frozen (#213).

## [1.1.0] — 2026-12-12 · v1.1: accounts, roles and the new web client

Milestone v1.1: every request needs a session and each role sees only its part; a new web client with an admin, a teacher and a student area. What did not make the cutoff is listed under "Not in v1.1.0".

### Added
- **Accounts and sign-in** (ADR-0005, #172, PRs #197–#199):
  - accounts for admins, teachers and students, with BCrypt passwords and demo accounts for every role (V13);
  - `POST /api/auth/login`, `GET /api/auth/me` and `POST /api/auth/logout` with opaque session tokens of 8 h, of which the database keeps only the SHA-256;
  - after 5 wrong passwords in a row the account is locked for 5 minutes (`429`);
  - a sign-in filter that answers `401` without a valid token, behind the switch `studymatch.security.enabled`.
- **Access rules per role, with security on** (#173, PRs #228, #233, #236):
  - every `/api` request needs a token, except `GET /api/health` and `POST /api/auth/login`; a request that the role may not do answers `403`;
  - admins may do everything; teachers read the students and their profiles and work on grouping contexts; students read their own data and answer their own self-assessment; both read the catalogue, and any other request is refused;
  - the rules of the self-assessment quizzes are in place before the quizzes themselves (#177).
- **New web client base** (#180, PRs #200, #201, #229, #231):
  - design tokens with Tailwind, the Manrope font, Lucide icons and base components (button, card, badge, page header, form fields);
  - React Router and React Query, a sidebar with a menu for small screens, and a landing page;
  - every text of the interface in Portuguese (Portugal) in one file, `messages.ts`;
  - sign-in page, session from `/api/auth/me`, protected pages and a sidebar per role.
- **Programmes, course units, teachers and competency catalogue** (#175, PRs #203–#205):
  - teachers linked to the course units they teach (V14), with the demo teachers of the demo accounts; create and edit programmes and course units, and list the teachers;
  - read and replace the competency weights of a course unit; the profiles use the new weights on the next request;
  - rename the competency areas, and create, edit and delete competencies; one that a course unit still weighs cannot be deleted (`409`).
- **Trajectory with enrolments** (#176, PRs #224, #230):
  - the status of an enrolment follows its attempts, an improvement attempt needs a passed enrolment, and a withdrawn enrolment no longer counts for the profile (V15);
  - `GET /api/students/{id}/trajectory`, enrolments (`POST /api/students/{id}/enrolments`, `DELETE /api/enrolments/{id}`, `POST /api/enrolments/{id}/withdraw`) and their attempts (`POST`, `PUT` and `DELETE /api/enrolments/{id}/attempts[/{attemptId}]`); only the admin changes them, and a student only reads their own trajectory. `/history` keeps its answer.
- **Grouping contexts with an owner and a state** (#174, PR #222):
  - teachers list and change only their own contexts (`403` otherwise); admins see all of them (V16);
  - states `DRAFT`, `READY`, `PUBLISHED` and `CLOSED`: participants and constraints change only in `DRAFT`, and groups are generated only in `DRAFT` or `READY` (`409` otherwise);
  - a context can belong to a course unit, and `GET /api/grouping-contexts/{id}/eligible-students` lists the students enrolled in it (or every student, without a course unit).
- **Formations** (#192, PRs #240, #241):
  - a formation is an editable copy of a generation: the teacher moves students between groups, and the score and the explanations are recomputed (V20);
  - a move is refused (`422`) only if it leaves a group further outside the size range of the context than the worse of the two groups was before (with the default 4–5 range and 7 students, 4+3 → 3+4 is allowed), or if it breaks a teacher constraint;
  - accepting a formation publishes its context, and `GET /api/students/{id}/groups` then gives each student their group, its explanation and the names of the group mates.
- **Group sizes and score weights per context** (#189, PR #242): `GET` and `PUT /api/grouping-contexts/{id}/settings` (V21). Groups of 2 to 10 students, a coverage weight above 0 and up to 1, and a balance weight from 0 to 1; they change only in `DRAFT` or `READY` (`409` otherwise). The defaults keep the rules of v1.0: 4–5 students, weights 1 and 0.5. The form on the context page is not in yet.
- **Student import from CSV** (#179, PRs #253, #256, #257): on the page "Importar", an admin checks a file and sees every error by line and column before saving anything; then all the students are created or none. Up to 1 MB and 1000 students, in UTF-8, with `,` or `;`; cells that a spreadsheet would run as a formula are refused.
- **Student accounts** (#183, PR #239): creating a student, by hand or by import, also creates their account, with a random initial password of 16 characters that the admin sees once (in the answer, and on "Importar" with a button to copy them) and that is never logged or stored in plain text; changing a student's e-mail changes the account's.
- **Teacher area and formation board** (#181, PRs #220, #259):
  - the page of the contexts opens with how many there are in each state, the list, and the five latest generations of groups;
  - "Criar formação" on a generation opens the board of the new formation: the groups with their scores and explanations, moving a student to another group, and accepting the formation, with a button that marks the context as ready when it is not.
- **Student area** (#182, PRs #237, #252): dashboard, competency profile with a radar and the explanation of each competency, self-assessment, and "Os meus grupos", with the student's group in each published or closed context, why the group was formed, why the student is in it, and the group mates by name and number.
- **Peer review inside groups** (#178, PRs #254, #255, #258):
  - while a context is published, each student rates each mate of the accepted group once, from 1 to 5 with an optional comment, on "Os meus grupos" (V23); the competency profile does not change;
  - reviews are anonymous to the other students and to teachers, not to the admin: `GET /api/grouping-contexts/{id}/peer-reviews/summary` gives the teacher only the number of reviews of each student and, from two reviews on, their average. It has no page yet.
- **Self-assessment quizzes** (#177, PR #219): quizzes of at least 3 questions per area (V24), `GET /api/quizzes`, `POST /api/students/{id}/quiz-attempts` and `GET /api/students/{id}/quiz-scores`; the self-assessment of an area counts as `0.4 × self-assessment + 0.6 × best quiz result` (UC-11). Students answer them through the API; in the web client the quiz is only on the student page of the admin area.
- **Shared loading, empty and error states** (PR #193): the pages of the student area and of the grouping contexts show the same states, with the API's message and a button that repeats the failed request.

### Quality
- Mutation testing with PIT on the matching domain (#209, PR #215).
- Architecture rules with ArchUnit: layers and no cycles between features, with the two known violations frozen (#212, #213) (#208, PR #214).
- Coverage of new code (≥ 80 % of the lines and branches new since `v1.0.0`) as a required check of `main` (#207, PR #218).
- Parameterized tables for the group sizes (0–30 and 100 students) and for the sign-in lock, with their partitions and boundary values (#206, PRs #216, #223).
- Dependabot: weekly, grouped dependency updates; the two high-severity `npm audit` advisories of v1.0.0 are closed (#210, PR #217).
- Accessibility checks with axe (WCAG 2.1 A and AA) on the application shell and the base components; they found #225 (#211, PR #226).
- Security assessment with authentication on: OWASP ZAP baseline scan with no high or medium alerts, and tests of requests without a token, per role, with another student's id, with changed or signed-out tokens, of the sign-in lock, of the CSV import and of the initial passwords (#185, PRs #235, #256, #239).
- End-to-end tests with Playwright: a teacher creates a formation and opens its board, and an admin opens the student management; they run locally against a running backend, not in CI (#190, PR #221).
- JMeter with authentication, v1.0.0 against v1.1 with 25 users: average 2.17 → 3.77 ms, 305 → 301 requests per second, 0 % errors; signing in pays the BCrypt check once (153 ms) (#186, PR #260).
- The Postman collection, the JMeter plan and the API integration tests sign in first (#173, PR #233).

### Fixed
- The top bar on small screens is a landmark (banner), so screen readers can reach the product name (#225, found by the axe checks of #211).
- The API sends `X-Content-Type-Options: nosniff` and `Cache-Control: no-store` on every `/api` response, as `docs/quality/security.md` already said (#250, PR #262).
- The hash used to answer an unknown e-mail as slowly as a wrong password is generated when the backend starts, instead of a fixed BCrypt hash in the code: the final SonarQube analysis flagged the constant as a hard-coded credential (rule S6437, Blocker) (#187, PR #264).

### Not in v1.1.0
- The trajectory page of the student area (#176, PR #238); the API is in.
- The admin dashboard with counts (#183); the student pages, the import and the accounts are in.
- The form for the group sizes and weights of a context (#189); the API is in.
- A page for the teacher's summary of the peer reviews (#178), and a quiz page in the student area (#177); both APIs are in.
- Known limitation: the explanations of groups and profiles come from the backend in English, while the interface is in Portuguese.

### Documentation
- ADR-0005: authentication with opaque session tokens (#172) and the access rules per role (#173).

## [1.0.0] — 2026-12-06 · Sprint 3: automatic group formation

### Added
- **Grouping contexts:** create a context, choose its eligible students and see them on a dedicated page (#101, #102, #103).
- **Group sizes:** groups of 4–5 students; 6, 7 and 11 students get the closest split with a visible warning, and fewer than 4 are rejected with `422` (ADR-0004 D2, #106).
- **Matching algorithm (`GroupMatcher`):** complementarity of the six competency areas inside each group and balance between groups, with serpentine seeding and swap local search; the same students and seed always give the same groups (ADR-0004 D1, #107).
- **Explanations:** why each group was formed (areas covered, strongest and weakest area, balance against the other groups) and why each member is there (strongest areas, or cold start) (#108).
- **Group generations:** generate, save with a snapshot of levels and explanations, and consult the history (`POST/GET /api/grouping-contexts/{id}/generations`, `GET .../generations/{generationId}`) (#110).
- **Teacher constraints** (the team's own feature, ADR-0004 D3):
  - keep students together (up to 5) or apart, never broken by the matcher (#115);
  - saved per context with a REST API; rules that refer to removed participants are deleted (#114);
  - used when groups are generated, with `422` if a saved rule names a student who is no longer a participant (PR #165);
  - the explanation says which members were placed by a constraint (#115);
  - edited from the grouping context page (#116).
- **Groups page** with members, profile summary, explanation and generation history (#111).
- **Onboarding self-assessment form** for new students, closing the last Sprint 2 item (#54, PR #85).
- **Demo dataset** for group formation: 26 students with strong, balanced and cold-start profiles and a ready-made context (#112).

### Quality
- Postman collection with integration tests 1–5 of brief §7.1 (#118) and how to run it with Newman (#119); with the security tests: 28 requests, 64 assertions.
- JMeter baseline and load test plan (#121) and the analysis of its results (#122).
- SonarQube and JaCoCo setup for local metrics (#124).
- Improvement 1: `ConstraintSet.of` split with Extract Method (cyclomatic complexity 17 → 2) and the two `java:S2789` reliability issues fixed (#126).
- Improvement 2: unit tests for `AcademicHistoryApiService` (#127).
- Quality summary: SonarQube and JaCoCo baseline against the final analysis of `1aa5be5`, and the team-selected metric, % of reviewed pull requests, recalculated for the release with `scripts/pr-review-metric.py`: 76 of 76 merged PRs reviewed (#125).
- OWASP ZAP baseline scan with the analysis of its 3 alerts, and three manual security-oriented API tests in Postman: unknown identifier, malicious text, oversized input (#128, #129, PR #168).
- Every text file ends with a newline, checked in CI (#166).
- Improvements 1 and 2 documented as problem, evidence, modification and verification, with the values before and after (#126).

### Fixed
- Student and attempt forms aligned with the API (#136).

### Documentation
- ADR-0004: matching strategy, group sizes, constraints and API contract (#105).
- Use cases UC-12 to UC-15 aligned with ADR-0004 (#132).
- Domain model v3 and business rules R11–R14 (#131).
- Final demo script for Sprint 3, with a rehearsal log (#135).
- README steps and commands verified on a clean clone, with JMeter, SonarQube and ZAP sections and Windows troubleshooting (#133).
- README for Sprint 3: team roles, links to the sprint reviews and the quality reports, and `./mvnw clean verify` as the build command so the JaCoCo report is written (#134).

## [0.2.0] — 2026-10-20 · Sprint 2: student profile and cold start

Tag: [`sprint-2`](https://github.com/Parallel-41/studymatch/releases/tag/sprint-2).

### Added
- Competency catalogue with the six official areas and its endpoint (#46); LEI course units, competency weights and demo history (#47).
- Academic history with the best-grade rule (#41, #42) and its API, grouped by academic year and semester (#43).
- Student create and update API with DTOs (#37) and search by text and academic year (#38).
- Competency profile: profile calculator (#48), cold-start policy and math rules (#53), profile endpoint (#49) and per-competency explanation endpoint (#56).
- Self-assessment entity, API and tests (#52).
- Frontend: student form and search (#39), academic history page (#44), profile radar by area (#50), and history, profile and explanation connected to the real API (#95).
- Continuous integration with GitHub Actions and the JaCoCo coverage report (#59).

### Documentation
- Shared domain contracts and API examples, aligned with the competency catalogue (#48).
- ADR-0003: profile and cold start (#60); domain model v2 (#61); use cases for Sprint 2 (#62).
- README with build, test and run instructions (#63); Sprint 2 demo script (#64).

## [0.1.0] — 2026-10-14 · Sprint 1: foundations

### Added
- Spring Boot skeleton with a health endpoint (#14).
- MySQL persistence with Flyway migrations and sample students (#15).
- Frontend student list page (#16).

### Fixed
- Backend and frontend integration aligned (PR #66).

### Documentation
- Team workflow, reviewer rotation, coding conventions and Sprint 1 Definition of Done (#2, #3).
- Team members and Sprint 1 roles in the README (#4).
- ADR-0001: technology stack (#5).
- Use cases for identity, trajectory, profile, competencies and grouping contexts (#8–#11).
- Initial domain model (#12) and architecture diagram (#13).

[1.1.0]: https://github.com/Parallel-41/studymatch/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/Parallel-41/studymatch/compare/sprint-2...v1.0.0
[0.2.0]: https://github.com/Parallel-41/studymatch/releases/tag/sprint-2
