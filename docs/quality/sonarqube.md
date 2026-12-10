# SonarQube and JaCoCo (#124)

How to collect the quality metrics required by brief §9 on your own machine. SonarQube runs locally only (it is not part of CI); CI keeps uploading the JaCoCo HTML report as the `jacoco-report` artifact and applies the coverage condition of the quality gate to new code (section 7).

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

## 7. Quality gate on new code in CI (#207)

A pull request fails when the backend code it adds or changes is not tested enough.

**Why JaCoCo and not SonarQube in CI.** Our SonarQube server runs on our own machines (sections 1–3), so GitHub Actions cannot reach it. An empty SonarQube started inside the CI job would not know the `v1.0.0` analysis, so it could not tell which code is new. The rule therefore uses the JaCoCo report that `./mvnw verify` already writes. It is the fallback that #207 allows.

**Rule (step "Quality gate on new code" of the `backend` job, `scripts/new-code-gate.py`):**

| | |
|---|---|
| New code | Lines added or changed in `backend/src/main/java` since the `v1.0.0` tag (`git diff v1.0.0...HEAD`), the same "new code" period as Sonar way |
| Value | Coverage on new code = (covered lines + covered branches) / (lines to cover + branches), counted on those lines only. This is the formula SonarQube uses for "Coverage on New Code". |
| Condition | **≥ 80 %**, as in Sonar way. Below that the step fails, with one `::error` and a table per file in the job summary that lists the lines not or only partly covered |
| No backend code changed | The step passes (docs, tests or frontend only) |

Run it locally after `./mvnw verify`, from the repository root: `python3 scripts/new-code-gate.py` (`--base` and `--minimum` change the reference and the limit).

**What CI does not check.** The other two conditions, **0 new bugs and 0 new vulnerabilities**, need SonarQube's rules. They stay in the local analysis of sections 3 and 5. Before a release, the person who prepares it runs that analysis on the release commit and checks that the Sonar way quality gate passed on new code (#187 for v1.1). A step in CI would need a SonarQube server reachable from GitHub (for example SonarQube Cloud, which is free for a public repository and needs an organisation admin to connect it and store a token as a secret). We leave that for after v1.1.

**Open pull requests.** The step is part of the `backend` job. The protection of `main` requires a branch to be up to date before it is merged, so a v1.1 PR opened before this rule must be rebased on `main` (or have `main` merged in), and CI runs the gate again. The PR must pass it before it is merged: its earlier green run does not count.

For a red gate to *block* the merge button, `backend` (and `frontend`) must also be marked as required status checks in *Settings → Branches → main*. On 9 Dec the protection required an up-to-date branch and 1 approval, but no status check. Until an admin adds them, the reviewer checks that the job is green.

Results on the open v1.1 branches when the rule was added:

| Branch (top of the stack) | Commit | Coverage on new code | Gate |
|---|---|---|---|
| `feat/172-auth-filter` (#197–#199, auth) | `b209913` | **94.1 %** (241 of 256 lines and branches) | passes |
| `feat/175-catalogue-admin` (#203–#205, academic and competency) | `b3082d9` | **98.4 %** (181 of 184) | passes |
| PRs without backend code (#193, #200, #201, #214–#217) | | no new backend line | passes |
