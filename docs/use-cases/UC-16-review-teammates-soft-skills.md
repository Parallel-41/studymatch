# UC-16 — Review my teammates

**Objective:** After a formation is accepted, let group members rate each other, so the teacher sees how each group works.  
**Primary actor(s):** Student; Teacher (reads the summary)  
**Capability area:** Grouping  
**Target sprint:** v1.1 (#178)  
**Preconditions:** The context is `PUBLISHED` and the student is in a group of its accepted formation.  
**Postconditions:** Reviews stored; the teacher sees the average per student. The competency profile does not change.  

## Main success scenario
1. In "Os meus grupos", the student sees their group mates of each published context.
2. Student rates a group mate from 1 to 5 and may add a comment (up to 500 characters).
3. Student submits (`POST /api/students/{id}/peer-reviews`).
4. System stores the review; the group mate is shown as already reviewed (`GET /api/students/{id}/peer-reviews`).
5. The owner of the context (or an admin) reads the number of reviews per student and, from two reviews, the average (`GET /api/grouping-contexts/{id}/peer-reviews/summary`).

## Alternative / exceptional flows
* **2a.** Student tries to review themselves or someone outside their group → rejected (`422`).
* **2b.** Score outside 1–5 or a comment over 500 characters → rejected (`422`).
* **3a.** Review already submitted for that group mate in that formation → rejected (`409`).
* **3b.** The context is not `PUBLISHED` (still being formed, or `CLOSED`) → rejected (`409`).
* **3c.** Someone other than the student writes or reads their reviews → `403`.

## Business rules / constraints
* **BR-16-1:** Only members of the same group in the accepted formation, never oneself, once per (formation, reviewer, reviewee).
* **BR-16-2:** Individual reviews are never shown to the reviewee, the other group mates or the teacher, only the average and the count. They are anonymous to them, not to the admin: an admin can list the reviews a student made (`GET /api/students/{id}/peer-reviews`), as with any other data.
* **BR-16-5:** The average is shown only from two reviews of a student; with one, the summary gives the count and no average, because in a small group the teacher could tell who wrote it.
* **BR-16-3:** Reviews are open only while the context is `PUBLISHED`.
* **BR-16-4:** Reviews do not change the competency profile. Using them as evidence for the Soft skills area is left for a later version.

## Domain concepts revealed
* `PeerReview`, `GroupFormation`, `GroupingContext`

## Why it adds value
Grades say little about how a group works. Peer review gives the teacher a signal per student while the groups are active, and gives students a way to say how their group went.
