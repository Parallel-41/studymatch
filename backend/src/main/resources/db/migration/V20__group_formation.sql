-- v1.1 (#192): a formation is an editable copy of a generation. Only the group of each student is stored:
-- levels and explanations come from the generation snapshot, which never changes (#157).

CREATE TABLE group_formation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    context_id BIGINT NOT NULL,
    generation_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    accepted_at DATETIME(6) NULL,

    CONSTRAINT pk_group_formation PRIMARY KEY (id),
    CONSTRAINT fk_group_formation_context
        FOREIGN KEY (context_id) REFERENCES grouping_context (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_formation_generation
        FOREIGN KEY (generation_id) REFERENCES group_generation (id) ON DELETE CASCADE
);

CREATE TABLE group_formation_member (
    formation_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    group_number INT NOT NULL,

    CONSTRAINT pk_group_formation_member PRIMARY KEY (formation_id, student_id),
    CONSTRAINT fk_group_formation_member_formation
        FOREIGN KEY (formation_id) REFERENCES group_formation (id) ON DELETE CASCADE
);
