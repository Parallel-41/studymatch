CREATE TABLE quiz (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    area_code VARCHAR(20) NOT NULL,
    title VARCHAR(120) NOT NULL,
    CONSTRAINT fk_quiz_area FOREIGN KEY (area_code) REFERENCES competency_area(code)
);

CREATE TABLE quiz_question (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    quiz_id BIGINT NOT NULL,
    prompt VARCHAR(500) NOT NULL,
    position INT NOT NULL,
    CONSTRAINT fk_quiz_question_quiz FOREIGN KEY (quiz_id) REFERENCES quiz(id),
    CONSTRAINT uk_quiz_question_position UNIQUE (quiz_id, position)
);

CREATE TABLE quiz_option (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT NOT NULL,
    text VARCHAR(300) NOT NULL,
    is_correct BOOLEAN NOT NULL,
    position INT NOT NULL,
    CONSTRAINT fk_quiz_option_question FOREIGN KEY (question_id) REFERENCES quiz_question(id),
    CONSTRAINT uk_quiz_option_position UNIQUE (question_id, position)
);

CREATE TABLE quiz_attempt (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    quiz_id BIGINT NOT NULL,
    score DOUBLE NOT NULL CHECK (score >= 0 AND score <= 100),
    attempted_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_quiz_attempt_student FOREIGN KEY (student_id) REFERENCES student(id),
    CONSTRAINT fk_quiz_attempt_quiz FOREIGN KEY (quiz_id) REFERENCES quiz(id)
);

INSERT INTO quiz (id, area_code, title) VALUES
    (1, 'PROG', 'Programming fundamentals'),
    (2, 'DB', 'Database fundamentals'),
    (3, 'QUAL', 'Software quality');

INSERT INTO quiz_question (id, quiz_id, prompt, position) VALUES
    (1, 1, 'Which collection preserves insertion order in Java?', 1),
    (2, 1, 'What does a unit test primarily verify?', 2),
    (3, 2, 'Which SQL command reads rows?', 3),
    (4, 2, 'What is a primary key?', 4),
    (5, 3, 'What is the purpose of an assertion?', 5),
    (6, 3, 'Why automate tests?', 6),
    (7, 1, 'Which structure provides indexed access to its elements?', 3),
    (8, 2, 'What does a foreign key reference?', 5),
    (9, 3, 'What does a regression test detect?', 7);

INSERT INTO quiz_option (id, question_id, text, is_correct, position) VALUES
    (1, 1, 'ArrayList', TRUE, 1), (2, 1, 'HashSet', FALSE, 2),
    (3, 2, 'One isolated behaviour', TRUE, 1), (4, 2, 'Deployment speed', FALSE, 2),
    (5, 3, 'SELECT', TRUE, 1), (6, 3, 'DROP', FALSE, 2),
    (7, 4, 'A unique row identifier', TRUE, 1), (8, 4, 'A display name', FALSE, 2),
    (9, 5, 'It verifies an expected result', TRUE, 1), (10, 5, 'It creates a database', FALSE, 2),
    (11, 6, 'Fast, repeatable feedback', TRUE, 1), (12, 6, 'Manual documentation only', FALSE, 2),
    (13, 7, 'An ArrayList', TRUE, 1), (14, 7, 'A database transaction', FALSE, 2),
    (15, 8, 'The primary key of another table', TRUE, 1), (16, 8, 'A query result', FALSE, 2),
    (17, 9, 'A regression introduced by a change', TRUE, 1), (18, 9, 'A missing feature request', FALSE, 2);
