# Quality Improvements

**Status:** Draft

**Part of:** [Issue #126](https://github.com/Parallel-41/studymatch/issues/126)

**Linked from:** [Quality summary PR #163](https://github.com/Parallel-41/studymatch/pull/163)

This document records the problem, evidence, modification, and verification for each quality improvement. Final SonarQube and Newman results below remain pending until they are rerun against `main` after [PR #165](https://github.com/Parallel-41/studymatch/pull/165).

## Improvement 1: ConstraintSet Complexity and Reliability

### Problem

`ConstraintSet.of` was overly complex, and SonarQube reported two reliability issues under rule `java:S2789`.

### Evidence

The 29 November baseline, measured with Lizard and SonarQube, showed:

| Measure | Before | After the fix, measured at `6a2c013` |
| --- | ---: | ---: |
| Cyclomatic complexity of `ConstraintSet.of` | 17 | 2 |
| Largest extracted method cyclomatic complexity | - | 6 |
| Methods with cyclomatic complexity above 15 | 1 | 0 |
| SonarQube `java:S2789` reliability issues | 2 | Fixed in [PR #161](https://github.com/Parallel-41/studymatch/pull/161); final rating pending |

### Modification

[PR #161](https://github.com/Parallel-41/studymatch/pull/161) split `ConstraintSet.of` into smaller methods and fixed the two `java:S2789` reliability issues.

### Verification

At commit `6a2c013`, the measured cyclomatic complexity decreased from 17 to 2, the largest extracted method measured 6, and the number of methods above 15 decreased from 1 to 0. The test suite reported 300 tests with 0 failures.

The following checks are pending on final `main` after PR #165 and must be completed before this document leaves draft:

| Check | Result |
| --- | --- |
| Cognitive complexity of `ConstraintSet.java` (SonarQube) | Pending final analysis |
| Reliability rating after the fix (SonarQube) | Pending final analysis |
| Newman re-run against final `main` | Pending final analysis |

## Improvement 2: AcademicHistoryApiService Test Coverage

Related work: [Issue #127](https://github.com/Parallel-41/studymatch/issues/127), [PR #170](https://github.com/Parallel-41/studymatch/pull/170) (Hugo).

| Item | Details |
| --- | --- |
| Problem | Hugo to complete. |
| Evidence / baseline value | Hugo to add the baseline value. |
| Modification | Unit tests for `AcademicHistoryApiService` were added in PR #170. |
| Verification / result | Hugo to complete. |