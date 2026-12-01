-- Sprint 3 (#110): generated groups are persisted and can be consulted later (brief §3.1).
-- Each generation keeps a snapshot of the levels and explanations used, so an old generation
-- never changes when a student's grades change later.

CREATE TABLE group_generation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    context_id BIGINT NOT NULL,
    generated_at DATETIME(6) NOT NULL,
    seed BIGINT NOT NULL,
    score DOUBLE NOT NULL,
    warning VARCHAR(255) NULL,

    CONSTRAINT pk_group_generation PRIMARY KEY (id),
    CONSTRAINT fk_group_generation_context
        FOREIGN KEY (context_id) REFERENCES grouping_context (id) ON DELETE CASCADE
);

CREATE TABLE student_group (
    id BIGINT NOT NULL AUTO_INCREMENT,
    generation_id BIGINT NOT NULL,
    number INT NOT NULL,
    score DOUBLE NOT NULL,
    explanation VARCHAR(1000) NOT NULL,

    CONSTRAINT pk_student_group PRIMARY KEY (id),
    CONSTRAINT uk_student_group_number UNIQUE (generation_id, number),
    CONSTRAINT fk_student_group_generation
        FOREIGN KEY (generation_id) REFERENCES group_generation (id) ON DELETE CASCADE
);

-- Best effective level of the group per area; level NULL means no member has data (R9).
CREATE TABLE student_group_area (
    group_id BIGINT NOT NULL,
    position INT NOT NULL,
    area_code VARCHAR(10) NOT NULL,
    area_name VARCHAR(100) NOT NULL,
    level DOUBLE NULL,
    confidence DOUBLE NULL,

    CONSTRAINT pk_student_group_area PRIMARY KEY (group_id, position),
    CONSTRAINT fk_student_group_area_group
        FOREIGN KEY (group_id) REFERENCES student_group (id) ON DELETE CASCADE
);

-- A student appears only once per group; the matcher guarantees once per generation.
CREATE TABLE group_membership (
    id BIGINT NOT NULL AUTO_INCREMENT,
    group_id BIGINT NOT NULL,
    position INT NULL,
    student_id BIGINT NOT NULL,
    student_number VARCHAR(50) NOT NULL,
    student_name VARCHAR(255) NOT NULL,
    explanation VARCHAR(500) NOT NULL,

    CONSTRAINT pk_group_membership PRIMARY KEY (id),
    CONSTRAINT uk_group_membership_student UNIQUE (group_id, student_id),
    CONSTRAINT fk_group_membership_group
        FOREIGN KEY (group_id) REFERENCES student_group (id) ON DELETE CASCADE,
    CONSTRAINT fk_group_membership_student
        FOREIGN KEY (student_id) REFERENCES student (id)
);

-- The member's profile levels at generation time (level NULL = no data).
CREATE TABLE group_membership_area (
    membership_id BIGINT NOT NULL,
    position INT NOT NULL,
    area_code VARCHAR(10) NOT NULL,
    area_name VARCHAR(100) NOT NULL,
    level DOUBLE NULL,
    confidence DOUBLE NULL,

    CONSTRAINT pk_group_membership_area PRIMARY KEY (membership_id, position),
    CONSTRAINT fk_group_membership_area_membership
        FOREIGN KEY (membership_id) REFERENCES group_membership (id) ON DELETE CASCADE
);
