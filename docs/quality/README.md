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
| Improvement 3 (v1.1): the hard-coded hash found by SonarQube (`java:S6437`) | §11 | [improvements](improvements.md) | #187 (PR #264) |
| OWASP ZAP scan | §12.1 | `security.md`, `zap-report.html` *(PR #168, changes requested)* | #128 |
| Manual security-oriented API test | §12.2 | `security.md` and Postman security tests *(PR #168, changes requested)* | #129 |
| SonarQube and JaCoCo guide | §9 | [sonarqube.md](sonarqube.md) | #124 (PR #158) |

## 9. Addendum: v1.0 → v1.1 (#187)

How quality changed from the `v1.0.0` release to `v1.1.0`, for every metric of §1 (brief §10) and for the checks added in v1.1 (#206–#211).

> **Final values.** The v1.1 column was measured on `main` at **`fcf3c69`** (12 Dec 2026, 17:29), the merge of #239, the last pull request with code of milestone v1.1. #238 (the trajectory page) is out of v1.1.0. The values replace the provisional ones of 10 Dec (`9526955`); where they help to read a change, the provisional value is named in the interpretation. **SonarQube and JaCoCo after #264** (the fix of the only issue that SonarQube found, §9.3) were measured again on **`7a78178`** (13 Dec, 01:08), the commit of the tag `v1.1.0`, with the same server, profile and new-code period.
>
> v1.0.0 = tag `v1.0.0` (6 Dec) on `75f491a` (#195, merged 5 Dec). The commits between the final analysis of §2 (`1aa5be5`) and the tag changed only documentation (#168 also the Postman collection; #194 and #195 also `.gitignore` and the metric script), and #202 added the final newline to files, with its check in CI. No backend or frontend code changed, so the SonarQube and lizard values of §1 are also the values of the tag (lizard 1.26.1 on the tag gives the same 341 methods and average 1.7).
>
> **Same method on both sides.** Same SonarQube server and version (Community Build 26.11), same profile ("Sonar way core"); its new-code period starts at the v1.0 analysis of `1aa5be5`. Same lizard (1.26.1, `backend/src/main/java` only). Parameterized invocations are counted in the surefire reports, as before: run again on `9526955`, the same method gives the provisional 150 in 32 methods, and lizard gives the provisional 669 in 395 methods.

### 9.1 Metrics of §1 (brief §10)

| Metric | v1.0.0 | v1.1.0 (`main` at `fcf3c69`) | Interpretation |
|---|---|---|---|
| Tests | backend 362 (JUnit, 0 failures); frontend 63 (Vitest) | backend **761**, 0 failures, 0 skipped (76 test classes); frontend **159** in 27 files | The backend tests doubled (427 on 10 Dec): every v1.1 feature came with unit, API and MySQL integration tests (Testcontainers), and 0 skipped means the integration tests did run. |
| Line coverage | JaCoCo 92.5 % (1494 of 1616); SonarQube 92.6 % | JaCoCo **95.6 %** (2935 of 3071); SonarQube 95.6 % | Up 3.1 points while the number of lines almost doubled: the new code (accounts, access rules, formations, import) is better covered than the v1.0 average. Weakest files: `Enrolment` (23 lines and branches of new code not covered), `GroupingContextService` (19) and `TrajectoryApiService` (13). |
| Branch coverage | **81.0 %** (485 of 599) | JaCoCo **84.6 %** (914 of 1081) | Up 3.6 points; still about 11 points below lines, for the same reason as in v1.0: validation and error branches that no test takes. |
| Coverage (SonarQube, lines and conditions together) | **89.4 %** ((1493 + 485) / (1613 + 599)) | **92.7 %** ((2934 + 914) / (3068 + 1081)) | The measure that the Sonar way gate uses, up 3.3 points. |
| Cyclomatic complexity (lizard) | **589** in total; average **1.7** per method (341 methods); highest `Student::validateFields` 12; no method above 15 | **1146** in total; average **1.7** per method (679 methods); highest `AccessRules::allows` and `Student::validateFields`, 12; **no method above 15**; 3 above 10 | The total almost doubled (669 in 395 methods on 10 Dec), but only because there is twice as much code: v1.1 added 3901 lines in 111 files after 10 Dec, mostly grouping (formations, settings, peer review: +184), academic (trajectory API: +99), the new `imports` feature (+86) and profile (quizzes: +46). The average per method stayed at 1.7 and the highest at 12, so the new methods are as small as the old ones. |
| Duplicated lines | **0.0 %** (0 blocks) | **0.0 %** (0 blocks); 0.0 % on new code | Nothing to refactor. |
| Issues and ratings | **0 issues**; maintainability, reliability and security **A**; 0 security hotspots; quality gate passed | **1 issue**: `java:S6437`, Blocker, security (a BCrypt hash written in `AuthService`); maintainability **A**, reliability **A**, security **E**; 0 security hotspots; **quality gate failed** ("0 new issues"; coverage on new code 93.9 % and duplication on new code 0.0 % pass). **After #264** (`7a78178`, tag `v1.1.0`): **0 issues**, maintainability, reliability and security **A**, 0 security hotspots, **quality gate passed**; `java:S6437` closed as fixed | The only regression of v1.1, and the reason the gate failed. The hash belongs to a defence of ADR-0005 (an unknown e-mail is checked against it, so the response time does not reveal which accounts exist), not to an account, but a password hash committed to the repository is what S6437 is about. Fixed in the code by #264 instead of being marked as a false positive: §9.3 and [improvement 3](improvements.md). |
| Team-selected metric: reviewed PRs | **76 of 76** (100 %), every PR merged before #195; median first review 20.7 h; reviews that found a problem 9 (12 %); 23 PRs > 400 lines | **48 of 48** (100 %) merged in v1.1 (7 Dec to #239, 12 Dec 17:28); median first review **2.1 h**; reviews that found a problem **13 (27 %)**; median size **365** lines; **22 PRs > 400 lines** | Reviews were much faster (2.1 h against 18.8 h in Sprint 3) and found more problems (27 % against 22 %). They also corrected each other: in #230 a review asked to rename `V15` to `V17`, and a second look showed that `V15` was already in `main`, so the migration would have run twice. The size got worse: the median rose from 262 to 365 lines and 22 of 48 PRs passed 400 lines, despite stacked PRs (#197–#199, #253/#256/#257). The deadline pushed whole features into one PR (#219, 869 lines; #230, 1150 lines). |

The team metric counts again with `scripts/pr-review-metric.py` on 12 Dec, 17:35. Sprint 3 now has 37 PRs instead of 36 because it also counts #195, as §9.5 explains. The release pull requests of #187, #188 and #264, merged later the same day, are not in the count.

### 9.2 Checks added in v1.1

| Metric | v1.0.0 | v1.1.0 (`fcf3c69`) | Interpretation |
|---|---|---|---|
| Mutation score (PIT, `grouping.domain`) | **82 %** (283 of 345 mutants killed; test strength 90 %) | **86 %** (380 of 441; test strength 94 %) | Kept at the level of #215 (86 % on 10 Dec) while the mutated code grew from 345 to 441 mutants (formations, settings and peer review in the grouping domain). 25 mutants survive (19 on 10 Dec) and 36 have no coverage (30): the new ones are in the new domain classes. See [mutation-testing.md](mutation-testing.md). |
| Architecture rules (ArchUnit) | none | **4 rules**, all pass; 2 of them frozen (#212, #213) | No new kind of violation. The frozen cycle `academic` ↔ `student` (#213) now has more lines (the trajectory API of #230 also reads students), refrozen in #230 and #239. It is still one cycle with the same cause. |
| Parameterized test cases (backend) | **128** invocations in 26 `@ParameterizedTest` methods | **349** invocations in 57 methods | +199 since 10 Dec (150 in 32): the access rules table (`AccessRulesTest`, +88 rows, one per role, method and path), the CSV import (`StudentImportValidatorTest` +46, `StudentCsvTest` +24, the API +9), the group sizes (+15) and smaller tables in accounts, sign-in, peer review and scoring. These are the partitions and boundary values of each rule, written as tables. |
| Coverage of new code (CI gate, ≥ 80 %) | none | **93.9 %** (1869 of 1990 lines and branches new since `v1.0.0`); passed | 0.2 points below the 94.1 % of 10 Dec, measured then on 256 lines and branches and now on 1990. Still well above the minimum. |
| Accessibility (axe) | none | axe in 3 test files: the app shell on 5 pages and with the menu open, every base component, and the import page; 0 violations | The import page is the only page of F2–F4 with its own axe test. The other new pages are covered only by the shell test. |
| `npm audit` | **2** high (`vite`, `undici`; development only) | **0** vulnerabilities (also 0 with `--omit=dev`) | Closed by #217. Dependabot keeps it there: its five PRs (#243, #244, #246–#248) are left until after the release. |

### 9.3 Improvement 3: the hard-coded hash found by SonarQube (#264)

The analysis of `fcf3c69` found one issue, `java:S6437` (Blocker, security), on `AuthService.java:54`. It also gave the security rating E and made the quality gate fail. #264 makes the hash at startup, from a `SecureRandom` value, with the application's `PasswordEncoder`, so the behaviour of ADR-0005 does not change. It is written as problem, evidence, modification and verification in [improvements.md](improvements.md), improvement 3.

| | Before (`fcf3c69`, 12 Dec) | After #264 (`7a78178`, tag `v1.1.0`, 13 Dec) |
|---|---|---|
| Issues | 1 (`java:S6437`, Blocker) | **0**; `java:S6437` closed as fixed by the analysis |
| Security rating | E | **A** (maintainability and reliability stay A) |
| Quality gate (Sonar way) | failed (0 new issues) | **passed**: 0 new issues, coverage on new code 93.9 % (≥ 80 %), duplication on new code 0.0 % (≤ 3 %) |
| Coverage (SonarQube, lines and conditions) | 92.7 % | **92.8 %** |
| Line / branch coverage (JaCoCo) | 95.6 % (2935 of 3071) / 84.6 % (914 of 1081) | **95.6 % (2940 of 3076) / 84.6 % (914 of 1081)** |
| Backend tests | 761, 0 failures | **762**, 0 failures, 0 skipped (the new test of #264) |

The fix removed the only issue without lowering any other value: the gate went from failed to passed and security from E to A, and every line of `AuthService` is covered (40 of 40).

| Before: quality gate failed (`fcf3c69`) | After: quality gate passed (`7a78178`) |
|---|---|
| ![SonarQube summary of fcf3c69, new code: quality gate failed on 1 new issue](sonarqube-v1.1-fcf3c69.png) | ![SonarQube summary of 7a78178, new code: quality gate passed](sonarqube-v1.1-7a78178.png) |

### 9.4 Known limitations

- **SonarQube runs only on our machines** (§7 of [sonarqube.md](sonarqube.md)). CI checks coverage on new code, but not the other two conditions of the gate. The issue of §9.3 therefore reached `main` on 9 Dec (#198) and was found only by this analysis.
- **CI does not run the Playwright tests** (#190, #221). They run by hand against a local backend, with the frontend stopped first, because Playwright starts its own Vite.
- **PIT mutates only `grouping.domain`.** The score says nothing about the access rules or the import, which are covered by tables of cases (§9.2) instead.
- **axe in jsdom does not check colour contrast**, and the other new pages have no axe test of their own ([accessibility.md](accessibility.md)).
- **Mixed languages:** the explanations of groups and profiles are generated in English in the backend, and some error messages of the API (409 and 422 on the formation board and in peer review) appear in English in a Portuguese interface.
- **Demo data:** the five group explanations of the demo context are the same. It was already so in v1.0 (score 49.0); a move shows the difference (49.0 → 46.6).
- **Not in v1.1.0:** the trajectory page (#238). Enrolments and attempts have their rules (#224) and their API (#230), with tests, but no page.

### 9.5 How the values were measured

On `main` at `fcf3c69`, with Docker running (`DOCKER_HOST` set for OrbStack):

1. `cd backend && ./mvnw clean verify`: tests, JaCoCo (`target/site/jacoco/jacoco.xml`), parameterized invocations from `target/surefire-reports`.
2. `./mvnw -P mutation verify`: PIT (`target/pit-reports/mutations.xml`).
3. `python3 scripts/new-code-gate.py --base v1.0.0 --minimum 80`: the coverage of new code.
4. `./mvnw org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.host.url=<server> -Dsonar.qualitygate.wait=true`, with the token in `SONAR_TOKEN` ([sonarqube.md §3](sonarqube.md)): tests, coverage, duplication, issues, ratings and the gate.
5. `lizard backend/src/main/java` (lizard 1.26.1, in its own virtual environment).
6. `cd frontend && npm ci && npm test && npm audit` (and `npm audit --omit=dev`).
7. `python3 scripts/pr-review-metric.py`: period "v1.1", merges from 7 Dec to 12 Dec, 23:59. When the script runs again, Sprint 3 also counts #195 (merged on 5 Dec), so the v1.0 total becomes 77; the 76 of §7 are the PRs merged before #195.

The JaCoCo report of this build is attached to the GitHub release `v1.1.0` (`jacoco-report-v1.1.0.zip`); its summary page: [jacoco-v1.1-fcf3c69.png](jacoco-v1.1-fcf3c69.png).
