# Mutation and end-to-end testing

## End-to-end tests

The Playwright suite is under `e2e/tests`. It exercises the application as a user:

- teacher access to grouping contexts and dashboard;
- student access to the profile and self-assessment area.

Reset the local database before a run:

```bash
cd e2e && ./reset-db.sh
```

> **Warning:** `reset-db.sh` runs `docker compose down -v`. This deletes the
> Docker volume used by the repository's local MySQL database, including any
> data stored in it. Run it only when the database can be recreated/reset
> from the migrations and seed data.

Run the browser suite:

```bash
cd frontend && npx playwright install chromium
cd ../e2e && npx playwright test
```

The database reset script recreates MySQL with Docker Compose. These tests are optional in CI and do not block merges.

## Mutation testing

PIT targets backend domain packages:

```bash
cd backend
./mvnw -q org.pitest:pitest-maven:mutationCoverage
```

The HTML report is written to `backend/target/pit-reports`. Mutation score is recorded after a full run on the final test baseline. Stryker remains optional for the frontend while time allows.
