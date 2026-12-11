# Quality improvements (brief §11)

The brief asks for at least two improvements found through the quality analysis, at least one on source-code design or maintainability, each written as **Problem → Evidence → Modification → Verification**.

| # | Improvement | Kind | Issue | Pull request | Status |
|---|---|---|---|---|---|
| 1 | Split `ConstraintSet.of` and fix two reliability issues | Maintainability / design | #126 | #161 | Merged 2 Dec; final analysis 3 Dec |
| 2 | Tests for `AcademicHistoryApiService` | Test coverage | #127 | #170 (Hugo) | Merged 3 Dec; final analysis 3 Dec |

---

## Improvement 1 — `ConstraintSet.of` and the `Optional` null-checks (#126)

### Problem

`ConstraintSet.of` (grouping domain, #115) turns the teacher's constraints into the rules the matcher uses. It did three different jobs in one 53-line method:

1. check that every student of every constraint is a participant;
2. merge the *together* constraints that share a student into blocks (union-find) and reject blocks larger than a group;
3. turn each *apart* constraint into pairs and reject a pair that is also *together*.

Every new rule (for example a limit on the number of constraints) would have had to be added in the middle of nested loops, and a reader had to keep all three jobs in mind to change any of them.

In the same area, `GroupPlan` and `GroupAssignment` accepted a `null` `Optional<String> warning` and silently turned it into `Optional.empty()`. An `Optional` that can itself be `null` hides mistakes instead of failing at the place where they happen.

### Evidence (before)

Baseline analysis on 29 Nov 2026, `main` at `28257e8` with the SonarQube setup of #124, 298 tests passing:

| Measure | Tool | Value |
|---|---|---|
| Cyclomatic complexity of `ConstraintSet.of` | lizard | **17** (53 lines) — the only method of the backend above 15 |
| Methods with cyclomatic complexity > 15 | lizard | **1** |
| Cognitive complexity of `ConstraintSet.java` | SonarQube | **52** (2nd file of the backend, after `GroupMatcher` with 58) |
| Reliability issues | SonarQube | **2** × `java:S2789` (MAJOR) in `GroupPlan.java:17` and `GroupAssignment.java:17`: "Ensure this Optional could never be null and remove this null-check" |
| Reliability rating | SonarQube | **C** |

### Modification

PR #161 (reviewed by Diego, merged 2 Dec, commit `55ee4ca`). No change in behaviour:

- **Extract Method** on `ConstraintSet.of`, one private method per job, so `of` only reads as the sequence of steps:
  - `requireParticipants` — every student must be a participant;
  - `linkTogether` — union-find over the *together* constraints;
  - `blocksOf` — one block per root, rejects a block larger than a group;
  - `addApartPairs` — records the *apart* pairs, rejects a pair that is also *together*;
  - helpers `sameBlock` and `ofType`.
  The order of the checks and every exception message stayed the same, so the API answers (400/422) did not change.
- `GroupPlan` and `GroupAssignment` now require a non-null `Optional` (`Objects.requireNonNull(warning, ...)`). Every caller already passed an `Optional`; a `null` is now a programming error that fails at once.
- Two new tests: `GroupSizePlannerTest.aPlanNeedsAnOptionalWarningNeverNull` and `GroupMatcherTest.anAssignmentNeedsAnOptionalWarningNeverNull`.

### Verification (after)

| Measure | Before | After | How it was checked |
|---|---|---|---|
| Cyclomatic complexity of `ConstraintSet.of` | 17 | **2** | lizard on `main` at `6a2c013` |
| Largest extracted method | — | **6** (`addApartPairs`) | lizard |
| Methods with cyclomatic complexity > 15 | 1 | **0** (still 0 on `1aa5be5`; highest `Student::validateFields`, 12) | lizard |
| JUnit | 298 tests, 0 failures | **300 tests, 0 failures** (+2 new) | `./mvnw clean verify` on the PR branch and in CI |
| Constraint behaviour | — | unchanged: `ConstraintSetTest` and `GroupMatcherConstraintsTest` pass without changes | JUnit |
| Cognitive complexity of `ConstraintSet.java` | 52 | **44** | SonarQube, final analysis of `main` at `1aa5be5` (3 Dec) |
| Reliability issues | 2 (rating C) | **0 (rating A)**; 0 issues of any kind in the project | SonarQube, `1aa5be5` |
| Postman (25 requests, 56 assertions) | 0 failures on `4f8f8bc` | **0 failures** on `1aa5be5`, clean database | Newman (#119) |

**Conclusion:** the method that concentrated the constraint rules is now a short sequence of named steps, each small enough to read and test on its own; the two reliability issues found by SonarQube are removed and reliability went from C to A. The cognitive complexity of the file fell from 52 to 44; what remains is `isSatisfiedBy` (CCN 8), which checks a finished assignment and is covered by the constraint tests. The existing tests passing unchanged is the evidence that the behaviour did not change.

---

## Improvement 2 — test coverage of `AcademicHistoryApiService` (#127)

The tests are Hugo's (PR #170, reviewed by Erzhan, merged 3 Dec, commit `5d63950`).

### Problem

`AcademicHistoryApiService` serves the academic history API: it reads the history of a student (`history`), records a new grade attempt (`addAttempt`) and lists the course units (`courseUnits`). The history it returns is the input of the profile calculator, so a mistake here changes the competency profile and, through it, the groups.

The service had no unit tests of its own. Its validation rules (the student and the course unit must exist, the academic year must have the format `YYYY/YY` and span two consecutive years, the same season cannot be recorded twice) and the way it groups and sorts the history were only reached indirectly, if at all. A change in any of these rules could break the profile without a failing test.

### Evidence (before)

Baseline analysis on 29 Nov 2026, `main` at `28257e8`, JaCoCo imported by SonarQube:

| Measure | Tool | Value |
|---|---|---|
| Coverage of `AcademicHistoryApiService.java` (SonarQube Coverage: lines and conditions) | JaCoCo / SonarQube | **9.8 %**, the lowest of the backend: lines 12.8 % (41 of 47 uncovered), conditions 0 of 14 covered |
| Coverage of the `academic.application` package | JaCoCo / SonarQube | **48.2 %** (lines 50.5 %) |
| Unit tests for the service | — | **none** (no `AcademicHistoryApiServiceTest`) |

### Modification

PR #170 adds `AcademicHistoryApiServiceTest` (266 lines, Mockito for the three repositories). Production code was not changed, because the PR came after the code freeze. The tests use equivalence partitions and boundary values for the validation rules:

- `history`: unknown student rejected; a student with no enrolments gets an empty list of years; years in descending order, semesters and course-unit codes in ascending order, with the best passing grade of each unit.
- `addAttempt`: unknown student and unknown course-unit code rejected; malformed academic years rejected (`@ParameterizedTest`, including `null` and empty, `2024`, `24/25`, `2024-25`, `abcd/ef`); years that are not consecutive rejected (`2024/24`, `2024/26`, `1999/01`); a new enrolment created when none exists; a second season added to an existing enrolment; the same season twice rejected.
- `courseUnits`: every unit returned, sorted by code.

11 test methods, 18 test cases.

### Verification (after)

| Measure | Before | After | How it was checked |
|---|---|---|---|
| Coverage of `AcademicHistoryApiService.java` | 9.8 % (lines 12.8 %: 41 of 47 uncovered) | **100 %** (all 47 lines and 14 conditions) | SonarQube, final analysis of `main` at `1aa5be5` (3 Dec) |
| Branch coverage of `AcademicHistoryApiService.java` | 0 % (0 of 14 conditions) | **100 %** | SonarQube, `1aa5be5` |
| Coverage of `academic.application` | 48.2 % (lines 50.5 %) | **87.2 %** (lines 91.9 %) | SonarQube, `1aa5be5` |
| JUnit | — | 18 test cases of `AcademicHistoryApiServiceTest`, 0 failures; full suite 362 tests, 0 failures | `./mvnw clean verify` on `1aa5be5` |
| Behaviour | — | unchanged: no production code changed; Postman 25 requests, 56 assertions, 0 failures | Newman (#119) on `1aa5be5`, clean database |

**Conclusion:** the service that feeds the academic history to the profile went from the least covered class of the backend to full line and branch coverage, and every validation rule now has a test that fails if the rule changes. The overall line coverage of the backend went from 86.9 % to 92.6 %, with this PR as one of the main contributions.
