# UC-12 — Create a grouping context

**Objective:** Define an activity and assign the participating students so the system can form balanced teams of 4–5 members.
**Primary actor(s):** Teacher
**Capability area:** Grouping context
**Target sprint:** 3
**Preconditions:** Students are registered in the system.
**Postconditions:** A `GroupingContext` is stored with its eligible participants (`grouping_participant`).

## Main success scenario
1. Teacher opens the Grouping section and creates a new context (`POST /api/grouping-contexts`) entering `name` and optional `description`.
2. Teacher selects the participating students (`GET /api/students`) and saves the participant list (`PUT /api/grouping-contexts/{id}/participants`).
3. System validates that all student IDs exist and saves the grouping context.

## Alternative / exceptional flows
- **1a.** `name` is blank → rejected with HTTP 400 (`ApiError`).
- **2a.** A selected student ID does not exist → rejected with HTTP 404 (`ApiError`).
- **2b.** Teacher updates the participant list later (`PUT /api/grouping-contexts/{id}/participants`) → context updates immediately so a new generation can be triggered at any time (ADR-0004).

## Business rules / constraints
- **BR-12-1:** Group size is fixed to `4` or `5` students per team (`R11`, ADR-0004).
- **BR-12-2:** A grouping context has no lifecycle states (`DRAFT` / `READY` / `FORMED`); contexts with fewer than `4` participants can be saved and populated later, while validation of the minimum `4` participants happens on generation (`UC-14`, ADR-0004).

## Domain concepts revealed
- `GroupingContext`, `Student`
