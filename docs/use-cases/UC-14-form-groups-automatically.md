# UC-14 — Form groups automatically

**Objective:** Partition all context participants into balanced groups of 4–5 students while satisfying all teacher constraints.
**Primary actor(s):** Teacher (System executes)
**Capability area:** Grouping context
**Target sprint:** 3
**Preconditions:** A `GroupingContext` exists with at least `4` participants.
**Postconditions:** A `GroupGeneration` with its resulting `Group` and `GroupMembership` records is stored and returned.

## Main success scenario
1. Teacher triggers automatic group formation on a context (`POST /api/grouping-contexts/{id}/generations`), optionally passing a `seed` for reproducibility.
2. System computes each participant's current competency profile on demand (`UC-08`).
3. System plans group sizes (`GroupSizePlanner`) targeting `4` or `5` members per team and partitions participants (`GroupMatcher`) to maximize competency coverage and balance while enforcing all `TOGETHER` and `APART` constraints (`R12`, `R13`).
4. System persists the `GroupGeneration` (`generatedAt`, `seed`, `score`, and optional `warning`) together with each `Group` and `GroupMembership` explanation, and displays the teams.

## Alternative / exceptional flows
- **3a.** Context has fewer than `4` participants (`0–3` students) or constraints cannot all be satisfied → rejected with HTTP `422` (`ApiError`) explaining why formation is impossible (`R13`).
- **3b.** Participant count is `6`, `7`, or `11` (cannot be split strictly into `4–5` without a remainder group) → system forms the closest valid partition and attaches a `warning` on the `GroupGeneration` (ADR-0004).
- **2a.** Some participants are in cold start (`level: null`, `R9`) → system distributes cold-start students evenly across teams.
- **4a.** Teacher runs generation again → a new `GroupGeneration` is appended to the context history (`GET /api/grouping-contexts/{id}/generations`).
- **4b.** Manual group adjustments after generation → deferred as future work out of `v1.0.0` (ADR-0004).

## Business rules / constraints
- **BR-14-1:** Every participant belongs to exactly one group per generation, targeting `4` or `5` members per group (`R12`, ADR-0004).
- **BR-14-2:** All `TOGETHER` and `APART` constraints are enforced as hard rules (`R13`).

## Domain concepts revealed
- `GroupGeneration`, `Group`, `GroupMembership`, `GroupingContext`, `GroupingConstraint`, `StudentProfile`
