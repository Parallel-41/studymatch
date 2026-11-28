# UC-12 — Create a grouping context

**Objective:** Define an activity and select the participating students so the system can form balanced teams of 4–5 members.  
**Primary actor(s):** Teacher  
**Capability area:** Grouping context  
**Target sprint:** 3  
**Preconditions:** Students are registered in the system.  
**Postconditions:** A `GroupingContext` is stored with its eligible participants (`grouping_participant`).  

## Main success scenario
1. Teacher opens the Grouping section and starts a new context (`POST /api/grouping-contexts`).
2. Teacher enters the context `name`, optional `description`, and optional `courseUnitId`.
3. Teacher selects the participating students (`GET /api/students`) and assigns them to the context (`POST /api/grouping-contexts/{id}/participants`).
4. System validates the input and saves the grouping context.

## Alternative / exceptional flows
- **2a.** `name` is blank or `courseUnitId` does not exist → rejected with HTTP 400 / 404 (`ApiError`).
- **3a.** Fewer than `4` participants are assigned or a student ID is invalid/duplicated → rejected with HTTP 400 (`ApiError`).
- **3b.** Teacher adds or removes participants later → context updates immediately so a new generation can be triggered at any time (ADR-0004).

## Business rules / constraints
- **BR-12-1:** Group size is fixed to `4` or `5` students per team (`R11`, ADR-0004).
- **BR-12-2:** A grouping context has no lifecycle states (`DRAFT` / `READY` / `FORMED`); groups can be generated or regenerated at any time once at least `4` participants are present (ADR-0004).

## Domain concepts revealed
- `GroupingContext`, `Student`, `CourseUnit`
