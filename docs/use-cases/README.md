# Use-Case Model

## Primary Actors
- **Student:** Consults their academic trajectory, competency profile, group explanations and completes the cold-start self-assessment.
- **Teacher:** Manages course unit competency weights, defines grouping contexts and constraints, and runs automatic group formation.
- **Admin:** Imports academic data in bulk, manages student records, assessment attempts and the competency catalogue.
- **System:** Computes and refreshes student competency profiles, confidence levels and group formations automatically.

## Index

One file per use case (`UC-XX-short-name.md`) using `UC-00-template.md`.

| ID | Name | Primary actor | Capability area | Target sprint |
|---|---|---|---|---|
| [UC-01](UC-01-import-academic-data.md) | Import academic data from CSV | Admin | Identity / Academic trajectory | Deferred |
| [UC-02](UC-02-create-update-student.md) | Create and update a student record | Admin | Identity | 2 |
| [UC-03](UC-03-sign-in-and-access.md) | Sign in and access by role | Student, Teacher, Admin | Identity | Deferred |
| [UC-04](UC-04-record-assessment-attempt.md) | Record or correct an assessment attempt | Admin | Academic trajectory | 2 |
| [UC-05](UC-05-view-academic-trajectory.md) | View my academic trajectory | Student | Academic trajectory | 2 |
| [UC-06](UC-06-manage-competency-catalogue.md) | Manage the competency catalogue | Admin | Competencies | 2 |
| [UC-07](UC-07-map-course-unit-competencies.md) | Map a course unit to competencies | Admin, Teacher | Competencies | 2 |
| [UC-08](UC-08-compute-student-profile.md) | Compute or refresh the student profile | System | Student profile | 2 |
| [UC-09](UC-09-view-competency-profile.md) | View a competency profile with its explanation | Student, Teacher | Student profile | 2 |
| [UC-10](UC-10-complete-self-assessment.md) | Complete the cold-start self-assessment | Student | Cold start | 2 |
| [UC-11](UC-11-take-diagnostic-quiz.md) | Take a diagnostic mini-quiz | Student | Cold start | Deferred |
| [UC-12](UC-12-create-grouping-context.md) | Create a grouping context | Teacher | Grouping context | 3 |
| [UC-13](UC-13-define-grouping-constraints.md) | Define grouping constraints | Teacher | Grouping context | 3 |
| [UC-14](UC-14-form-groups-automatically.md) | Form groups automatically | Teacher | Grouping context | 3 |
| [UC-15](UC-15-explain-my-group.md) | Explain my group | Student, Teacher | Grouping context | 3 |
| [UC-16](UC-16-review-teammates-soft-skills.md) | Review my teammates' soft skills | Student | Proposal | Deferred |
