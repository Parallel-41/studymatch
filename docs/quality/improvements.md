# Quality improvements (brief §11)

The brief asks for at least two improvements found through the quality analysis, at least one on source-code design or maintainability, each written as **Problem → Evidence → Modification → Verification**.

| # | Improvement | Kind | Issue | Pull request | Status |
|---|---|---|---|---|---|
| 1 | Split `ConstraintSet.of` and fix two reliability issues | Maintainability / design | #126 | #161 | Merged 2 Dec; final analysis 3 Dec |
| 2 | Tests for `AcademicHistoryApiService` | Test coverage | #127 | #170 | Merged 3 Dec |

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

*To be written by Hugo with #170, in the same Problem → Evidence → Modification → Verification form.*

Baseline for reference (29 Nov): `AcademicHistoryApiService.java` had **9.8 %** coverage (41 of 47 lines uncovered), the lowest of the backend; `academic.application` package 48.2 %. Final analysis (3 Dec, `1aa5be5`): **100 %** of lines and branches; `academic.application` 91.9 %.
