-- V11: Create student_problem_notes table for private per-student notes per problem.
-- Preserves all existing users, problems, test_cases, submissions, bookmarks, and roadmap data untouched.

CREATE TABLE student_problem_notes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    content LONGTEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_problem_notes_student_problem
        UNIQUE (student_id, problem_id),
    INDEX idx_student_problem_notes_student_updated
        (student_id, updated_at DESC, id DESC),
    INDEX idx_student_problem_notes_problem
        (problem_id),
    CONSTRAINT fk_student_problem_notes_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_student_problem_notes_problem
        FOREIGN KEY (problem_id)
        REFERENCES problems (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
