# SonarQube and JaCoCo (#124)

How to collect the quality metrics required by brief §9 on your own machine. SonarQube runs locally only (it is not part of CI); CI keeps uploading the JaCoCo HTML report as the `jacoco-report` artifact.

| Metric (brief §9) | Where it comes from |
|---|---|
| Line and branch coverage (%) | JaCoCo XML (`backend/target/site/jacoco/jacoco.xml`), imported by SonarQube |
| Cyclomatic and cognitive complexity | SonarQube, per file and method |
| Duplicated lines (%) and duplicated blocks | SonarQube |
| Maintainability issues | SonarQube, *Issues* tab |

## 1. Start SonarQube

```bash
docker compose --profile quality up -d sonarqube
curl -s http://localhost:9000/api/system/status   # wait for "status":"UP" (1–2 min the first time)
```

The `quality` profile keeps SonarQube out of the normal `docker compose up -d`, so MySQL starts alone as before. Data is kept in the `sonarqube_*` volumes.

If you already started a standalone container called `sonarqube` on port 9000, stop it first (`docker stop sonarqube`) or keep using it: the steps below are the same.

## 2. First login and token

1. Open <http://localhost:9000> and log in with `admin` / `admin`. SonarQube asks for a new password; choose your own.
2. *My Account → Security → Generate token* (type *Global analysis token*).
3. Keep the token in your shell only, never in a file of the repository:

```bash
export SONAR_TOKEN=<your token>
```

## 3. Analyse the backend

```bash
cd backend
./mvnw clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.token=$SONAR_TOKEN
```

- `verify` runs every test (Docker must be running for the Testcontainers tests) and writes the JaCoCo XML report that SonarQube imports.
- The project key, server URL and report path are already set in `backend/pom.xml`.
- Result: <http://localhost:9000/dashboard?id=studymatch>

## 4. Analyse the frontend (optional)

```bash
docker run --rm \
  -e SONAR_HOST_URL=http://host.docker.internal:9000 \
  -e SONAR_TOKEN=$SONAR_TOKEN \
  -v "$(pwd)/frontend:/usr/src" \
  sonarsource/sonar-scanner-cli \
  -Dsonar.projectKey=studymatch-frontend \
  -Dsonar.sources=src -Dsonar.tests=src \
  -Dsonar.exclusions='**/*.test.ts,**/*.test.tsx' \
  -Dsonar.test.inclusions='**/*.test.ts,**/*.test.tsx'
```

This gives complexity, duplications and issues for the frontend. It has no coverage yet, because Vitest coverage is not configured.

## 5. Where to read each metric

| Metric | In SonarQube | What to check for StudyMatch |
|---|---|---|
| Coverage | *Measures → Coverage* (Coverage, Line coverage, Condition coverage) | The business logic: `profile.domain` (profile and cold start, R9) and `grouping.domain` (sizes, matcher, constraints, explanation) |
| Complexity | *Measures → Complexity* (Cyclomatic, Cognitive), sort by value | Pick one of the most complex classes or methods (likely candidates: `GroupMatcher`, `ConstraintSet`, `ProfileCalculator`) and discuss why it is complex and whether to keep it |
| Duplications | *Measures → Duplications* (Duplicated lines %, Duplicated blocks) | Open each relevant block and decide whether it is worth removing |
| Maintainability | *Issues*, filter *Software quality: Maintainability*, sort by severity | Analyse the most relevant ones |

## 6. Recording the results

Write the numbers and the analysis in `docs/quality/quality-report.md` (#125) after the code freeze, with the date and commit of the analysis:

| Metric | Value | Date / commit | Comment |
|---|---|---|---|
| Line coverage | | | |
| Branch coverage | | | |
| Most complex method | | | |
| Duplicated lines | | | |

For each relevant issue:

| Finding | Why it matters | Decision | Action |
|---|---|---|---|
| | | | |
