-- v1.1 (#174): grouping context owner teacher (user_account) and lifecycle status.

ALTER TABLE grouping_context
    ADD COLUMN owner_account_id BIGINT NULL,
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'DRAFT';

UPDATE grouping_context
SET owner_account_id = (SELECT id FROM user_account WHERE email = 'teacher1@upt.pt')
WHERE owner_account_id IS NULL;

ALTER TABLE grouping_context
    MODIFY COLUMN owner_account_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_grouping_context_owner
        FOREIGN KEY (owner_account_id) REFERENCES user_account (id),
    ADD CONSTRAINT chk_grouping_context_status
        CHECK (status IN ('DRAFT', 'READY', 'PUBLISHED', 'CLOSED'));

INSERT INTO grouping_context (name, description, course_unit_id, owner_account_id, status, created_at)
SELECT
    'Web Development Team Project (LEI)',
    'Full-stack web application teams for WEB1',
    cu.id,
    ua.id,
    'DRAFT',
    '2026-11-29 10:00:00.000000'
FROM course_unit cu
CROSS JOIN user_account ua
WHERE cu.code = 'WEB1'
  AND ua.email = 'teacher2@upt.pt';

INSERT INTO grouping_participant (context_id, student_id)
SELECT gc.id, s.id
FROM grouping_context gc
CROSS JOIN student s
WHERE gc.name = 'Web Development Team Project (LEI)'
  AND s.number IN ('V10-S01', 'V10-S02', 'V10-S03', 'V10-S04', 'V10-S23', 'V10-S25');
