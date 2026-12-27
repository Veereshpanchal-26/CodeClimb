-- V7: Reclassify existing problems #4 and #5 to EASY (approved Option B)
-- and backfill idempotent test cases for existing problems #1, #3, #4, and #5.
-- Problem #2 (Add Two Numbers) already has 3 test cases and is left untouched.

-- 1. Approved difficulty updates (guarded by exact ID, title, and current MEDIUM value)
UPDATE problems
SET difficulty = 'EASY'
WHERE id = 4
  AND title = 'Find the Largest of Three Numbers'
  AND difficulty = 'MEDIUM';

UPDATE problems
SET difficulty = 'EASY'
WHERE id = 5
  AND title = 'Reverse a String'
  AND difficulty = 'MEDIUM';

-- 2. Problem #1: Hello World (1 sample, empty string input '' - never NULL)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '' AS input_data, 'Hello World' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
) AS v
WHERE p.id = 1
  AND p.title = 'Hello World'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND tc.input_data = v.input_data
  );

-- 3. Problem #3: Check Even or Odd (2 sample + 4 hidden)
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
WHERE p.id = 3
  AND p.title = 'Check Even or Odd'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND tc.input_data = v.input_data
  );

-- 4. Problem #4: Find the Largest of Three Numbers (2 sample + 4 hidden)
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
WHERE p.id = 4
  AND p.title = 'Find the Largest of Three Numbers'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND tc.input_data = v.input_data
  );

-- 5. Problem #5: Reverse a String (2 sample + 4 hidden)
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
WHERE p.id = 5
  AND p.title = 'Reverse a String'
  AND NOT EXISTS (
      SELECT 1
      FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND tc.input_data = v.input_data
  );
