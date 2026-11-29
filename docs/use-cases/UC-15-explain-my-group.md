# UC-15 — Explain my group

**Objective:** Help students and teachers understand why a group was formed and each member's competency contribution.
**Primary actor(s):** Student, Teacher
**Capability area:** Grouping context
**Target sprint:** 3
**Preconditions:** At least one `GroupGeneration` exists for the grouping context.
**Postconditions:** Group composition, score, and per-member explanations are displayed.

## Main success scenario
1. User opens a generated group (`GET /api/grouping-contexts/{id}/generations/{generationId}`).
2. System displays each group's `number`, `name`, `score`, and member list.
3. For each member (`GroupMembership`), system displays their `explanation` summarizing their strongest competency areas, complementary strengths within the team, and whether cold-start data was used.

## Alternative / exceptional flows
- **3a.** Member has no academic evidence (`level: null` in all areas, `R9`) → explanation explicitly states that the member is in cold start and was balanced across teams accordingly.

## Business rules / constraints
- **BR-15-1:** A saved `GroupGeneration` is immutable once created (`R14`, ADR-0004); explanations reflect the exact competency levels and constraints evaluated during that generation snapshot.

## Domain concepts revealed
- `GroupGeneration`, `Group`, `GroupMembership`, `StudentProfile`
