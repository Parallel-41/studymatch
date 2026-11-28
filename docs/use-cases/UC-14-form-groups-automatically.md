# UC-14 — Form groups automatically

**Objective:** Partition all context participants into balanced groups of 4–5 students while satisfying all teacher constraints.  
**Primary actor(s):** Teacher (System executes)  
**Capability area:** Grouping context  
**Target sprint:** 3  
**Preconditions:** A `GroupingContext` exists with at least 4 participants.  
**Postconditions:** A `GroupGeneration` with its resulting `Group` and `GroupMembership` records is stored and returned.  

## Main success scenario
1. Teacher triggers automatic group formation on a context (`POST /api/grouping-contexts/{id}/generations`), optionally passing a `seed` for reproducibility.
2. System computes each participant's current competency profile on demand (`UC-08`).
3. System plans valid group sizes of `4` or `5` (`GroupSizePlanner`) and partitions participants (`GroupMatcher`) to maximize competency coverage and balance while enforcing all `TOGETHER` and `APART` constraints (`R12`, `R13`).
4. System persists the `GroupGeneration` (`generatedAt`, `seed`, `score`, and optional `warning`) together with each `Group` and `GroupMembership` explanation, and displays the teams.

## Alternative / exceptional flows
- **3a.** Participant count cannot be partitioned into groups of `4–5` (e.g., `6` or `7` students) or constraints conflict → rejected with HTTP 422 / 409 (`ApiError`) explaining why formation is impossible.
- **2a.** Some participants are in cold start (`level: null`) → system distributes cold-start students evenly across teams and attaches a warning if needed.
- **4a.** Teacher runs generation again → a new `GroupGeneration` is appended to the context history (`GET /api/grouping-contexts/{id}/generations`).

## Business rules / constraints
- **BR-14-1:** Every participant belongs to exactly one group per generation, and every group has `4` or `5` members (`R12`, ADR-0004).
- **BR-14-2:** All `TOGETHER` and `APART` constraints are enforced as hard rules (`R13`).

## Domain concepts revealed
- `GroupGeneration`, `Group`, `GroupMembership`, `GroupingContext`, `GroupingConstraint`, `StudentProfile`
