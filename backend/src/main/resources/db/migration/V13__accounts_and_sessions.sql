-- v1.1 (#172): user accounts, sign-in sessions and demo accounts (ADR-0005).
-- Teacher accounts are not linked to a teacher record yet: the teacher table comes with #175 (V14).

CREATE TABLE user_account (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL,
    display_name VARCHAR(255) NOT NULL,
    student_id BIGINT NULL,
    failed_logins INT NOT NULL DEFAULT 0,
    locked_until DATETIME(6) NULL,

    CONSTRAINT pk_user_account PRIMARY KEY (id),
    CONSTRAINT uk_user_account_email UNIQUE (email),
    CONSTRAINT uk_user_account_student UNIQUE (student_id),
    CONSTRAINT chk_user_account_role CHECK (role IN ('ADMIN', 'TEACHER', 'STUDENT')),
    -- A student account is always linked to one student; admin and teacher accounts never are.
    CONSTRAINT chk_user_account_student CHECK ((role = 'STUDENT') = (student_id IS NOT NULL)),
    CONSTRAINT chk_user_account_failed_logins CHECK (failed_logins >= 0),
    -- No ON DELETE action: MySQL does not allow one on a column that a CHECK uses.
    CONSTRAINT fk_user_account_student FOREIGN KEY (student_id) REFERENCES student (id)
);

-- Only the SHA-256 of the token is stored; the token itself is only in the sign-in response.
CREATE TABLE auth_session (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,

    CONSTRAINT pk_auth_session PRIMARY KEY (id),
    CONSTRAINT uk_auth_session_token_hash UNIQUE (token_hash),
    CONSTRAINT chk_auth_session_expiry CHECK (expires_at > created_at),
    CONSTRAINT fk_auth_session_account
        FOREIGN KEY (account_id) REFERENCES user_account (id) ON DELETE CASCADE
);

CREATE INDEX idx_auth_session_expires_at ON auth_session (expires_at);

-- Demo accounts. Every demo account uses the password "studymatch" (BCrypt, cost 10).
-- They are for development and the demo only and are listed in the README.
INSERT INTO user_account (email, password_hash, role, display_name)
VALUES
    ('admin@upt.pt', '$2a$10$eCaUMXZ5bZz/w9qNU8ScFem1oYpW9el6xlIblt3z6LBm4Us8sZnpq', 'ADMIN', 'Demo Admin'),
    ('teacher1@upt.pt', '$2a$10$eCaUMXZ5bZz/w9qNU8ScFem1oYpW9el6xlIblt3z6LBm4Us8sZnpq', 'TEACHER', 'Demo Teacher 1'),
    ('teacher2@upt.pt', '$2a$10$eCaUMXZ5bZz/w9qNU8ScFem1oYpW9el6xlIblt3z6LBm4Us8sZnpq', 'TEACHER', 'Demo Teacher 2');

-- One account per student that exists at this point (V2, V6, V7 and V10 demo data), signed in with the student's e-mail.
INSERT INTO user_account (email, password_hash, role, display_name, student_id)
SELECT LOWER(s.email), '$2a$10$eCaUMXZ5bZz/w9qNU8ScFem1oYpW9el6xlIblt3z6LBm4Us8sZnpq', 'STUDENT', s.name, s.id
FROM student s
ORDER BY s.id;
