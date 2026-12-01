# Sprint 3 final demo — script

Part of #135 · Sprint 3 · Team Parallel 41

The final demo follows the 11 points of brief §17, in about 25 minutes. Each point has a presenter, the data it uses, the exact steps and the expected result, so anyone can repeat it on a clean clone. Every member presents what they built (brief §13).

> **Draft.** Written before the code freeze of 1 Dec. The table below and the scenarios marked *fallback* will be updated after the freeze and checked in the rehearsal on a clean clone.

## What is in `main` (state on 2026-12-01, 18:00)

| Feature | Issue / PR | In `main`? | Used in |
|---|---|---|---|
| Profile calculator, cold-start policy, profile and explanation API (Sprint 2) | #48, #53, #49, #56 | yes | 1, 2 |
| Self-assessment onboarding form | #54 / #85 | **open** | 2 |
| Demo dataset V10 (26 students, 23-student context) | #112 / #152 | yes | 1, 2, 3, 4 |
| Grouping contexts API and participants | #101 / #144, #102 / #148 | yes | 3 |
| Grouping contexts page with participant picker | #103 / #140 | yes | 3 |
| Group sizes 4–5 (`GroupSizePlanner`) | #106 / #143 | yes | 3, 5 |
| `GroupMatcher` (serpentine seeding + swap local search) | #107 / #145, #146, #147 | yes | 3, 5 |
| Group explanation (`GroupExplainer`) | #108 / #149 | yes | 3 |
| Generations: generate, persist, consult | #110 / #157, #159, #160 | yes | 3, 6 |
| Groups page with generation history | #111 / #139 | **open** | 3 |
| Constraint model and matcher with together/apart rules | #115 / #150, #151 | yes | 4, 5 |
| Constraints persistence and API | #114 / #154 | **open** | 4 |
| Constraints wired into generation | #115 / PR to open | **open** | 4 |
| Explanation notes members placed by a constraint | #115 / #156 | **open** | 4 |
| Constraints editor (UI) | #116 / #138 | **open** | 4 |
| Postman collection (tests 1–5 of §7.1) | #118 / #162 | **open** (approved) | 6 |
| Newman run | #119 | **pending** | 6 |
| JMeter plan | #121 / #155 | yes | 7 |
| JMeter analysis | #122 | **pending** | 7 |
| SonarQube and JaCoCo setup, quality summary | #124 / #158, #125 / #163 | **open** | 8 |
| Improvement 1: `ConstraintSet` refactoring | #126 / #161 | **open** | 9 |
| Improvement 2 | #127 | **pending** | 9 |
| OWASP ZAP scan, manual security test | #128, #129 | **pending** | 10 |
| CHANGELOG and v1.0.0 release | #134 | **pending** | 11 |

Rows marked **open** or **pending** have a fallback in the scenario below. Update this table after the freeze and on the day of the demo.

## Before the demo (rehearsal)

**Prerequisites:** Docker running, Java 21, Node.js and `jq` (every request below uses it to read the JSON; install with `brew install jq`).

Run once on a **clean clone, outside `Documents`** (iCloud creates `Name 2.class` copies in `backend/target` and breaks the build):

```bash
mkdir -p ~/Developer && cd ~/Developer
git clone https://github.com/Parallel-41/studymatch.git studymatch-demo
cd studymatch-demo
docker compose down -v && docker compose up -d
cd backend && ./mvnw clean test package && ./mvnw spring-boot:run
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
S01=$(sid V10-S01); S19=$(sid V10-S19); S21=$(sid V10-S21); S22=$(sid V10-S22)
S23=$(sid V10-S23); S25=$(sid V10-S25); S26=$(sid V10-S26)
CTX=$(curl -s $API/grouping-contexts | jq '.[] | select(.name=="Software Quality Final Project (LEI)") | .id')
echo "S01=$S01 S23=$S23 S26=$S26 CTX=$CTX"
```

Keep open in the browser: the frontend (`http://localhost:5173`), the GitHub release page, the JaCoCo report and SonarQube (`http://localhost:9000`).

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
3. Show the same student on the profile page (radar by area). *Confirm in the rehearsal that the radar uses real data from the API, not the example data.*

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

**Fallback if #85 is not merged:** skip step 3 and show `ColdStartPolicyTest` (α = 0, α = 1, ECTS just below / at / above 12).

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
6. Show the same flow in the browser: contexts page (participant picker) and groups page with the generation history.

**Fallback if #139 (groups page) is not merged:** steps 2–5 with `curl` only, and the contexts page for the participants.

## 4. Team creativity: teacher constraints (Diego + Erzhan, 3 min)

**Goal:** the lecturer can keep students together (up to 5) or apart, and the generated groups never break these rules (ADR-0004 D3).

1. **Diego** creates the rules through the API (#154): `V10-S01` and `V10-S19` together, `V10-S01` and `V10-S02` apart.
   *Exact requests to be completed after the freeze, from the merged API.*
2. **Erzhan** shows the same rules in the constraints editor (#138).
3. **Diego** generates again and shows that `V10-S01` and `V10-S19` share a group, `V10-S01` and `V10-S02` do not, and the explanation says "Placed by the teacher's constraint" (#156).
4. Show that an impossible rule is rejected. *Confirm the exact status codes after #154 is merged.* In #154, creating a "together" rule with 6 students, or a rule with a student who is not a participant, returns `400` (`IllegalArgumentException`). The `422` only appears when generating, if a saved rule refers to a student who is no longer a participant.

**Fallback if the constraints are not wired into generation by the freeze:** show the rules saved and displayed (steps 1–2), say clearly that generation does not use them yet, and prove the behaviour with the unit tests:

```bash
cd backend && ./mvnw test -Dtest='GroupMatcherConstraintsTest,ConstraintSetTest'
```

## 5. JUnit (Hugo, 2 min)

**Goal:** run and discuss the unit and regression tests.

```bash
cd backend && ./mvnw test -Dtest='Group*Test,ConstraintSetTest,ColdStartPolicyTest,ProfileCalculatorTest'
```

Discuss:
- `GroupSizePlannerTest`: `@ParameterizedTest` + `@CsvSource` for the 4–5 rule (e.g. 23 → 5+5+5+4+4), the closest split with a warning (6, 7, 11) and fewer than 4 students rejected (equivalence partitions and boundary values).
- `GroupMatcherTest`: every student placed exactly once, same students and seed give the same groups, students without data are placed too, a student listed twice is rejected.
- `GroupMatcherConstraintsTest`: together and apart rules are never broken.
- Regression: the Sprint 2 tests (`ProfileCalculatorTest`, `ColdStartPolicyTest`) still pass unchanged. Full suite: about 300 tests, 0 failures (`./mvnw clean verify`).

## 6. Postman (Guilherme, 2 min)

**Goal:** a complete integration workflow with automated assertions (brief §7).

1. In Postman, run the folder **Test 4 — complete workflow**: student → grade → history → profile → context → participants → generation → read groups. Show the variables passing ids between requests and the green assertions.
2. Run the whole collection from the terminal:
   ```bash
   npx -y newman@6 run postman/StudyMatch.postman_collection.json -e postman/StudyMatch.local.postman_environment.json
   ```
   Expected (1 Dec, clean database): 25 requests, 56 assertions, 0 failures.

**Fallback if #162 is not merged:** run the collection from its branch. Newman report: *pending, #119*.

## 7. JMeter (Hugo, 2 min)

**Goal:** present and interpret the baseline and load results (brief §8).

- Plan: [`performance/README.md`](../../performance/README.md) — baseline 1 user × 20 iterations; load 25 users, 5 s ramp-up, 20 iterations; profile, students and contexts endpoints.
- Results and interpretation of average, median, p95, throughput and error rate: *pending, #122*.

## 8. Quality metrics (Daniel, 2 min)

**Goal:** present the JaCoCo and SonarQube results and the most relevant quality problem.

- Open the [quality summary](../quality/README.md) (#125) and the SonarQube dashboard.
- Baseline (29 Nov): line coverage 86.9 %, branch coverage 77.5 %, duplicated lines 0.0 %, 0 maintainability issues, 2 reliability issues (`java:S2789`). *Final values after the freeze.*
- Most relevant problem: complexity concentrated in the constraint logic (`ConstraintSet.of`, CCN 17, the only method above 15), and weak coverage in `AcademicHistoryApiService` (9.8 %).

## 9. Improvement (Daniel, 2 min)

**Goal:** a concrete Before → Problem → Improvement → After example (brief §11).

| Before | Problem | Improvement | After |
|---|---|---|---|
| `ConstraintSet.of`: one 53-line method, CCN 17; 2 `java:S2789` issues | Hard to review the method that guarantees the teacher's constraints; an `Optional` that may itself be `null` | Extract Method into small private methods, no change in behaviour; `Objects.requireNonNull` on `warning` (#126, PR #161) | *After values from the post-freeze analysis*; the same tests pass, plus 2 new ones |

Show the diff of PR #161 and the before/after in `docs/quality/improvements.md`. Improvement 2: *pending, #127*.

## 10. Security (Diego, 2 min)

**Goal:** present the ZAP analysis and the manual security test (brief §12).

- OWASP ZAP scan of the running API: relevant alert, affected component, real problem or false positive, action: *pending, #128*.
- Manual security-oriented test (Test → Expected → Observed → Conclusion): *pending, #129*.

## 11. Final release (Daniel, 2 min)

**Goal:** show the release and how the project is built and run (brief §14 and §15).

1. Open the GitHub Release `v1.0.0`: release notes, implemented features, improvements, known limitations, run instructions, and `CHANGELOG.md` (#134).
2. Show the build from the rehearsal clone (already done before the demo, to save time):
   ```bash
   cd ~/Developer/studymatch-demo/backend && ./mvnw clean test package
   ```
3. Point to the README steps: `docker compose up -d`, `./mvnw spring-boot:run`, `cd frontend && npm ci && npm run dev`.

## Closing (Daniel, 30 s)

- Sprint 3 delivered: automatic group formation with an explained matching strategy, persisted generations and teacher constraints, tested with JUnit, Postman and JMeter, measured with JaCoCo and SonarQube, improved and checked for security.
- Known limitations: listed in the release notes.

## Rehearsal log

| Date | Clone | Duration | Problems found | Fixed in |
|---|---|---|---|---|
| *pending* | | | | |
