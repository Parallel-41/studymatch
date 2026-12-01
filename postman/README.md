# Postman integration tests

The five minimum tests of brief §7.1, against the running backend.

| Folder | What it checks |
|---|---|
| Test 1 — successful operation | `GET /api/health` is `UP`; `GET /api/students` returns students with the contract fields |
| Test 2 — invalid operation | missing field, malformed JSON, grade 25 → 400; unknown student and unknown context → 404; every error follows `ApiError` |
| Test 3 — persistence | create a student → read it back → same data; same number again → 409 |
| Test 4 — complete workflow | student → grade → history → profile → context → participants → generation → read groups |
| Test 5 — group generation | 10 students → 2 groups of 5, every student once, read later unchanged, in the history, same seed → same groups, 3 students → 422 |

Requests share data through collection variables, so run the folders **in order**. Each run creates its own student and context, so it can be repeated on the same database.

## Run
1. Start the database and the backend (see the main README): `docker compose up -d`, then `cd backend && ./mvnw spring-boot:run`.
2. In Postman: **Import** `StudyMatch.postman_collection.json` and `StudyMatch.local.postman_environment.json`, pick the *StudyMatch local* environment and run the collection with the **Runner**.

Newman (command line) is covered in #119.
