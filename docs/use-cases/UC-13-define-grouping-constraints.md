# UC-13 — Define grouping constraints

**Objective:** Specify pairs or sets of students that must be placed in the same group or separated across different groups.
**Primary actor(s):** Teacher
**Capability area:** Grouping context
**Target sprint:** 3
**Preconditions:** A `GroupingContext` exists with participating students.
**Postconditions:** `GroupingConstraint` rules (`TOGETHER` or `APART`) are stored for the context.

## Main success scenario
1. Teacher opens an existing grouping context.
2. Teacher creates a constraint (`POST /api/grouping-contexts/{id}/constraints`) selecting type `TOGETHER` or `APART` and choosing `2` or more participants from the context.
3. System validates that all selected students belong to the context and do not create a contradiction.
4. System saves the constraint and displays the active rules (`GET /api/grouping-contexts/{id}/constraints`).

## Alternative / exceptional flows
- **3a.** Selected student is not a participant in the grouping context → rejected with HTTP 400 (`ApiError`).
- **3b.** Constraint contradicts an existing rule (e.g., same pair marked both `TOGETHER` and `APART`, or a `TOGETHER` set exceeding `5` students) → rejected with HTTP 400 / 409 (`ApiError`).

## Business rules / constraints
- **BR-13-1:** Only `TOGETHER` and `APART` constraints are supported in `v1.0.0`; `required competency` constraints are deferred (`R13`, ADR-0004).
- **BR-13-2:** Grouping constraints are hard rules that must always be respected by automatic group formation (`R13`).

## Domain concepts revealed
- `GroupingContext`, `GroupingConstraint`, `TogetherConstraint`, `ApartConstraint`, `Student`
