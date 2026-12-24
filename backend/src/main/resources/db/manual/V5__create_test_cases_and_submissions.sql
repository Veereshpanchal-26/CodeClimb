CREATE TABLE test_cases (
    id BIGINT NOT NULL AUTO_INCREMENT,
    problem_id BIGINT NOT NULL,
    input_data LONGTEXT NOT NULL,
    expected_output LONGTEXT NOT NULL,
    is_hidden BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_test_cases_problem_visibility_order
        (problem_id, is_hidden, sort_order, id),
    CONSTRAINT fk_test_cases_problem
        FOREIGN KEY (problem_id)
        REFERENCES problems (id)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    language VARCHAR(32) NOT NULL,
    source_code LONGTEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    total_test_cases INT UNSIGNED NOT NULL DEFAULT 0,
    passed_test_cases INT UNSIGNED NOT NULL DEFAULT 0,
    execution_time_ms BIGINT UNSIGNED NOT NULL DEFAULT 0,
    memory_kb BIGINT UNSIGNED NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_submissions_user_history (user_id, submitted_at, id),
    INDEX idx_submissions_problem_history (problem_id, submitted_at, id),
    INDEX idx_submissions_status_submitted_at (status, submitted_at),
    CONSTRAINT chk_submissions_status CHECK (
        status IN (
            'PENDING',
            'RUNNING',
            'ACCEPTED',
            'WRONG_ANSWER',
            'COMPILATION_ERROR',
            'RUNTIME_ERROR',
            'TIME_LIMIT_EXCEEDED',
            'MEMORY_LIMIT_EXCEEDED',
            'SERVER_ERROR',
            'SERVER_BUSY',
            'MISSING_TOOLCHAIN'
        )
    ),
    CONSTRAINT chk_submissions_passed_not_over_total
        CHECK (passed_test_cases <= total_test_cases),
    CONSTRAINT fk_submissions_user
        FOREIGN KEY (user_id)
        REFERENCES users (id)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT,
    CONSTRAINT fk_submissions_problem
        FOREIGN KEY (problem_id)
        REFERENCES problems (id)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT
) ENGINE=InnoDB;
