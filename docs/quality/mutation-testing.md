# Mutation testing of the matching domain (#209)

Line coverage shows which code the tests run, not whether they would notice a wrong result. PIT changes the compiled code in small ways (a *mutant*: `>` becomes `>=`, a call is removed, a return value is replaced) and runs the tests again. If a test fails, the mutant is *killed*; if every test still passes, it *survived*. A surviving mutant shows either a missing test or a change that does not alter the behaviour (an *equivalent* mutant).

This replaces the PIT part of #190; #190 keeps the end-to-end tests.

## How to run it

PIT is not part of the normal build. It runs only on demand:

```bash
cd backend
./mvnw -P mutation verify                              # normal build, then PIT
./mvnw test-compile org.pitest:pitest-maven:mutationCoverage   # PIT only (about 1 minute)
```

The report is written to `backend/target/pit-reports/index.html` (and `mutations.xml`).

| Setting | Value | Why |
|---|---|---|
| Plugin | `pitest-maven` 1.30.2 + `pitest-junit5-plugin` 1.2.3 | JUnit 5 tests |
| Mutated classes | `pt.upt.studymatch.grouping.domain.*` | The matching algorithm (ADR-0004) and its value objects |
| Tests run | `pt.upt.studymatch.grouping.domain.*` | Plain unit tests: fast, no Spring context and no Docker per mutant |
| Mutators | PIT defaults | The standard set, so the score can be compared with other projects |

## Result

| | Before (`main`, 75f491a) | After (this PR) |
|---|---|---|
| Mutants | 345 | 345 |
| Killed (including 6 timed out and 1 memory error) | 283 | 296 |
| **Mutation score** (killed / all) | **82 %** | **86 %** |
| Survived | 32 | 19 |
| No coverage | 30 | 30 |
| Test strength (killed / covered) | 90 % | 94 % |
| Line coverage of the mutated classes | 85 % | 86 % |

## Surviving mutants before: what they showed

### Missing tests (13 mutants, now killed)

| Class, line | Mutant | What was not tested | New test |
|---|---|---|---|
| `MatchingCandidate` 27 (×2) | `< 0` → `<= 0`, `> 100` → `>= 100` | The bounds 0 and 100 of the scale are valid | `MatchingCandidateTest.acceptsTheBoundariesOfTheScale` |
| `ConstraintSet` 84 (×2) | sort of the blocks removed / comparator returns 0 | `blocks()` promises the order of the smallest student id | `ConstraintSetTest.blocksAreOrderedByTheirSmallestStudentId` |
| `ConstraintSet` 53 | `replaceAll(Set::copyOf)` removed | The apart partners cannot be changed by a caller | `ConstraintSetTest.apartPartnersCannotBeChangedFromOutside` |
| `GroupExplainer` 149, 152 | `>` → `>=`, `<` → `<=` | With a tie, the text names the first area in the scorer's order | `GroupExplainerTest.aTieNamesTheFirstAreaInTheScorerOrder` |
| `GroupMatcher` 221 | `best + MIN_GAIN` → `best - MIN_GAIN` | A swap with the same score is not an improvement | `GroupMatcherLocalSearchTest.stopsAfterOnePassWhenNoSwapRaisesTheScore` |
| `GroupMatcher` 184 | first scores not computed | The search starts from the real score of the seeding | same test |
| `GroupMatcher` 165 | undo of a failed placement removed | Backtracking when the first placement leaves no group for an apart student | `GroupMatcherConstraintsTest.backtracksWhenTheFirstPlacementOfABlock…` |
| `GroupMatcher` 145 | step counter `++` → `--` | The search gives up after `MAX_PLACEMENT_STEPS` | `GroupMatcherConstraintsTest.givesUpAfterTheStepLimitInsteadOfSearchingForever` |
| `GroupMatcher` 256, 260 | apart check of a swap negated / always false | A swap never puts a student next to a partner who stays, and is still allowed when the partner leaves | `swapsKeepAStudentAwayFromAnApartPartnerWhoStays`, `aStudentWithAnApartRuleIsStillSwappedWhenThePartnerLeaves` |

No mutant showed a wrong result in production code, so no bug issue was needed.

### Equivalent mutants (18 still survive)

| Class, line | Mutant | Why it is equivalent |
|---|---|---|
| `GroupScorer` 94 (×2) | `(v - m)(v - m)` → `(v + m)(v - m)` | Σ(v + m)(v − m) = Σv² − n·m² = Σ(v − m)², because Σv = n·m. Same standard deviation up to rounding. |
| `GroupMatcher` 264 (×2) | `ids` returns empty lists | Used only by the final safety check, which can fail only if the matcher itself has a bug. |
| `GroupMatcher` 191 | `i < count` → `i <= count` | For `i = count` the inner loop starts at `count + 1` and adds nothing. |
| `GroupMatcher` 199 | `passes < 50` → `<= 50` | Needs a search that still raises the score by more than 10⁻⁹ after 50 passes, which only an input built for it would do. |
| `GroupMatcher` 221 | `>` → `>=` | Needs a swap that gains exactly `MIN_GAIN` (10⁻⁹). |
| `GroupMatcher` 145 | `> MAX_PLACEMENT_STEPS` → `>=` | Gives up one step earlier, with the same exception and message. |
| `GroupMatcher` 101, 130, 202 | a `shuffle` removed | The shuffles only break ties from the seed. Without one of them the groups are still valid and still the same for the same seed; the others still make the seeds differ. |
| `GroupMatcher` 131, 132, 154 (×7) | a sort removed or its comparator returns 0 / `+` for `-` | Heuristic orders that make the backtracking find a placement sooner. The search tries every placement, so the result is still valid; only the step count changes. |

These are not killed on purpose. A test that pins the exact groups for one seed would kill the order mutants, but it would also fail on every harmless change of the heuristics.

### Outside the tests that PIT runs (1 survived + 30 no coverage)

`GroupingContext.getCourseUnit` and the getters and constructors of the JPA entities `GroupGeneration`, `StudentGroup`, `GroupMember`, `AreaSnapshot` and `GroupingConstraint` are not run by the domain unit tests. They are checked by the application, API and repository integration tests, which PIT does not run because each mutant would need a Spring context and MySQL in Docker.
