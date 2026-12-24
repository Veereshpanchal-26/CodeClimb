CREATE TABLE problems (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    description LONGTEXT NOT NULL,
    difficulty VARCHAR(10) NOT NULL,
    input_description LONGTEXT NOT NULL,
    output_description LONGTEXT NOT NULL,
    sample_input LONGTEXT NOT NULL,
    sample_output LONGTEXT NOT NULL,
    problem_constraints LONGTEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT chk_problems_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD'))
);
