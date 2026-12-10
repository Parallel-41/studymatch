-- #175: teachers and the course units they teach.
-- The demo teachers use the e-mails of the demo teacher accounts (#172, V13), so the two can be linked by e-mail.
CREATE TABLE teacher (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,

    CONSTRAINT pk_teacher PRIMARY KEY (id),
    CONSTRAINT uk_teacher_email UNIQUE (email)
);

CREATE TABLE course_unit_teacher (
    course_unit_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,

    CONSTRAINT pk_course_unit_teacher PRIMARY KEY (course_unit_id, teacher_id),
    CONSTRAINT fk_course_unit_teacher_unit
        FOREIGN KEY (course_unit_id) REFERENCES course_unit(id) ON DELETE CASCADE,
    CONSTRAINT fk_course_unit_teacher_teacher
        FOREIGN KEY (teacher_id) REFERENCES teacher(id) ON DELETE CASCADE
);

INSERT INTO teacher (name, email) VALUES
    ('Demo Teacher 1', 'teacher1@upt.pt'),
    ('Demo Teacher 2', 'teacher2@upt.pt');

INSERT INTO course_unit_teacher (course_unit_id, teacher_id)
SELECT cu.id, t.id
FROM course_unit cu
JOIN teacher t ON t.email = CASE
    WHEN cu.code IN ('PROG1', 'DB1', 'QUAL1') THEN 'teacher1@upt.pt'
    ELSE 'teacher2@upt.pt'
END
WHERE cu.code IN ('PROG1', 'DB1', 'QUAL1', 'WEB1', 'MATH1', 'SOFT1');
