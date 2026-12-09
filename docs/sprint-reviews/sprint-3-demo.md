# Sprint 3 final demo — script

Part of #135 · Sprint 3 · Team Parallel 41

The final demo follows the 11 points of brief §17, in about 25 minutes. Each point has a presenter, the data it uses, the exact steps and the expected result, so anyone can repeat it on a clean clone. Every member presents what they built (brief §13).

> **Final.** `main` after the code freeze of 1 Dec, including #165 (constraints wired into generation, agreed exception to the freeze) and the documentation and security PRs merged until 5 Dec. Rehearsed on a clean clone of `main` at `7738a05` on 5 Dec: points 1–10 as written (see the [rehearsal log](#rehearsal-log)).

## What is in `main` (state on 2026-12-05)

| Feature | Issue / PR | In `main`? | Used in |
|---|---|---|---|
| Profile calculator, cold-start policy, profile and explanation API (Sprint 2) | #48, #53, #49, #56 | yes | 1, 2 |
| Self-assessment onboarding form | #54 / #85 | yes | 2 |
| Demo dataset V10 (26 students, 23-student context) | #112 / #152 | yes | 1, 2, 3, 4 |
| Grouping contexts API and participants | #101 / #144, #102 / #148 | yes | 3 |
| Grouping contexts page with participant picker | #103 / #140 | yes | 3 |
| Group sizes 4–5 (`GroupSizePlanner`) | #106 / #143 | yes | 3, 5 |
| `GroupMatcher` (serpentine seeding + swap local search) | #107 / #145, #146, #147 | yes | 3, 5 |
| Group explanation (`GroupExplainer`) | #108 / #149 | yes | 3 |
| Generations: generate, persist, consult | #110 / #157, #159, #160 | yes | 3, 6 |
| Groups page with generation history | #111 / #139 | yes | 3 |
| Domain model v3 and rules R11–R14 | #131 / #142 | yes | 3, 4 |
| Constraint model and matcher with together/apart rules | #115 / #150, #151 | yes | 4, 5 |
| Constraints persistence and API | #114 / #154 | yes | 4 |
| Constraints wired into generation | #115 / #165 (freeze exception) | yes | 4 |
| Explanation notes members placed by a constraint | #115 / #156 | yes | 4 |
| Constraints editor (UI) | #116 / #139 (#138 closed, its content moved to #139) | yes | 4 |
| Postman collection (tests 1–5 of §7.1) | #118 / #162 | yes | 6 |
| Newman run | #119 / #167 | yes | 6 |
| JMeter plan | #121 / #155 | yes | 7 |
| JMeter analysis | #122 / #169 | yes | 7 |
| SonarQube and JaCoCo setup | #124 / #158 | yes | 8 |
| Quality summary | #125 / #163 | yes | 8 |
| Improvement 1: `ConstraintSet` refactoring | #126 / #161 | yes | 9 |
| Improvement 2: test coverage of `AcademicHistoryApiService` | #127 / #170 | yes | 9 |
| Improvements before/after document | #126 / #171 | yes | 9 |
| OWASP ZAP scan, manual security tests (also in Postman) | #128, #129 / #168 | yes | 6, 10 |
| Final newline in every file, checked in CI | #166 / #202 | yes | — |
| CHANGELOG and v1.0.0 release | #134 / #195, tag `v1.0.0` | on 6 Dec, before the demo | 11 |

Everything the demo uses is in `main`. Only the CHANGELOG (#195) and the `v1.0.0` tag and release (point 11) are made on 6 Dec, after the last rehearsal.

## Before the demo (rehearsal)

**Prerequisites:** Docker running, Java 21, Node.js and `jq` (every request below uses it to read the JSON; install with `brew install jq`).

Run once on a **clean clone, outside `Documents`** (iCloud creates `Name 2.class` copies in `backend/target` and breaks the build):

```bash
mkdir -p ~/Developer && cd ~/Developer
git clone https://github.com/Parallel-41/studymatch.git studymatch-demo
cd studymatch-demo
docker compose down -v && docker compose up -d
cd backend && ./mvnw clean verify && ./mvnw spring-boot:run
```

In a second terminal, start the frontend and check that the API answers:

```bash
cd ~/Developer/studymatch-demo/frontend && npm ci && npm run dev
curl -s http://localhost:8080/api/health
```

Variables used below (V10 students and the demo context):

```bash
API=http://localhost:8080/api
sid() { curl -s $API/students | jq ".[] | select(.number==\"$1\") | .id"; }
S01=$(sid V10-S01); S02=$(sid V10-S02); S19=$(sid V10-S19); S21=$(sid V10-S21); S22=$(sid V10-S22)
S23=$(sid V10-S23); S25=$(sid V10-S25); S26=$(sid V10-S26)
CTX=$(curl -s $API/grouping-contexts | jq '.[] | select(.name=="Software Quality Final Project (LEI)") | .id')
echo "S01=$S01 S23=$S23 S26=$S26 CTX=$CTX"
```

`verify` runs the 362 tests once and writes the JaCoCo report to `backend/target/site/jacoco/index.html`. (`clean test package` runs the tests twice and does not write the report.)

Keep open in the browser: the frontend (`http://localhost:5173`), the GitHub release page `v1.0.0`, the JaCoCo report (`backend/target/site/jacoco/index.html`), the [quality summary](../quality/README.md) and the [SonarQube screenshot](../quality/sonarqube-final-1aa5be5.png). SonarQube itself is not started for the demo (point 8).

## 1. Student profile (Erzhan, 2 min)

**Goal:** show how the academic history becomes the competency profile (ADR-0003).

1. History and profile of a strong PROG/DB student:
   ```bash
   curl -s $API/students/$S01/history | jq
   curl -s $API/students/$S01/profile | jq '.competencies[] | {code, level, confidence}'
   ```
   Point out: PROG1 and DB1 with grade 18 → high levels in the PROG and DB competencies, confidence from the ECTS of the evidence.
2. Explanation of one level:
   ```bash
   curl -s $API/students/$S01/profile/competencies/PROG_OO/explanation | jq
   ```
   Point out: one contribution per course unit (grade, weight, recency, points).
3. Show the radar by area on the profile page of **`V10-S19`**, not `V10-S01`: the radar needs data in at least three areas, and `V10-S01` has data only in Programming and Databases (the page says "Not enough data to display the radar chart."). `V10-S19` shows Programming, Web Development and Soft Skills & Teamwork from the API, and "No data for" the other three. Checked on `1aa5be5` (3 Dec).

## 2. Cold start (Hugo, 2 min)

**Goal:** students without enough history still get a profile and are still grouped (ADR-0003, R9).

1. Self-assessment only (`V10-S23`):
   ```bash
   curl -s $API/students/$S23/profile | jq '.competencies[] | {code, level, confidence}'
   ```
   Point out: levels come from the self-assessment, **confidence 0**.
2. No data at all (`V10-S26`):
   ```bash
   curl -s $API/students/$S26/profile | jq '.competencies[] | {code, level}'
   ```
   Point out: `level: null` in every area ("no data", never 0). Both students are in the demo context and will still be placed in a group in point 3.
3. Show the self-assessment onboarding form (#85).

## 3. Group formation (Daniel + Guilherme, 5 min)

**Goal:** generate groups for 23 students with a meaningful dataset, explain the matching strategy and let the lecturer change the input.

1. **Daniel** explains the strategy (ADR-0004 D1), with the ADR open:
   - complementarity of the six areas inside each group, and balance between groups;
   - levels weighted by confidence, so cold-start students count with less weight;
   - score = mean coverage − 0.5 × spread;
   - serpentine seeding, then swap local search with a stored seed: the same students and seed always give the same groups.
2. **Guilherme** shows the context and generates:
   ```bash
   curl -s $API/grouping-contexts/$CTX | jq '{name, participants: (.studentIds | length)}'
   curl -s -X POST $API/grouping-contexts/$CTX/generations -H 'Content-Type: application/json' -d '{"seed": 41}' \
     | tee /tmp/gen1.json | jq '{id, seed, score, warning, sizes: [.groups[] | .members | length]}'
   ```
   Expected: 23 students → sizes `5, 5, 5, 4, 4`, `warning: null`.
3. **Daniel** reads one group and its explanation:
   ```bash
   jq '.groups[0] | {number, score, explanation, members: [.members[] | {number, explanation}]}' /tmp/gen1.json
   ```
   Point out: areas covered, strongest and weakest area, balance against the other groups; the explanation of each member (strongest areas, or cold start).
4. **Guilherme** shows that generations are persisted and can be consulted:
   ```bash
   curl -s $API/grouping-contexts/$CTX/generations | jq
   GEN=$(jq .id /tmp/gen1.json)
   curl -s $API/grouping-contexts/$CTX/generations/$GEN | jq '{id, generatedAt, seed, score}'
   ```
5. **The lecturer changes the input.** Add the extra pool (`V10-S21`, `V10-S22`, `V10-S25`) → 26 students, and generate again:
   ```bash
   IDS=$(curl -s $API/grouping-contexts/$CTX | jq -c ".studentIds + [$S21, $S22, $S25]")
   curl -s -X PUT $API/grouping-contexts/$CTX/participants -H 'Content-Type: application/json' -d "{\"studentIds\": $IDS}" | jq '.studentIds | length'
   curl -s -X POST $API/grouping-contexts/$CTX/generations -H 'Content-Type: application/json' -d '{"seed": 41}' \
     | jq '{id, score, warning, sizes: [.groups[] | .members | length]}'
   ```
   Expected: 26 students → `5, 5, 4, 4, 4, 4`. Other changes the lecturer may ask for: 6, 7 or 11 participants → closest split with a `warning` (ADR-0004 D2); 3 participants → `422`.
6. Show the same flow in the browser: contexts page (participant picker) and groups page with the generation history (#139).

## 4. Team creativity: teacher constraints (Diego + Erzhan, 3 min)

**Goal:** the lecturer can keep students together (up to 5) or apart, and the generated groups never break these rules (ADR-0004 D3).

1. **Diego** creates the rules through the API (#154): `V10-S01` and `V10-S19` together, `V10-S01` and `V10-S02` apart.
   ```bash
   curl -s -X POST $API/grouping-contexts/$CTX/constraints -H 'Content-Type: application/json' \
     -d "{\"type\": \"TOGETHER\", \"studentIds\": [$S01, $S19]}" | jq
   curl -s -X POST $API/grouping-contexts/$CTX/constraints -H 'Content-Type: application/json' \
     -d "{\"type\": \"APART\", \"studentIds\": [$S01, $S02]}" | jq
   curl -s $API/grouping-contexts/$CTX/constraints | jq
   ```
   Expected: `201 Created` for each rule, then both rules in the list (`{ id, type, studentIds }`). Checked on `1aa5be5` (3 Dec).
2. **Erzhan** shows the same rules in the constraints editor of the contexts page (#139; #138 was closed and its content moved to #139), and removes and adds one rule from the browser.
3. **Diego** generates again (#165) and shows that `V10-S01` and `V10-S19` share a group, `V10-S01` and `V10-S02` do not, and the explanation says "Placed by the teacher's constraint" (#156):
   ```bash
   curl -s -X POST $API/grouping-contexts/$CTX/generations -H 'Content-Type: application/json' -d '{"seed": 41}' > /tmp/gen2.json
   jq '.groups[] | {number, members: [.members[].number]} | select(any(.members[]; . == "V10-S01" or . == "V10-S19" or . == "V10-S02"))' /tmp/gen2.json
   jq '.groups[].members[] | select(.number == "V10-S19") | .explanation' /tmp/gen2.json
   ```
4. Show that an impossible rule is rejected with `400`: `V10-S01` and `V10-S19` apart, while they must be together:
   ```bash
   curl -s -o /dev/null -w '%{http_code}\n' -X POST $API/grouping-contexts/$CTX/constraints -H 'Content-Type: application/json' \
     -d "{\"type\": \"APART\", \"studentIds\": [$S01, $S19]}"
   ```
   The same `400` is returned for a "together" rule with more than 5 students or a rule with a student who is not a participant. When participants change, the rules that refer to removed students are deleted (#154). The `422` of #165 is the safety net for a saved rule that still refers to a student who is no longer a participant: the generation returns `422` with the student id and nothing is saved. It is covered by `GroupGenerationServiceTest`.

Checked on `1aa5be5` (3 Dec): `V10-S01` and `V10-S19` in group 1, `V10-S02` in group 4, and the explanation of `V10-S19` ends with "Placed by the teacher's constraint."; the impossible rule returns `400`. The unit tests behind it: `GroupMatcherConstraintsTest`, `ConstraintSetTest` and `GroupGenerationServiceTest`.

## 5. JUnit (Hugo, 2 min)

**Goal:** run and discuss the unit and regression tests.

```bash
cd backend && ./mvnw test -Dtest='Group*Test,ConstraintSetTest,ColdStartPolicyTest,ProfileCalculatorTest'
```

Expected (`1aa5be5`, 3 Dec): **243 tests** in 21 classes, 0 failures, about 1.5 min. The log shows one `ERROR ... a foreign key constraint fails` line: it comes from an integration test that checks a rejected request, and is expected.

Discuss:
- `GroupSizePlannerTest`: `@ParameterizedTest` + `@CsvSource` for the 4–5 rule (e.g. 23 → 5+5+5+4+4), the closest split with a warning (6, 7, 11) and fewer than 4 students rejected (equivalence partitions and boundary values).
- `GroupMatcherTest`: every student placed exactly once, same students and seed give the same groups, students without data are placed too, a student listed twice is rejected.
- `GroupMatcherConstraintsTest`: together and apart rules are never broken.
- Regression: the Sprint 2 tests (`ProfileCalculatorTest`, `ColdStartPolicyTest`) still pass unchanged. Full suite: 362 tests, 0 failures (`./mvnw clean verify` on `1aa5be5`, 3 Dec).

## 6. Postman (Guilherme, 2 min)

**Goal:** a complete integration workflow with automated assertions (brief §7).

1. In Postman, run the folder **Test 4 — complete workflow**: student → grade → history → profile → context → participants → generation → read groups. Show the variables passing ids between requests and the green assertions.
2. Run the whole collection from the terminal:
   ```bash
   npx -y newman@6 run postman/StudyMatch.postman_collection.json -e postman/StudyMatch.local.postman_environment.json
   ```
   Expected (`main` after #168, 5 Dec; also after points 3–4, the database does not need to be clean): 28 requests, 64 assertions, 0 failures (25 requests and 56 assertions before the security tests of #168).
3. The collection creates its own contexts, and the contexts page then selects the last one: the one of the security test, named `Test ' OR 1=1 -- <script>alert(1)</script>`. Its name is shown as plain text and the script does not run, which point 10 can use. Before going back to the browser, select **Software Quality Final Project (LEI)** again.

Newman run and how to read its report: [`postman/README.md`](../../postman/README.md) (#119).

## 7. JMeter (Hugo, 2 min)

**Goal:** present and interpret the baseline and load results (brief §8).

- Plan: [`performance/README.md`](../../performance/README.md) — baseline 1 user × 20 iterations; load 25 users, 5 s ramp-up, 20 iterations; profile, students and contexts endpoints.
- Results and interpretation of average, median, p95, throughput and error rate: [`performance/README.md`](../../performance/README.md) (#122).

## 8. Quality metrics (Daniel, 2 min)

**Goal:** present the JaCoCo and SonarQube results and the most relevant quality problem.

- Open the [quality summary](../quality/README.md) (#125) and the [screenshot of the SonarQube dashboard](../quality/sonarqube-final-1aa5be5.png) of the final analysis (`1aa5be5`, 3 Dec). SonarQube is not started during the demo. To repeat the analysis: [`docs/quality/sonarqube.md`](../quality/sonarqube.md).
- Baseline (29 Nov): line coverage 86.9 %, branch coverage 77.5 %, duplicated lines 0.0 %, 0 maintainability issues, 2 reliability issues (`java:S2789`).
- Final (3 Dec, `1aa5be5`): line coverage **92.6 %**, branch coverage **81.0 %**, duplicated lines 0.0 %, **0 issues**, maintainability, reliability and security rated **A**, 0 security hotspots, quality gate passed. No method above CCN 15.
- Most relevant problem: complexity concentrated in the constraint logic (`ConstraintSet.of`, CCN 17, the only method above 15), and weak coverage in `AcademicHistoryApiService` (coverage 9.8 %, 41 of 47 lines uncovered).

## 9. Improvement (Daniel, 2 min)

**Goal:** a concrete Before → Problem → Improvement → After example (brief §11).

| Before | Problem | Improvement | After |
|---|---|---|---|
| `ConstraintSet.of`: one 53-line method, CCN 17; 2 `java:S2789` issues | Hard to review the method that guarantees the teacher's constraints; an `Optional` that may itself be `null` | Extract Method into small private methods, no change in behaviour; `Objects.requireNonNull` on `warning` (#126, PR #161) | Merged in PR #161. `ConstraintSet.of` CCN 17 → 2 (largest extracted method 6); cognitive complexity of `ConstraintSet` 52 → 44; 0 `java:S2789`, reliability C → A. The same tests pass, plus 2 new ones |

Show the diff of PR #161 and the before/after in `docs/quality/improvements.md`. Improvement 2: test coverage of `AcademicHistoryApiService`, 9.8 % before, 100 % after (#127, PR #170).

## 10. Security (Diego, 2 min)

**Goal:** present the ZAP analysis and the manual security test (brief §12).

- OWASP ZAP scan of the running API: relevant alert, affected component, real problem or false positive, action: `docs/quality/security.md` and `docs/quality/zap-report.html` (#128, PR #168).
- Manual security-oriented tests (Test → Expected → Observed → Conclusion): same document, and the folder "Security — manual API tests" of the Postman collection, already run in point 6 (#129, PR #168). The context with the `<script>` name left by that run shows on the contexts page as plain text.

## 11. Final release (Daniel, 2 min)

**Goal:** show the release and how the project is built and run (brief §14 and §15).

1. Open the GitHub Release `v1.0.0`: release notes, implemented features, improvements, known limitations, run instructions, and `CHANGELOG.md` (#134).
2. Show the build from the rehearsal clone (already done before the demo, to save time):
   ```bash
   cd ~/Developer/studymatch-demo/backend && ./mvnw clean verify
   ```
3. Point to the README steps: `docker compose up -d`, `./mvnw spring-boot:run`, `cd frontend && npm ci && npm run dev`.

## Closing (Daniel, 30 s)

- Sprint 3 delivered: automatic group formation with an explained matching strategy, persisted generations and teacher constraints, tested with JUnit, Postman and JMeter, measured with JaCoCo and SonarQube, improved and checked for security.
- Known limitations: listed in the release notes.

## Rehearsal log

| Date | Clone | Duration | Problems found | Fixed in |
|---|---|---|---|---|
| 3 Dec | Clean clone of `main` at `1aa5be5`, empty database (ports 3308/8082/5175 because 3306/8080/5173 were in use) | — | Points 1–6 as written (JUnit filter: 243 tests, 0 failures; Newman 25/56/0). Radar of `V10-S01` not shown (only 2 areas with data); the setup does not create the JaCoCo report nor start SonarQube; quality summary, improvements, security docs, `CHANGELOG.md` and `v1.0.0` not in `main` yet | Guide: `480f876` (radar, `clean verify`, SonarQube screenshot). README: PR #196. Missing documents: #163, #171, #168; CHANGELOG: PR #195 |
| 3 Dec | Second run, literal: new clone of `main` at `1aa5be5`, ports 3306/8080/5173 | — | Same results as the first run for points 1–6 (build 2 min 16 s, Newman 25/56/0 on the default environment). Radar of `V10-S01` still not shown. After point 6 the contexts page selects the context created by Newman (`Postman run PM-…`), so select the demo context again; the generation history shows "1 groups" for that context | Guide: `480f876` (select the demo context again after Newman). "1 groups": left for v1.1 (`messages.ts`) |
| 5 Dec | Clean clone of `main` at `7738a05`, empty database, ports 3306/8080/5173, commands as written | ~6 min (build 1 min 52 s, JUnit filter 1 min 39 s) | Points 1–10 OK: build 362 tests, JUnit filter 243 tests, Newman 28/64/0, radar of `V10-S19` shown, same groups and scores (49.0, 49.2) as on 3 Dec, quality, improvements and security documents in `main`. After Newman the contexts page selects the security test context (`Test ' OR 1=1 -- <script>…`, rendered as text), not `Postman run PM-…`. Point 11: `CHANGELOG.md` (PR #195) and `v1.0.0` not created yet | Guide (points 6.2, 6.3, 9 and 10, "What is in `main`"): PR #195. Release on 6 Dec |
