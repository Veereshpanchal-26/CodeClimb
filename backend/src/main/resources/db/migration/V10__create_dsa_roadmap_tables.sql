-- V10: Create normalized DSA Learning Roadmap tables and seed the 12 canonical topics.
-- Preserves all existing users, problems, test_cases, submissions, and student_bookmarks data untouched.

CREATE TABLE roadmap_steps (
    id BIGINT NOT NULL AUTO_INCREMENT,
    step_order INT UNSIGNED NOT NULL,
    stage_order INT UNSIGNED NOT NULL,
    stage_title VARCHAR(100) NOT NULL,
    topic VARCHAR(50) NOT NULL,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(500) NOT NULL,
    difficulty_stage VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_roadmap_steps_order UNIQUE (step_order),
    CONSTRAINT uk_roadmap_steps_topic UNIQUE (topic),
    CONSTRAINT chk_roadmap_steps_stage CHECK (difficulty_stage IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    INDEX idx_roadmap_steps_stage_order (stage_order, step_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE roadmap_step_prerequisites (
    step_id BIGINT NOT NULL,
    prerequisite_step_id BIGINT NOT NULL,
    PRIMARY KEY (step_id, prerequisite_step_id),
    CONSTRAINT chk_roadmap_prereq_not_self CHECK (step_id <> prerequisite_step_id),
    INDEX idx_roadmap_prereq_step (prerequisite_step_id),
    CONSTRAINT fk_roadmap_prereq_step
        FOREIGN KEY (step_id)
        REFERENCES roadmap_steps (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_roadmap_prereq_required
        FOREIGN KEY (prerequisite_step_id)
        REFERENCES roadmap_steps (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE student_roadmap_progress (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    step_id BIGINT NOT NULL,
    completed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_roadmap_progress UNIQUE (student_id, step_id),
    INDEX idx_student_roadmap_student (student_id, completed_at DESC),
    INDEX idx_student_roadmap_step (step_id),
    CONSTRAINT fk_student_roadmap_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT,
    CONSTRAINT fk_student_roadmap_step
        FOREIGN KEY (step_id)
        REFERENCES roadmap_steps (id)
        ON DELETE CASCADE
        ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Seed the 12 canonical topics aligned with Problem.ALLOWED_TOPICS (idempotent guards).
INSERT INTO roadmap_steps (step_order, stage_order, stage_title, topic, title, description, difficulty_stage)
SELECT src.step_order, src.stage_order, src.stage_title, src.topic, src.title, src.description, src.difficulty_stage
FROM (
    SELECT 1 AS step_order, 1 AS stage_order, 'Stage 1: Foundations' AS stage_title,
           'Fundamentals' AS topic, 'Input, Output & Control Flow' AS title,
           'Master reading standard input, formatting output, variables, and basic program structure.' AS description,
           'BEGINNER' AS difficulty_stage
    UNION ALL
    SELECT 2, 1, 'Stage 1: Foundations',
           'Mathematics', 'Math & Number Sense',
           'Build fluency with arithmetic, parity, conditionals, digit manipulation, and integer limits.',
           'BEGINNER'
    UNION ALL
    SELECT 3, 2, 'Stage 2: Core Data Structures',
           'Arrays', 'Arrays & Subarray Patterns',
           'Practice linear scans, in-place partitioning, Kadane''s algorithm, and two-pointer techniques.',
           'BEGINNER'
    UNION ALL
    SELECT 4, 2, 'Stage 2: Core Data Structures',
           'Strings', 'Strings & Two Pointers',
           'Solve reversal, palindrome normalization, character scanning, and sliding-window problems.',
           'BEGINNER'
    UNION ALL
    SELECT 5, 2, 'Stage 2: Core Data Structures',
           'Hashing', 'Hash Maps & Frequency Counting',
           'Use hash maps and sets for O(1) average lookup, anagrams, and pair-sum problems.',
           'INTERMEDIATE'
    UNION ALL
    SELECT 6, 3, 'Stage 3: Algorithmic Thinking',
           'Searching', 'Binary Search & Search Space',
           'Cut sorted search spaces in half and find exact matches or boundary positions reliably.',
           'INTERMEDIATE'
    UNION ALL
    SELECT 7, 3, 'Stage 3: Algorithmic Thinking',
           'Sorting', 'Sorting & Interval Techniques',
           'Sort structured data by key and merge overlapping ranges cleanly in O(n log n) time.',
           'INTERMEDIATE'
    UNION ALL
    SELECT 8, 3, 'Stage 3: Algorithmic Thinking',
           'Stacks & Queues', 'Stacks, Queues & Monotonic Patterns',
           'Apply LIFO/FIFO structures to bracket matching and monotonic next-greater queries.',
           'INTERMEDIATE'
    UNION ALL
    SELECT 9, 3, 'Stage 3: Algorithmic Thinking',
           'Recursion', 'Recursion & Backtracking Basics',
           'Decompose problems into base cases and recursive subproblems for decision and subset trees.',
           'INTERMEDIATE'
    UNION ALL
    SELECT 10, 4, 'Stage 4: Advanced Problem Solving',
           'Matrices', '2D Grids & Matrix Traversal',
           'Navigate rows, columns, and shrinking boundaries accurately across 2D grids.',
           'INTERMEDIATE'
    UNION ALL
    SELECT 11, 4, 'Stage 4: Advanced Problem Solving',
           'Dynamic Programming', 'Dynamic Programming',
           'Turn overlapping recursive subproblems into efficient memoized or tabulated solutions.',
           'ADVANCED'
    UNION ALL
    SELECT 12, 4, 'Stage 4: Advanced Problem Solving',
           'Graphs', 'Graphs, BFS & Topological Sort',
           'Model grids and dependencies as graphs using shortest-path BFS and cycle detection.',
           'ADVANCED'
) AS src
WHERE NOT EXISTS (
    SELECT 1 FROM roadmap_steps existing WHERE existing.topic = src.topic OR existing.step_order = src.step_order
);

-- Seed DAG prerequisite relationships resolved dynamically by canonical topic name.
INSERT IGNORE INTO roadmap_step_prerequisites (step_id, prerequisite_step_id)
SELECT s.id, p.id
FROM (
    SELECT 'Mathematics' AS step_topic, 'Fundamentals' AS prereq_topic
    UNION ALL SELECT 'Arrays', 'Mathematics'
    UNION ALL SELECT 'Strings', 'Arrays'
    UNION ALL SELECT 'Hashing', 'Arrays'
    UNION ALL SELECT 'Hashing', 'Strings'
    UNION ALL SELECT 'Searching', 'Arrays'
    UNION ALL SELECT 'Sorting', 'Arrays'
    UNION ALL SELECT 'Stacks & Queues', 'Arrays'
    UNION ALL SELECT 'Stacks & Queues', 'Strings'
    UNION ALL SELECT 'Recursion', 'Mathematics'
    UNION ALL SELECT 'Recursion', 'Arrays'
    UNION ALL SELECT 'Matrices', 'Arrays'
    UNION ALL SELECT 'Dynamic Programming', 'Recursion'
    UNION ALL SELECT 'Graphs', 'Stacks & Queues'
    UNION ALL SELECT 'Graphs', 'Matrices'
) AS edges
JOIN roadmap_steps s ON s.topic = edges.step_topic
JOIN roadmap_steps p ON p.topic = edges.prereq_topic;
