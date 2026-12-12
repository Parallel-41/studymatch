# Postman integration tests

The five minimum tests of brief §7.1, the manual security tests of brief §12.2 and the sign-in checks and access per role of v1.1, against the running backend. The API needs a token since #173: the first request signs the demo admin in, and every other request sends that token (collection authorization, `adminToken`).

| Folder | What it checks |
|---|---|
| Sign-in and access per role (v1.1, #173) | demo admin signs in → `adminToken` for the rest of the run; no token → 401 with `WWW-Authenticate: Bearer`; a demo student reads their own profile (200) but not the student list (403) |
| Test 1 — successful operation | `GET /api/health` is `UP`; `GET /api/students` returns students with the contract fields |
| Test 2 — invalid operation | missing field, malformed JSON, grade 25 → 400; unknown student and unknown context → 404; every error follows `ApiError` |
| Test 3 — persistence | create a student → read it back → same data; same number again → 409 |
| Test 4 — complete workflow | student → grade → history → profile → context → participants → generation → read groups |
| Test 5 — group generation | 10 students → 2 groups of 5, every student once, read later unchanged, in the history, same seed → same groups, 3 students → 422 |
| Security — manual API tests (brief §12.2) | unknown student → 404 without stack trace; SQLi/XSS string stored literally → 201; oversized context name (> 120 chars) → 400 |
| Quizzes — self-assessment (v1.1, #177) | the seeded quizzes with their questions and options; read one quiz; the student answers it (201, with a valid score); the latest attempt is in the quiz scores, with the quiz and the area |
| Academic structure (v1.1, #175) | demo teachers listed; create a programme (201), same code again (409); create a course unit with a teacher (201), edit it (200), semester 3 (400), unknown unit (404). Codes are new on every run |
| Accounts — sign-in and sessions (v1.1, #172) | demo teacher signs in → token; `me` returns the teacher; unknown e-mail → 401 with the same message as a wrong password; sign-out → 204; the old token → 401 |
| Grouping Lifecycle & Eligible Students (#174) | eligible students of the context; mark it READY (200); change the participants while READY → 409; reopen to DRAFT (200); close a DRAFT context → 409, in the `ApiError` format |
| Group formations, student groups and settings (v1.1, #192, #189) | back to 10 participants; settings start at 4–5 / 1.0 / 0.5, change to 3–6 (200), max below min (400); generate → formation (201); move to group 99 (422), move a student of the largest group to the smallest (200, kept on read); READY → accept; the student's groups show that group with the mates by name only; settings after publishing (409); unknown student (404) |
| Peer review inside groups (v1.1, #178) | the student moved in the previous folder signs in; reviews a group mate (201), the same mate again (409), score 6 (422), oneself (422); lists their review; the summary shows the mate with one review and no average (it needs two), without reviewer or comment |
| CSV import (v1.1, #179) | preview a good file (200, nothing saved) and one with errors (200, with line, field and code); import the good file → 201, two students; with a student's token → 403; empty file → 400. The files are inside the requests, with new numbers on every run |
| Trajectory and enrolments (v1.1, #176) | as admin: enrol the new student in DB1 (201), an attempt in the normal season (201), the same season again (409), the resit with 14 (201); the trajectory shows DB1 passed with 14 and two attempts; an attempt that is not in the enrolment (404); as the demo student: their own trajectory (200), enrolling or adding an attempt (403); remove the enrolment (204) |

Requests share data through collection variables, so run the folders **in order**. Each run creates its own student and context, so it can be repeated on the same database.

## Run

Start the database and the backend first (see the main README):

```bash
docker compose up -d
cd backend && ./mvnw spring-boot:run      # Windows: .\mvnw.cmd spring-boot:run
curl http://localhost:8080/api/health     # must answer {"status":"UP",...}
```

### Command line (Newman)

From the repository root, with Node.js 20+ (no install needed, `npx` downloads Newman 6 the first time):

```bash
npx newman@6 run postman/StudyMatch.postman_collection.json -e postman/StudyMatch.local.postman_environment.json
```

Expected end of the output (timings vary):

```
┌─────────────────────────┬───────────────────┬──────────────────┐
│                         │          executed │           failed │
├─────────────────────────┼───────────────────┼──────────────────┤
│              iterations │                 1 │                0 │
│                requests │               100 │                0 │
│            test-scripts │               196 │                0 │
│      prerequest-scripts │                 7 │                0 │
│              assertions │               220 │                0 │
└─────────────────────────┴───────────────────┴──────────────────┘
```

Every request is listed with a `√` per assertion; a failed one shows `1.`, `2.`… and the details at the end. The command exits with code `0` when everything passes and `1` otherwise, so it can be used in a script.

To keep a report (for example as evidence for the quality report), add a JUnit export:

```bash
npx newman@6 run postman/StudyMatch.postman_collection.json -e postman/StudyMatch.local.postman_environment.json --reporters cli,junit --reporter-junit-export postman/results/newman-junit.xml
```

Another backend address: add `--env-var baseUrl=http://host:port`.

### Postman app

**Import** `StudyMatch.postman_collection.json` and `StudyMatch.local.postman_environment.json`, pick the *StudyMatch local* environment and run the collection with the **Runner**.

### Troubleshooting

| Problem | Fix |
|---|---|
| `connect ECONNREFUSED 127.0.0.1:8080` | The backend is not running, or runs on another port |
| `Test 1 … backend and database are up` fails | The backend runs but cannot reach MySQL: `docker compose up -d` |
| Many failures in Test 4/5 after a migration change | Reset the local database: `docker compose down -v && docker compose up -d` |

Newman in CI is not set up yet: it needs the backend and MySQL running inside the workflow.
