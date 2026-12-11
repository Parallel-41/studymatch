# Changelog

All notable changes to StudyMatch are listed here, newest first. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses [Semantic Versioning](https://semver.org/). Each sprint is one release. Numbers refer to issues and pull requests of [Parallel-41/studymatch](https://github.com/Parallel-41/studymatch).

## [Unreleased] · v1.1: accounts, roles and the new web client

Becomes **[1.1.0]** with the release (#188). Everything merged into `main` by Sat 12 Dec, 23:59 goes into v1.1.0; this section is completed as the pull requests of milestone v1.1 are merged.

### Added
- **Accounts and sign-in** (ADR-0005, #172, PRs #197–#199):
  - accounts for admins, teachers and students, with BCrypt passwords and demo accounts for every role (V13);
  - `POST /api/auth/login`, `GET /api/auth/me` and `POST /api/auth/logout` with opaque session tokens of 8 h, of which the database keeps only the SHA-256;
  - after 5 wrong passwords in a row the account is locked for 5 minutes (`429`);
  - a sign-in filter that answers `401` without a valid token, behind the switch `studymatch.security.enabled` (off until the access rules per role, #173).
- **New web client base** (#180, PRs #200, #201, #229):
  - design tokens with Tailwind, the Manrope font, Lucide icons and base components (button, card, badge, page header, form fields);
  - React Router and React Query, a sidebar with a menu for small screens, and a landing page;
  - every text of the interface in Portuguese (Portugal) in one file, `messages.ts`;
  - sign-in page, session from `/api/auth/me`, protected pages and a sidebar per role.
- **Programmes, course units and teachers** (#175, PR #203): teachers linked to the course units they teach (V14), with the demo teachers of the demo accounts; create and edit programmes and course units, and list the teachers.

### Quality
- Mutation testing with PIT on the matching domain (#209, PR #215).
- Architecture rules with ArchUnit: layers and no cycles between features, with the two known violations frozen (#212, #213) (#208, PR #214).
- Coverage of new code (≥ 80 % of the lines and branches new since `v1.0.0`) as a required check of `main` (#207, PR #218).

### Fixed
- The top bar on small screens is a landmark (banner), so screen readers can reach the product name (#225, found by the axe checks of #211).

### Documentation
- ADR-0005: authentication with opaque session tokens (#172).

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

[1.0.0]: https://github.com/Parallel-41/studymatch/compare/sprint-2...v1.0.0
[0.2.0]: https://github.com/Parallel-41/studymatch/releases/tag/sprint-2
