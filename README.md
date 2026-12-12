# StudyMatch

> Adaptive student group formation — Software Quality project (Universidade Portucalense, 2026/27)
> Team **Parallel 41**

## Product context

University students work in groups throughout their degree, but groups are usually formed randomly, by friendship or by availability. **StudyMatch** is a full-stack application that builds a meaningful representation of each student — academic trajectory, competencies and other evidence — and uses it to support automatic group formation in different academic contexts.

Two design problems are intentionally open and will be addressed by the team:

- **Cold start** — how to represent a student with little or no academic history.
- **Matching** — how to use history, competencies and other evidence to form groups as students progress.

The product evolves sprint by sprint; requirements are released incrementally.

## Team

| Member | GitHub | Sprint 3 role |
|---|---|---|
| Daniel | [@DanielRodrigues871](https://github.com/DanielRodrigues871) | Coordination, matching strategy and algorithm (ADR-0004), quality metrics, release |
| Guilherme | [@GuilhermeAla123321](https://github.com/GuilhermeAla123321) | Backend: grouping contexts and generations; Postman and Newman |
| Erzhan | [@eerrzhan](https://github.com/eerrzhan) | Frontend: contexts, groups and constraints pages |
| Hugo | [@HugoGonzalez1](https://github.com/HugoGonzalez1) | Demo dataset, JMeter, test coverage improvement, use cases |
| Diego | [@MrNerga](https://github.com/MrNerga) | Teacher constraints, domain model v3, security tests |

## Tech stack

React 19 + Vite + TypeScript (frontend) · Java 21 + Spring Boot 3.5 (backend) · MySQL 8.4 + Flyway · JUnit 5, Mockito, Testcontainers, Vitest. Rationale in [ADR-0001](docs/decisions/ADR-0001-technology-stack.md).

## Repository structure

```
StudyMatch/
├── frontend/                  # React + Vite + TypeScript client
│   └── src/api/examples/      # Shared JSON contracts (mocks for the frontend, structure checks for the backend)
├── backend/                   # Spring Boot API (package-by-feature: student, academic, competency, profile, common)
│   └── src/main/resources/db/migration/   # Flyway migrations (V1, V2, ...)
├── docs/
│   ├── decisions/             # Architecture Decision Records (ADRs)
│   ├── use-cases/             # Use-case model
│   ├── domain/                # Domain model (UML) and business rules
│   ├── architecture/          # Architecture diagram + explanation
│   ├── CODING_CONVENTIONS.md
│   └── DEFINITION_OF_DONE.md
├── docker-compose.yml         # Local MySQL 8.4
├── .env.example               # Database settings used by docker compose
├── scripts/                   # Repo automation (labels, milestones, issues)
├── .github/                   # CI workflow, issue and PR templates
└── CONTRIBUTING.md            # Team workflow (branches, PRs, reviews)
```

## Getting started

These steps were checked on a clean clone. Commands are run from the repository root unless stated otherwise.

### Prerequisites

| Tool | Version | Check |
|---|---|---|
| Git | any recent | `git --version` |
| JDK | **21** (`JAVA_HOME` must point to it) | `java -version` |
| Node.js | **20 or later** (CI uses 22) | `node -v` |
| Docker | Docker Desktop or OrbStack, **running** | `docker version` |

Maven is **not** needed: the backend uses the Maven Wrapper (`./mvnw` on macOS/Linux, `.\mvnw.cmd` on Windows).

### 1. Clone

```bash
git clone https://github.com/Parallel-41/studymatch.git
cd studymatch
```

### 2. Start the database

```bash
cp .env.example .env          # optional: change the passwords (PowerShell: Copy-Item .env.example .env)
docker compose up -d
docker compose ps             # mysql must be "healthy"
```

MySQL listens on `localhost:3306`, database `studymatch`, user `studymatch`. The backend reads `DB_NAME`, `DB_USER` and `DB_PASSWORD` and uses the same defaults as `.env.example`, so no extra configuration is needed. If you change the password in `.env`, export the same `DB_PASSWORD` before starting the backend.

### 3. Run the backend

```bash
cd backend
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

To build and test without running it (same as on a clean clone): `./mvnw clean verify` (Windows: `.\mvnw.cmd clean verify`), which writes `backend/target/studymatch-1.1.0.jar` and the JaCoCo coverage report in `backend/target/site/jacoco/` (open `index.html`).

On start-up Flyway creates the schema and the demo data. The API runs on **http://localhost:8080**. Check it with:

```bash
curl http://localhost:8080/api/health
```

### 4. Run the frontend

In a second terminal:

```bash
cd frontend
npm ci
npm run dev
```

Open **http://localhost:5173**. Vite forwards every `/api` request to the backend on port 8080, so there is no CORS setup. If the backend is not running, the pages fall back to the mock data in `src/api/examples/`.

### 5. Demo accounts

Every demo account uses the password **`studymatch`** (development and demo only, created by migration V13):

| Role | E-mail |
|---|---|
| Admin | `admin@upt.pt` |
| Teacher | `teacher1@upt.pt`, `teacher2@upt.pt` |
| Student | the student's own e-mail, e.g. `v10.s01@upt.pt` (Beatriz Almeida) — one account per demo student |

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email": "teacher1@upt.pt", "password": "studymatch"}'
# then send the token: -H "Authorization: Bearer <token>"
```

Sign-in is **required**: every `/api` request except `GET /api/health` and `POST /api/auth/login` needs the token, and each role may do only what [ADR-0005](docs/decisions/ADR-0005-authentication.md) allows (`403` otherwise). Demo accounts (password `studymatch`): `admin@upt.pt`, `teacher1@upt.pt`, `teacher2@upt.pt`, and every V10 student by e-mail (e.g. `v10.s01@upt.pt`). Set `studymatch.security.enabled` to `false` in `application.yml` only to try the API without signing in.

## Testing

### Backend

```bash
cd backend
./mvnw clean verify           # Windows: .\mvnw.cmd clean verify
```

- Runs the unit tests (JUnit 5, Mockito), the controller tests (`@WebMvcTest`) and the integration tests (Testcontainers + MySQL 8.4 with the real Flyway migrations).
- **Docker must be running** for the integration tests. Without Docker they are skipped, not failed.
- The coverage report is written to `backend/target/site/jacoco/index.html`.

### Frontend

```bash
cd frontend
npm test                      # Vitest
npm run lint                  # oxlint
npm run build                 # type check + production build
```

### Integration tests (Postman / Newman)

With the database and the backend running:

```bash
npx newman@6 run postman/StudyMatch.postman_collection.json -e postman/StudyMatch.local.postman_environment.json
```

Runs the five tests of brief §7.1, the manual security tests of brief §12.2 and the v1.1 folders (100 requests, 220 assertions). Details, expected output and the Postman app steps: [`postman/README.md`](postman/README.md).

### Performance (JMeter)

Needs [Apache JMeter 5.6+](https://jmeter.apache.org/download_jmeter.cgi) (macOS: `brew install jmeter`; Windows: extract the binary zip and use `bin\jmeter.bat`, or add `bin` to `PATH`). With the database and the backend running:

```bash
jmeter -n -t performance/studymatch-load-plan.jmx -l performance/results.jtl -e -o performance/report
```

Open `performance/report/index.html`. Scenarios and the baseline vs load results: [`performance/README.md`](performance/README.md).

### Code quality (SonarQube + JaCoCo)

Coverage, complexity, duplication and maintainability issues. Setup, token and scanner command: [`docs/quality/sonarqube.md`](docs/quality/sonarqube.md).

### Security (OWASP ZAP)

Baseline passive scan of the running API with the official ZAP Docker image. Command, report and findings: [`docs/quality/security.md`](docs/quality/security.md) (#128).

### End-to-end and mutation tests

```bash
cd e2e && ./reset-db.sh
cd ../frontend && npx playwright install chromium
cd ../e2e && npx playwright test

cd ../backend
./mvnw -q org.pitest:pitest-maven:mutationCoverage
```

Full instructions and report locations are in [`docs/quality/mutation-and-e2e.md`](docs/quality/mutation-and-e2e.md).

### Continuous integration

Every pull request runs `.github/workflows/ci.yml`: the **backend** job (`./mvnw -B clean verify`, JaCoCo report as an artifact) and the **frontend** job (`npm ci`, lint, test, build). Both checks must be green before a PR can be merged into `main`.

## API

| Method | Path | Description |
|---|---|---|
| GET | `/api/health` | Service status |
| POST | `/api/auth/login` | Sign in with `{ "email", "password" }`; returns a session token ([ADR-0005](docs/decisions/ADR-0005-authentication.md)) |
| GET | `/api/auth/me` | The signed-in user (`Authorization: Bearer <token>`) |
| POST | `/api/auth/logout` | End the session (204) |
| GET | `/api/students` | List students |
| GET | `/api/students/{id}` | One student |
| POST | `/api/students` | Create a student (body: `frontend/src/api/examples/student-request.json`) |
| PUT | `/api/students/{id}` | Update a student |
| GET | `/api/students/{id}/history` | Academic history grouped by academic year and semester |
| POST | `/api/students/{id}/attempts` | Register an assessment attempt |
| POST | `/api/imports/students/preview` · `/api/imports/students` | Check / import students from a CSV file (form field `file`, columns `number,name,email,registrationYear,degreeProgramCode`, up to 1 MB and 1000 students); admin only; all or none (#179) |
| GET | `/api/course-units` | Course units, with their programme and teachers |
| POST / PUT | `/api/course-units` · `/api/course-units/{id}` | Create / edit a course unit (code, year, semester, ECTS, `programmeId`, `teacherIds`) |
| GET / PUT | `/api/course-units/{id}/competencies` | Competency weights of a course unit; PUT replaces them all (each weight in ]0, 1], each competency once) |
| GET / POST | `/api/programmes` | List / create degree programmes |
| PUT | `/api/programmes/{id}` | Edit a programme |
| GET | `/api/teachers` | Teachers |
| GET | `/api/competencies` | Competency catalogue grouped by area, with ids |
| PUT | `/api/competency-areas/{id}` | Rename an area (the code is fixed) |
| POST / PUT / DELETE | `/api/competencies` · `/api/competencies/{id}` | Create / edit / delete a competency (`code`, `name`, `areaCode`); 409 while course units weigh it |
| GET | `/api/students/{id}/profile` | Competency profile, computed on every request ([ADR-0003](docs/decisions/ADR-0003-profile-and-cold-start.md)) |
| GET | `/api/students/{id}/profile/competencies/{code}/explanation` | How one competency level was computed |
| GET / PUT | `/api/students/{id}/self-assessment` | Self-assessment used for the cold start |
| GET / POST | `/api/grouping-contexts` | List / create grouping contexts |
| GET | `/api/grouping-contexts/{id}` | One context with its participants |
| PUT | `/api/grouping-contexts/{id}/participants` | Replace the participants |
| GET / POST | `/api/grouping-contexts/{id}/constraints` | Teacher constraints (`TOGETHER` / `APART`) |
| DELETE | `/api/grouping-contexts/{id}/constraints/{constraintId}` | Remove a constraint (204) |
| POST | `/api/grouping-contexts/{id}/generations` | Generate groups, optional `{ "seed": n }` ([ADR-0004](docs/decisions/ADR-0004-matching-strategy.md)) |
| GET | `/api/grouping-contexts/{id}/generations` | Generation history, newest first |
| GET | `/api/grouping-contexts/{id}/generations/{generationId}` | One stored generation with groups and explanations |
| GET / PUT | `/api/grouping-contexts/{id}/settings` | Group sizes and score weights of the context (`minGroupSize`, `maxGroupSize`, `coverageWeight`, `balanceWeight`; defaults 4, 5, 1, 0.5); PUT only while `DRAFT`/`READY` (#189) |
| POST / GET | `/api/grouping-contexts/{id}/formations` · `.../formations/{formationId}` | Copy a generation into an editable formation `{ "generationId": n }` / read it, with scores and explanations recomputed (#192) |
| POST | `/api/grouping-contexts/{id}/formations/{formationId}/moves` | Move a student `{ "studentId": n, "toGroup": g }`; 422 when a group would leave 4–5 students or a constraint would break |
| POST | `/api/grouping-contexts/{id}/formations/{formationId}/accept` | Accept the formation and publish the context (`READY` → `PUBLISHED`) |
| GET | `/api/students/{id}/groups` | The student's groups: per published or closed context, their group in the latest accepted formation: the group and own explanation, and the group mates by name only (no levels) |
| GET | `/api/students/{id}/trajectory` | The student's trajectory by academic year and semester: each enrolment with status, final grade and attempts, and a summary (ECTS completed, weighted average, units passed and in progress). The student reads only their own; teachers and admins read any (#176) |
| POST / DELETE | `/api/students/{id}/enrolments` · `/api/enrolments/{id}` · `.../withdraw` | Enrol a student in a course unit `{ "courseUnitCode": "DB1", "academicYear": "2025/26" }` (`201`, or `200` if the enrolment exists), remove it or withdraw it. Admin only (UC-04, #176) |
| POST / PUT / DELETE | `/api/enrolments/{id}/attempts` · `.../attempts/{attemptId}` | Record, correct or remove an attempt `{ "season": "NORMAL", "grade": 0-20, "date": "2025-07-10" }`; another attempt in the same season is `409`, an attempt not in the enrolment `404`. Admin only (#176) |
| POST / GET | `/api/students/{id}/peer-reviews` | Review a group mate of the accepted formation of a published context `{ "formationId": f, "revieweeId": s, "score": 1-5, "comment": "..." }` (`201`; `409` repeated or context not published, `422` not a group mate, oneself or score outside 1–5), and list the reviews the student made. Only the student themselves (#178) |
| GET | `/api/grouping-contexts/{id}/peer-reviews/summary` | Average score and number of reviews per reviewed student, without who reviewed or the comments; the average is `null` below two reviews (owner or admin, #178) |

Errors use one format (`ApiError`): `400` invalid data, `401` not signed in or wrong e-mail/password, `404` not found, `409` conflict, `422` groups cannot be formed (fewer than 4 students or impossible constraints), `429` account locked for 5 minutes after 5 wrong passwords in a row. Example responses for every endpoint live in [`frontend/src/api/examples/`](frontend/src/api/examples/).

## Troubleshooting

| Problem | Fix |
|---|---|
| `permission denied: ./mvnw` | `chmod +x backend/mvnw`, or run `sh mvnw ...` |
| `Validate failed: Migrations have failed validation` / checksum mismatch | The local database was created with older migrations. Reset it: `docker compose down -v && docker compose up -d` |
| Port `3306` already in use | Stop the local MySQL service, or change the host port in `docker-compose.yml` and in `spring.datasource.url` (`backend/src/main/resources/application.yml`) |
| Testcontainers: `Could not find a valid Docker environment` | Start Docker Desktop / OrbStack and run the tests again |
| Newman: `connect ECONNREFUSED 127.0.0.1:8080` | Start the backend first (`./mvnw spring-boot:run`) |
| `Port 8080 was already in use` | Another backend is still running: stop it (Windows: `Get-NetTCPConnection -LocalPort 8080` shows the process id) |
| `cp` is not recognised (Windows PowerShell) | `Copy-Item .env.example .env` |
| `jmeter` is not recognised | Use the full path to `bin\jmeter.bat` (Windows) or add JMeter's `bin` folder to `PATH` |
| JMeter: `Cannot write to '…performance/report' as folder is not empty` | Delete `performance/report` first, or add `-f` to the command to overwrite the previous results |
| Backend starts but the frontend shows mock data | Check that the backend is on port 8080 and `curl http://localhost:8080/api/health` answers |

## How we work

Every change follows **Issue → Branch → Implementation → Pull Request → Review → Merge**.
Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening your first branch.

## Documentation

- [Contributing / workflow](CONTRIBUTING.md)
- [Definition of Done](docs/DEFINITION_OF_DONE.md)
- [Coding conventions](docs/CODING_CONVENTIONS.md)
- [Architecture decisions](docs/decisions/) — ADR-0001 stack, ADR-0003 profile and cold start, ADR-0004 matching strategy, ADR-0005 authentication
- [Integration tests (Postman / Newman)](postman/README.md)
- [Performance tests (JMeter)](performance/README.md)
- [Code quality (SonarQube)](docs/quality/sonarqube.md)
- [Quality reports](docs/quality/): quality summary, improvements before and after, security
- [Use-case model](docs/use-cases/)
- [Domain model](docs/domain/)
- [Architecture](docs/architecture/)
- [Sprint reviews and demo scripts](docs/sprint-reviews/)

## Sprint status

| Sprint | Focus | Milestone |
|---|---|---|
| 1 | Project foundation — workflow, use cases, domain, architecture, full-stack skeleton | `Sprint 1` |
| 2 | Academic history, competency profile, cold start, profile explanation, CI | `Sprint 2` |
| 3 | Grouping contexts, group matching with constraints and explanations, Postman, JMeter, SonarQube, ZAP | `Sprint 3` |
