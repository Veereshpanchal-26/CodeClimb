-- V9: Create student_bookmarks table for persistent per-student saved problems.
-- Preserves all existing users, problems, test_cases, and submissions data untouched.

CREATE TABLE student_bookmarks (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_bookmarks_student_problem
        UNIQUE (student_id, problem_id),
    INDEX idx_student_bookmarks_student_created
        (student_id, created_at DESC, id DESC),
    INDEX idx_student_bookmarks_problem
        (problem_id),
    CONSTRAINT fk_student_bookmarks_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_student_bookmarks_problem
        FOREIGN KEY (problem_id)
        REFERENCES problems (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
