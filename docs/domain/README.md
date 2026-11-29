# Domain Model (v3)

```mermaid
classDiagram
    %% Academic Core
    class DegreeProgram {
        -code : String
        -name : String
        -totalCredits : int
    }
    class CourseUnit {
        -code : String
        -name : String
        -curricularYear : int
        -semester : int
        -ects : int
    }
    class Student {
        -number : String
        -name : String
        -email : String
        -registrationYear : int
    }

    %% Academic Trajectory
    class Enrolment {
        -academicYear : String
        -status : String
    }
    class Attempt {
        -season : String
        -grade : int [0-20]
    }

    %% Competencies & Profile (Computed on Demand)
    class CompetencyArea {
        -code : String
        -name : String
        -description : String
    }
    class Competency {
        -code : String
        -name : String
    }
    class CourseUnitCompetency {
        -weight : double ]0, 1]
    }
    class SelfAssessment {
        -level : Double [0-100]
        -assessedAt : LocalDate
    }
    class StudentProfile {
        -computedAt : Instant
    }
    class CompetencyLevel {
        -level : Double [0-100]
        -confidence : double [0-1]
    }

    %% Grouping & Teacher Constraints (ADR-0004)
    class GroupingContext {
        -name : String
        -description : String
        -createdAt : Instant
    }
    class GroupingConstraint {
        <<abstract>>
    }
    class TogetherConstraint {
    }
    class ApartConstraint {
    }
    class GroupGeneration {
        -generatedAt : Instant
        -seed : long
        -score : double [0-100]
        -warning : String
    }
    class Group {
        -groupNumber : int
        -score : double [0-100]
        -explanation : String
    }
    class GroupMembership {
        -explanation : String
    }

    %% Relationships
    DegreeProgram "1" -- "1..*" CourseUnit
    DegreeProgram "1" -- "0..*" Student
    Student "1" -- "0..*" Enrolment
    CourseUnit "1" -- "0..*" Enrolment
    Enrolment "1" -- "0..*" Attempt

    CompetencyArea "1" -- "1..*" Competency
    CourseUnit "1" -- "0..*" CourseUnitCompetency
    CourseUnitCompetency "0..*" -- "1" Competency
    Student "1" -- "0..6" SelfAssessment
    SelfAssessment "0..*" -- "1" CompetencyArea
    Student "1" -- "1" StudentProfile
    StudentProfile "1" -- "0..*" CompetencyLevel
    CompetencyLevel "0..*" -- "1" Competency

    GroupingContext "0..*" -- "0..1" CourseUnit
    GroupingContext "0..*" -- "0..*" Student : participants
    GroupingContext "1" -- "0..*" GroupingConstraint
    GroupingConstraint <|-- TogetherConstraint
    GroupingConstraint <|-- ApartConstraint
    GroupingConstraint "0..*" -- "2..*" Student
    GroupingContext "1" -- "0..*" GroupGeneration
    GroupGeneration "1" -- "1..*" Group
    Group "1" -- "3..5" GroupMembership
    GroupMembership "0..*" -- "1" Student
```

## Business rules

The use cases (`docs/use-cases/`) refer to these rules by number.

| # | Rule |
|---|---|
| R1 | Student number and e-mail are unique. Grades are integers from 0 to 20. |
| R2 | A student has at most one enrolment per course unit and academic year (format `2024/25`). |
| R3 | Academic years and semesters must exist in the curricular plan; the enrolment status follows its attempts (passed when a grade ≥ 10 exists). |
| R4 | An improvement attempt (`MELHORIA`) is only allowed on a passed enrolment and only replaces the grade when it is higher. |
| R5 | The evidence grade of a course unit is the best passing grade (≥ 10) over all its enrolments; failed attempts give no evidence (ADR-0003, F2). |
| R6 | Every course unit contributes to at least one competency, with a weight in ]0, 1]. |
| R7 | Levels are in [0, 100] and confidence in [0, 1]. Score `50 + (grade − 10) × 5` (F1); recency `0.85^semestersAgo` (F3); `α = min(1, weightedEcts / 12)` and confidence = α (F4). |
| R8 | The profile is computed on every request and never stored (A4), so a new grade or weight is reflected immediately. |
| R9 | No evidence and no self-assessment → `level = null` ("no data", never 0); self-assessment only → confidence 0. |
| R10 | At most one self-assessment per student and area; a new submission overwrites the previous one. |
| R11 | A grouping context has a name (≤ 120 characters) and a list of eligible participants; each student appears at most once per context; the course unit is optional (ADR-0004). |
| R12 | Groups have 4–5 students and the group count is ⌈n/5⌉; with 0–3 students no groups are generated (422); for 6, 7 and 11 the closest split is used with a warning. Every participant belongs to exactly one group (ADR-0004, D2). |
| R13 | `TOGETHER` and `APART` constraints are hard rules on participants; a `TOGETHER` constraint has at most 5 students (minimum 2); impossible constraints are rejected (422) (ADR-0004, D3). |
| R14 | A generation is never modified; generating again creates a new generation with its seed; the same participants, constraints and seed always produce the same groups (ADR-0004, D1). |