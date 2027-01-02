-- V13: Idempotent title-based safety net for fresh empty databases (MySQL & TiDB).
--
-- Why this exists (without modifying already-applied migrations V1-V12):
--   1. V7 intentionally skipped Problem #2 ("Add Two Numbers") assuming it already
--      had 3 test cases locally. On a brand-new empty database, it would have 0 cases.
--   2. V6 and V7 referenced hardcoded problem IDs (1..5). If a distributed database
--      such as TiDB assigns non-contiguous AUTO_INCREMENT IDs during V4, those
--      UPDATEs / INSERTs would silently miss rows.
--
-- Safety guarantees for EXISTING databases:
--   - Topic & difficulty UPDATEs match by title and only change rows that differ.
--   - Every test-case INSERT runs ONLY when the problem currently has ZERO rows in
--     test_cases (NOT EXISTS (SELECT 1 FROM test_cases tc WHERE tc.problem_id = p.id)).
--   - Therefore, on any existing database where problems #1-#5 already have test
--     cases, zero rows are inserted and zero duplicates can be created.
--   - Expected totals on a completely fresh empty DB (with V8's 100 cases):
--       25 problems (10 EASY, 10 MEDIUM, 5 HARD), 122 test cases (48 sample, 74 hidden).

-- 1. Repair canonical topics by title (no-op if already correct)
UPDATE problems
SET topic = 'Fundamentals'
WHERE title = 'Hello World'
  AND topic <> 'Fundamentals';

UPDATE problems
SET topic = 'Mathematics'
WHERE title IN ('Add Two Numbers', 'Check Even or Odd', 'Find the Largest of Three Numbers')
  AND topic <> 'Mathematics';

UPDATE problems
SET topic = 'Strings'
WHERE title = 'Reverse a String'
  AND topic <> 'Strings';

-- 2. Repair approved EASY difficulties from V7 by title (no-op if already correct)
UPDATE problems
SET difficulty = 'EASY'
WHERE title IN ('Find the Largest of Three Numbers', 'Reverse a String')
  AND difficulty = 'MEDIUM';

-- 3. Seed Problem #2: Add Two Numbers (1 sample + 2 hidden = 3 cases) ONLY if empty
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '3 5' AS input_data, '8' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '-10 25',                 '15',          TRUE, 2
    UNION ALL SELECT '-1000000000 -1000000000', '-2000000000', TRUE, 3
) AS v
WHERE p.title = 'Add Two Numbers'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
  );

-- 4. Seed Problem #1: Hello World (1 sample) ONLY if empty (V7 ID-shift safety net)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '' AS input_data, 'Hello World' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
) AS v
WHERE p.title = 'Hello World'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
  );

-- 5. Seed Problem #3: Check Even or Odd (2 sample + 4 hidden) ONLY if empty
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '7' AS input_data, 'Odd' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '12',         'Even', FALSE, 2
    UNION ALL SELECT '0',          'Even', TRUE,  3
    UNION ALL SELECT '-4',         'Even', TRUE,  4
    UNION ALL SELECT '-9',         'Odd',  TRUE,  5
    UNION ALL SELECT '1000000000', 'Even', TRUE,  6
) AS v
WHERE p.title = 'Check Even or Odd'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
  );

-- 6. Seed Problem #4: Find the Largest of Three Numbers (2 sample + 4 hidden) ONLY if empty
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '12 5 19' AS input_data, '19' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '25 10 15',                 '25',         FALSE, 2
    UNION ALL SELECT '4 99 17',                  '99',         TRUE,  3
    UNION ALL SELECT '-15 -3 -42',               '-3',         TRUE,  4
    UNION ALL SELECT '7 7 7',                    '7',          TRUE,  5
    UNION ALL SELECT '-1000000000 1000000000 0', '1000000000', TRUE,  6
) AS v
WHERE p.title = 'Find the Largest of Three Numbers'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
  );

-- 7. Seed Problem #5: Reverse a String (2 sample + 4 hidden) ONLY if empty
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT 'CodeClimb' AS input_data, 'bmilCedoC' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT 'hello',                'olleh',                FALSE, 2
    UNION ALL SELECT 'a',                    'a',                    TRUE,  3
    UNION ALL SELECT 'racecar',              'racecar',              TRUE,  4
    UNION ALL SELECT 'Java21!',              '!12avaJ',              TRUE,  5
    UNION ALL SELECT 'aBcDeFgHiJ0123456789', '9876543210JiHgFeDcBa', TRUE,  6
) AS v
WHERE p.title = 'Reverse a String'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
  );
