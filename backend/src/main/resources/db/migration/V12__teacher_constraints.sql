-- Sprint 3 (#114): teacher constraints (TOGETHER / APART) for a grouping context (ADR-0004, D3).

CREATE TABLE grouping_constraint (
    id BIGINT NOT NULL AUTO_INCREMENT,
    context_id BIGINT NOT NULL,
    type VARCHAR(16) NOT NULL,

    CONSTRAINT pk_grouping_constraint PRIMARY KEY (id),
    CONSTRAINT chk_grouping_constraint_type CHECK (type IN ('TOGETHER', 'APART')),
    CONSTRAINT fk_grouping_constraint_context
        FOREIGN KEY (context_id) REFERENCES grouping_context (id) ON DELETE CASCADE
);

CREATE TABLE grouping_constraint_student (
    constraint_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,

    CONSTRAINT pk_grouping_constraint_student PRIMARY KEY (constraint_id, student_id),
    CONSTRAINT fk_grouping_constraint_student_constraint
        FOREIGN KEY (constraint_id) REFERENCES grouping_constraint (id) ON DELETE CASCADE,
    CONSTRAINT fk_grouping_constraint_student_student
        FOREIGN KEY (student_id) REFERENCES student (id)
);
