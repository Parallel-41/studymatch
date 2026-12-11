-- Extend enrolment lifecycle with WITHDRAWN status and withdrawal timestamp (#176)
ALTER TABLE enrolment
    DROP CHECK chk_enrolment_status,
    ADD COLUMN withdrawn_at TIMESTAMP NULL AFTER status,
    ADD CONSTRAINT chk_enrolment_status
        CHECK (status IN ('ENROLLED', 'PASSED', 'FAILED', 'WITHDRAWN'));

-- Reconcile existing enrolment statuses from recorded attempts
UPDATE enrolment e
SET e.status = CASE
    WHEN EXISTS (
        SELECT 1 FROM attempt a
        WHERE a.enrolment_id = e.id AND a.grade >= 10
    ) THEN 'PASSED'
    WHEN EXISTS (
        SELECT 1 FROM attempt a
        WHERE a.enrolment_id = e.id AND a.grade IS NOT NULL
    ) THEN 'FAILED'
    ELSE 'ENROLLED'
END
WHERE e.status <> 'WITHDRAWN';
