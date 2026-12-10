# Quality summary (#125)

Quality metrics of the StudyMatch backend for Sprint 3 (brief §9 and §10), with the interpretation of each value and links to the other quality evidence (Postman, JMeter, improvements and security).

> **Baseline and final values.** The baseline is the analysis of **29 Nov 2026** (before the code freeze). The final values are the analysis of the frozen `main` at **`1aa5be5`** (3 Dec 2026), which includes everything merged until the freeze plus #165 (constraints wired into generation), the agreed exception to the freeze. The team-selected metric (§7) was recalculated for the release (#134) on 5 Dec, with every merged pull request.

## 1. Summary (brief §10)

| Metric | Baseline (29 Nov) | Final | Interpretation |
|---|---|---|---|
| Line coverage | 86.9 % (186 of 1418 lines uncovered) | **92.6 %** (120 of 1613 lines uncovered) | Good. The business logic is well covered (`grouping.domain` 98.4 %, `profile.domain` 91.9 %, `profile.application` 98.0 %). `AcademicHistoryApiService` went from 12.8 % of its lines (41 of 47 uncovered) to 100 % (improvement 2, #127). The remaining gaps are `Student` validation and the competency catalogue. See §3. |
| Branch coverage | 77.5 % (129 of 573 conditions uncovered) | **81.0 %** (114 of 599 conditions uncovered) | About 12 points below line coverage: many validation and error branches are never taken by the tests. Above 96 % in the matching logic (`GroupMatcher`, `ConstraintSet`, `GroupExplainer`), weak in `Student` (43.8 %). See §3. |
| Cyclomatic complexity (lizard) | 527 in total; average 1.8 per method (293 methods); highest `ConstraintSet.of` with 17 | **589** in total; average **1.7** per method (341 methods); highest `Student::validateFields` with 12, **no method above 15** | Most methods are small. The complexity is concentrated in the grouping domain (`GroupMatcher`, `ConstraintSet`, `GroupExplainer`), which is expected for the matching algorithm. `ConstraintSet.of` was the only method above 15; after the refactoring in PR #161 (#126) it has 2. The total grew with the Sprint 3 code (constraints API, generation with constraints). All complexity values in this row come from lizard. See §4. |
| Duplicated lines | 0.0 % (0 duplicated blocks) | **0.0 %** (0 duplicated blocks) | No duplicated business logic was found. Nothing to refactor. See §5. |
| Maintainability issues | 0 issues (rating A); reliability: 2 major issues `java:S2789` (rating C) | **0 issues**; maintainability, reliability and security rated **A**; 0 security hotspots; quality gate passed | No maintainability issues. The two reliability issues were real (a null check on an `Optional`); they were fixed in PR #161 (#126) and reliability went from C to A. See §6. |
| Team-selected metric: reviewed pull requests | 57 of 57 merged PRs (100 %) approved by another member before merge (data of 1 Dec) | **76 of 76** (100 %), every PR merged before #195; median time to first review 27.5 h → 5.5 h → 17.6 h (Sprints 1–3); reviews that found a problem 0 % → 4 % → 22 % | 100 % is guaranteed by the branch rule, so the useful part is how the reviews evolved: they started catching real defects, but in the last week of Sprint 3 the first review got slower because many PRs waited for the same reviewer. 23 of 76 PRs are larger than 400 lines. See §7. |

## 2. How the values were measured

| | |
|---|---|
| Tools | JaCoCo (coverage, imported by SonarQube), SonarQube Community Build 26.11 with the "Sonar way core" profile, lizard (cyclomatic complexity per method), GitHub REST API (team-selected metric) |
| Baseline analysis | 29 Nov 2026, 18:29, `main` at `28257e8` with the SonarQube setup of #158; 298 tests, 0 failures |
| Final analysis | 3 Dec 2026, `main` at `1aa5be5` (frozen `main` plus #165); 362 tests, 0 failures; same SonarQube version and profile |
| How to repeat it | [SonarQube and JaCoCo guide](sonarqube.md) (#124, PR #158) |

## 3. Test coverage (brief §9.1)

Coverage per package and per file below is the SonarQube **Coverage** measure, which counts lines and conditions together. It is therefore lower than the line coverage of §1 wherever there are uncovered conditions.

| Package | Baseline | Final |
|---|---|---|
| `grouping.domain` | 95.5 % | 97.2 % |
| `grouping.application` | 100 % | 96.7 % |
| `grouping.api` | 100 % | 100 % |
| `profile.domain` | 90.4 % | 90.4 % |
| `profile.application` | 97.3 % | 97.4 % |
| `student.domain` | 55.4 % | 55.4 % |
| `academic.domain` | 70.3 % | 84.7 % |
| `academic.application` | 48.2 % | 87.2 % |
| `competency.domain` | 64.3 % | 64.3 % |
| `competency.application` | 36.4 % | 36.4 % |

**Important code with weak coverage:**

| File (SonarQube Coverage) | Baseline | Final | Why it matters | Decision |
|---|---|---|---|---|
| `AcademicHistoryApiService` | 9.8 % (lines 12.8 %: 41 of 47 uncovered; 0 of 14 conditions covered) | 100 % (all 47 lines and 14 conditions) | It feeds the academic history used by the profile and therefore by the matching | Improvement 2: unit tests in PR #170 (#127) |
| `Student` | 55.4 % (lines 65.3 %: 26 of 75 uncovered; conditions 43.8 %: 36 of 64 uncovered) | 55.4 % (unchanged) | Field validation of every student (`Student::validateFields`, CCN 12) | Not changed in Sprint 3; candidate for the next quality iteration |
| `CompetencyCatalogueService` | 36.4 % (14 of 22 lines uncovered; no conditions) | 36.4 % (unchanged) | Catalogue of the six competency areas | Low risk: read-only data loaded by migration |

The core of Sprint 3 (group sizes, matcher, constraints, explanation, generations, including the generation with constraints of #165) is above 95 %, so no extra tests are needed there.

## 4. Cyclomatic complexity (brief §9.2)

**Methods with the highest cyclomatic complexity (lizard, baseline):**

| CCN | Lines | Method |
|---|---|---|
| 17 | 53 | `ConstraintSet::of` |
| 12 | 32 | `Student::validateFields` |
| 11 | 54 | `GroupMatcher::improve` |
| 10 | 40 | `GroupExplainer::groupText` |
| 10 | 39 | `AcademicHistoryService::evidenceGradesFor` |

**Methods with the highest cyclomatic complexity (lizard, final):** `Student::validateFields` 12, `GroupMatcher::improve` 11, `AcademicHistoryService::evidenceGradesFor` 10, `GroupExplainer::groupText` 10, `GroupMatcher::place` 8, `ConstraintSet::isSatisfiedBy` 8. `ConstraintSet::of` now has 2.

**Files with the highest cognitive complexity (SonarQube):**

| File | Baseline | Final |
|---|---|---|
| `GroupMatcher` | 58 | 58 |
| `ConstraintSet` | 52 | 44 |
| `GroupExplainer` | 30 | 31 |
| `Student` | 26 | 26 |
| `AcademicHistoryService` | 17 | 17 |
| `ProfileCalculator` | 15 | 15 |

**Most complex method: `ConstraintSet.of`.** It turned the teacher's rules into a constraint set in a single method: it checked that every student in a rule is a participant, joined the "together" rules into blocks, rejected blocks larger than five students, added the "apart" pairs and rejected an "apart" rule between students of the same block. Each check added its own branches.

- **Decision:** reduce it. Every rule must stay correct (ADR-0004 D3: constraints are never broken), and one long method with many branches is hard to review and change.
- **Action:** Extract Method into small private methods, with no change in behaviour, in PR #161 (merged, #126). CCN after: **2** (largest extracted method: 6), and the cognitive complexity of `ConstraintSet` went from 52 to 44. Before and after: [improvements](improvements.md) *(PR #171)*.

`GroupMatcher::improve` (CCN 11) is kept as it is: the swap local search is the heart of the algorithm, it is covered by tests and splitting it further would hide the loop that it implements.

## 5. Code duplication (brief §9.3)

Duplicated lines: **0.0 %**, with no duplicated blocks. The Sprint 3 code reuses the profile of Sprint 2 (`MatchingCandidate.fromProfile`) instead of recalculating it, so no business logic is repeated. No action is needed.

## 6. Maintainability findings (brief §9.4)

SonarQube reported no maintainability issues in the baseline, and **no issues at all** in the final analysis. The relevant findings are the two reliability issues and the complexity of §4:

| Finding | Why it matters | Decision | Action |
|---|---|---|---|
| `java:S2789` in `GroupAssignment.java:17` and `GroupPlan.java:17`: null check on an `Optional` (`warning`) | An `Optional` that is itself `null` hides a bug: the "no warning" case must be `Optional.empty()` | Real problem: fix | `Objects.requireNonNull` on `warning` and tests for the null case: fixed in PR #161 (#126); reliability rating C → **A** |
| Cognitive complexity of `ConstraintSet` (52) and `ConstraintSet.of` (CCN 17) | Hard to review the method that guarantees the teacher's constraints | Reduce | Extract Method: PR #161 (#126); after: 44 and CCN 2 |
| Cognitive complexity of `GroupMatcher` (58) | Highest in the project | Accept | It is the matching algorithm (ADR-0004 D1), split into scoring, seeding and local search, and its package `grouping.domain` has 98.4 % of its lines covered (Coverage 97.2 %) |

## 7. Team-selected metric: reviewed pull requests (brief §9.5)

**What it measures:** the percentage of merged pull requests approved by another team member before the merge, completed with three indicators of the quality of the review: time to the first review, reviews that found a problem and size of the pull request.

**Why it is useful:** every change of StudyMatch reaches `main` through a reviewed pull request (brief §13). This metric checks that the process is really followed and whether the review is useful, not only present. It is a process compliance metric, and it also shows the participation of every member.

| Sprint | Merged PRs | Approved by another member before merge | Median time to first review | Reviews that found a problem | Median size (lines +/-) | PRs > 400 lines |
|---|---|---|---|---|---|---|
| Sprint 1 | 16 | 16 (100 %) | 27.5 h | 0 (0 %) | 110 | 3 |
| Sprint 2 | 24 | 24 (100 %) | 5.5 h | 1 (4 %) | 272 | 8 |
| Sprint 3 | 36 | 36 (100 %) | 17.6 h | 8 (22 %) | 264 | 12 |
| **Total** | **76** | **76 (100 %)** | **20.7 h** | **9 (12 %)** | **196** | **23** |

*Data of 5 Dec 2026, recalculated for the release (#134): every pull request merged into `main` before #195, the release PR of v1.0.0 (the last ones #202 and #168, on 5 Dec at 18:01). Sprint by merge date. Produced by [`scripts/pr-review-metric.py`](../../scripts/pr-review-metric.py), so anyone can repeat it. The first calculation (1 Dec, 57 PRs up to #160) gave the same values for Sprints 1 and 2.*

**Interpretation:**

- **Approved PRs: 100 %.** All 76 pull requests were approved by another member before the merge. The protection rule of `main` (one approval) guarantees it, so on its own it says little; the other columns say how the reviews were done.
- **More useful reviews:** in Sprint 1 no review found a problem; in Sprint 3 the reviews of 8 of 36 PRs (22 %) did (changes requested, inline comments or a written comment). For example, the review of #152 found that the demo dataset did not include the cold-start students required by #112, and the review of #168 found that `security.md` was cut off and that the Postman collection had been reformatted; both were fixed before the merge.
- **Slower first review in Sprint 3:** the median went from 27.5 h (Sprint 1) to 5.5 h (Sprint 2) and back up to 17.6 h. On 1 Dec, with only the first part of the sprint, it was 2.6 h. Two causes: some PRs were opened long before they could be reviewed (#85 waited for the Sprint 2 form, about 14 days), and in the last week many documentation PRs (#163, #164, #167, #171) waited for the same reviewer. Spreading the reviews of the last week over more members is the first point to improve.
- **Larger PRs:** the median size stayed between 110 and 272 lines, but 23 of 76 PRs are larger than the 400 lines of the team working rules. For v1.1 the team splits large changes into stacked PRs (for example #197–#199 and #200–#201) so that each one stays reviewable.

**Method:** GitHub REST API, in [`scripts/pr-review-metric.py`](../../scripts/pr-review-metric.py). For each merged PR, `pulls/{n}/reviews`. "Reviewed" means an `APPROVED` review by someone other than the author, submitted before `merged_at`. Time to first review = first review by another member − the moment the PR was opened for review (`created_at`, or the last "ready for review" before that review when it started as a draft). "Found a problem" = at least one review by another member with state `CHANGES_REQUESTED`, with inline comments, or a comment review with a written body (an approval with a note does not count).

## 8. Other quality evidence

| Evidence | Brief | Document | Issue |
|---|---|---|---|
| Postman collection and integration tests | §7 | [`postman/`](../../postman/README.md) | #118 (PR #162) |
| Newman run | §7 | [`postman/README.md`](../../postman/README.md) | #119 (PR #167) |
| JMeter test plan | §8 | [`performance/`](../../performance/README.md) | #121 |
| JMeter baseline vs. load analysis | §8 | [`performance/README.md`](../../performance/README.md) | #122 (PR #169) |
| Improvement 1: maintainability (`ConstraintSet`) | §11 | [improvements](improvements.md) *(PR #171)* | #126 (PR #161) |
| Improvement 2: test coverage of `AcademicHistoryApiService` | §11 | [improvements](improvements.md) *(PR #171)* | #127 (PR #170) |
| OWASP ZAP scan | §12.1 | `security.md`, `zap-report.html` *(PR #168, changes requested)* | #128 |
| Manual security-oriented API test | §12.2 | `security.md` and Postman security tests *(PR #168, changes requested)* | #129 |
| SonarQube and JaCoCo guide | §9 | [sonarqube.md](sonarqube.md) | #124 (PR #158) |

## 9. Addendum: v1.0 → v1.1 (#187)

How quality changed from the `v1.0.0` release to `v1.1.0`, for every metric of §1 (brief §10) and for the checks added in v1.1 (#206–#211).

> **Provisional values.** The v1.1 column was measured on `main` at **`9526955`** (10 Dec 2026), before the last merges of the milestone. It is replaced with the analysis of the final `main` after the last merge (Sat 12 Dec), following §9.3. The **v1.0.0** column is final.
>
> v1.0.0 = tag `v1.0.0` (6 Dec) on `75f491a` (#195, merged 5 Dec). The commits between the final analysis of §2 (`1aa5be5`) and the tag changed only documentation (#168 also the Postman collection; #194 and #195 also `.gitignore` and the metric script), and #202 added the final newline to files, with its check in CI. No backend or frontend code changed, so the SonarQube and lizard values of §1 are also the values of the tag (lizard 1.26.1 on the tag gives the same 341 methods and average 1.7).

### 9.1 Metrics of §1 (brief §10)

| Metric | v1.0.0 | v1.1, provisional (`main` at `9526955`, 10 Dec) | Source |
|---|---|---|---|
| Tests | backend 362 (JUnit, 0 failures); frontend 63 (Vitest) | backend **427**, 0 failures, 0 skipped; frontend **100** | `./mvnw clean verify` (Docker running), `npm test` |
| Line coverage | SonarQube **92.6 %** (120 of 1613 lines uncovered); JaCoCo 92.5 % (1494 of 1616) | JaCoCo **92.9 %** (1674 of 1802); SonarQube: pending | JaCoCo report of `./mvnw clean verify`; SonarQube |
| Branch coverage | **81.0 %** (485 of 599; same in SonarQube and JaCoCo) | JaCoCo **81.9 %** (548 of 669); SonarQube: pending | idem |
| Cyclomatic complexity (lizard) | **589** in total; average **1.7** per method (341 methods); highest `Student::validateFields` 12; no method above 15 | **669** in total; average **1.7** per method (395 methods); highest `Student::validateFields` 12; no method above 15 | `lizard backend/src/main/java` (lizard 1.26.1) |
| Duplicated lines | **0.0 %** (0 blocks) | pending | SonarQube |
| Issues and ratings | **0 issues**; maintainability, reliability and security **A**; 0 security hotspots; quality gate passed | pending | SonarQube |
| Team-selected metric: reviewed PRs | **76 of 76** (100 %), every PR merged before #195; median first review 20.7 h; reviews that found a problem 9 (12 %); 23 PRs > 400 lines | **9 of 9** (100 %) merged in v1.1 up to #229; median first review **2.2 h**; reviews that found a problem 1 (11 %); median size 487 lines; 5 PRs > 400 lines | `scripts/pr-review-metric.py` (period "v1.1"), §7 |

*SonarQube "pending": the analysis of v1.1 needs a SonarQube token, which is generated for the final analysis.*

### 9.2 Checks added in v1.1

| Metric | v1.0.0 | v1.1, provisional (`main` at `9526955`, 10 Dec) | Where |
|---|---|---|---|
| Mutation score (PIT, `grouping.domain`) | **82 %** (283 of 345 mutants killed; test strength 90 %) | **86 %** (296 of 345; test strength 94 %) | `./mvnw -P mutation verify`; [mutation-testing.md](mutation-testing.md) (#209, PR #215) |
| Architecture rules (ArchUnit) | none | **4 rules**, all pass; 2 of them frozen with 1 known violation each (#212, #213) | `ArchitectureTest`; [architecture README](../architecture/README.md) (#208, PR #214) |
| Parameterized test cases (backend) | **128** invocations in 26 `@ParameterizedTest` methods | **150** invocations in 32 methods | surefire reports (#206: PRs #216 and #223 add the group size and sign-in lock tables) |
| Coverage of new code (CI gate, ≥ 80 %) | none | **94.1 %** (241 of 256 lines and branches new since `v1.0.0`); required check of `main` | `scripts/new-code-gate.py`; [sonarqube.md §7](sonarqube.md) (#207, PR #218) |
| Accessibility (axe) | none | not on `main` yet | [accessibility.md](accessibility.md) (#211, PR #226) |
| `npm audit` (high) | **2** (`vite`, `undici`; development only) | **2** (`vite`, `undici`; development only; 0 with `--omit=dev`) | `npm audit` (#210, PR #217 fixes them) |

### 9.3 Steps to replace the provisional values

On the final `main` of v1.1, after the last merge:

1. `cd backend && ./mvnw clean verify` with Docker running, then the SonarQube analysis ([sonarqube.md §3](sonarqube.md)): tests, coverage, duplication, issues, ratings and the Sonar way gate on new code (also 0 new bugs and 0 new vulnerabilities, which CI does not check).
2. `lizard backend/src/main/java` for the complexity.
3. `./mvnw -P mutation verify` for the mutation score, and the number of parameterized invocations from the surefire reports.
4. `python3 scripts/new-code-gate.py --base v1.0.0 --minimum 80` for the coverage of new code.
5. `cd frontend && npm test` (tests and axe checks) and `npm audit`.
6. `python3 scripts/pr-review-metric.py` for the team metric. Its "v1.1" period counts the PRs merged from 7 Dec to 12 Dec, 23:59. When the script is run again, Sprint 3 also counts #195 (merged on 5 Dec), so the v1.0 total becomes 77; the 76 of §7 are the PRs merged before #195.
7. Replace the provisional column with the final values and one line of interpretation per metric: what changed, and why (the new authentication and areas code, and the checks of #206–#211).
