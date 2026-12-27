-- V12: Create coding contests tables (contests, contest_problems, contest_registrations, contest_submissions).
-- All timestamp columns store UTC DATETIME values.
-- Preserves all existing users, problems, test_cases, submissions, bookmarks, roadmap, and notes data untouched.

CREATE TABLE contests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(160) NOT NULL,
    description LONGTEXT NOT NULL,
    rules LONGTEXT NULL,
    start_time DATETIME NOT NULL,
    end_time DATETIME NOT NULL,
    duration_minutes INT UNSIGNED NOT NULL,
    scoring_mode VARCHAR(32) NOT NULL DEFAULT 'POINTS',
    penalty_minutes INT UNSIGNED NOT NULL DEFAULT 10,
    admin_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_contests_time_window
        CHECK (end_time > start_time),
    INDEX idx_contests_status_start
        (admin_status, start_time ASC),
    INDEX idx_contests_created_by
        (created_by),
    CONSTRAINT fk_contests_created_by
        FOREIGN KEY (created_by)
        REFERENCES users (id)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contest_problems (
    id BIGINT NOT NULL AUTO_INCREMENT,
    contest_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    sort_order INT UNSIGNED NOT NULL DEFAULT 1,
    points INT UNSIGNED NOT NULL DEFAULT 100,
    PRIMARY KEY (id),
    CONSTRAINT uk_contest_problems_contest_problem
        UNIQUE (contest_id, problem_id),
    CONSTRAINT uk_contest_problems_contest_order
        UNIQUE (contest_id, sort_order),
    INDEX idx_contest_problems_problem
        (problem_id),
    CONSTRAINT fk_contest_problems_contest
        FOREIGN KEY (contest_id)
        REFERENCES contests (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_contest_problems_problem
        FOREIGN KEY (problem_id)
        REFERENCES problems (id)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contest_registrations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    contest_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    registered_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_contest_registrations_contest_student
        UNIQUE (contest_id, student_id),
    INDEX idx_contest_registrations_student
        (student_id, registered_at DESC),
    CONSTRAINT fk_contest_registrations_contest
        FOREIGN KEY (contest_id)
        REFERENCES contests (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_contest_registrations_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE contest_submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    contest_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    submission_id BIGINT NOT NULL,
    verdict VARCHAR(32) NOT NULL,
    points_awarded INT UNSIGNED NOT NULL DEFAULT 0,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_contest_submissions_submission
        UNIQUE (submission_id),
    INDEX idx_contest_submissions_lookup
        (contest_id, student_id, problem_id, submitted_at ASC),
    INDEX idx_contest_submissions_contest_time
        (contest_id, submitted_at DESC),
    CONSTRAINT fk_contest_submissions_contest
        FOREIGN KEY (contest_id)
        REFERENCES contests (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_contest_submissions_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_contest_submissions_problem
        FOREIGN KEY (problem_id)
        REFERENCES problems (id)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT,
    CONSTRAINT fk_contest_submissions_submission
        FOREIGN KEY (submission_id)
        REFERENCES submissions (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
