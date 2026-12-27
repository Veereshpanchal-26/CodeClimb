-- V8: Seed 20 curated coding problems (#6-#25) and 100 verified test cases.
-- Post-V8 catalog totals (assuming V1-V7 baseline of 5 problems / 22 test cases):
--   Problems:   25 total (10 EASY, 10 MEDIUM, 5 HARD), covering all 12 canonical topics
--   Test cases: 122 total (48 sample / is_hidden = FALSE, 74 hidden / is_hidden = TRUE)
--
-- MySQL 9.3 compatibility and safety notes:
--   1. Problem inserts are guarded by title-based NOT EXISTS checks (problems.title has no DB UNIQUE constraint).
--   2. Test-case inserts resolve problem_id dynamically via problems.title (never hardcoded IDs).
--   3. Test-case guards use CAST(... AS BINARY) rather than the deprecated BINARY expr operator
--      (avoids MySQL Warning 1287 while preserving exact byte-for-byte, case-sensitive comparisons).
--   4. Each test-case insert uses TWO NOT EXISTS guards:
--        - Exact match on (problem_id, sort_order, input_data, expected_output, is_hidden) -> skip idempotently.
--        - Conflict check on same (problem_id, sort_order) with different data -> skip without overwriting
--          or creating duplicate sort_order rows. Run verification query #9 to inspect any conflicts.
--   5. Existing V1-V7 problems, test cases, users, and submissions are left untouched.
--   6. No new difficulty or topic values are introduced.
--   7. String literals use '\n' escapes (standard MySQL sql_mode without NO_BACKSLASH_ESCAPES)
--      to avoid Windows CRLF line-ending corruption.
--   8. Special problem notes:
--        - #7  Valid Palindrome: apostrophes in "No 'x' in Nixon" are SQL-escaped as ''.
--        - #7, #16, #23: full-line input reads are explicitly documented in input_description.
--        - #11, #13, #21: 64-bit integer arithmetic (long / long long) is explicitly documented;
--          #13 preserves the exact 5000000000 expected output.
--        - All stdin inputs are well below 16 KB and all expected outputs are well below 64 KB.
--        - All expected outputs contain no trailing whitespace or trailing blank lines.
--        - No input_data or expected_output values are NULL.

-- =============================================================================
-- SECTION 1: Insert 20 Curated Problems (#6-#25)
-- =============================================================================

INSERT INTO problems (
    title,
    description,
    difficulty,
    topic,
    input_description,
    output_description,
    sample_input,
    sample_output,
    problem_constraints
)
SELECT
    np.title,
    np.description,
    np.difficulty,
    np.topic,
    np.input_description,
    np.output_description,
    np.sample_input,
    np.sample_output,
    np.problem_constraints
FROM (
    -- Problem #6: Palindrome Number (EASY, Mathematics)
    SELECT
        'Palindrome Number' AS title,
        'Given a 32-bit signed integer x, determine whether x reads the same forward and backward. Negative numbers are not considered palindromes.' AS description,
        'EASY' AS difficulty,
        'Mathematics' AS topic,
        'A single line containing one integer x.' AS input_description,
        'Print true if x is a palindrome; otherwise, print false.' AS output_description,
        '121' AS sample_input,
        'true' AS sample_output,
        '-2^31 <= x <= 2^31 - 1' AS problem_constraints
    UNION ALL
    -- Problem #7: Valid Palindrome (EASY, Strings)
    SELECT
        'Valid Palindrome',
        'Given a line of text, determine whether it is a palindrome after converting uppercase letters to lowercase and removing all non-alphanumeric characters.',
        'EASY',
        'Strings',
        'A single line of text s. Read the entire line including spaces and punctuation (for example: nextLine(), input(), fgets(), or getline()).',
        'Print true if the normalized text is a palindrome; otherwise, print false.',
        'A man, a plan, a canal: Panama',
        'true',
        '1 <= length of s <= 100000'
    UNION ALL
    -- Problem #8: Valid Anagram (EASY, Hashing)
    SELECT
        'Valid Anagram',
        'Given two lowercase strings s and t, determine whether t is an anagram of s (both contain the exact same characters with the same frequencies).',
        'EASY',
        'Hashing',
        'Line 1 contains string s. Line 2 contains string t.',
        'Print true if t is an anagram of s; otherwise, print false.',
        'anagram\nnagaram',
        'true',
        '1 <= length of s, t <= 100000; s and t consist of lowercase English letters'
    UNION ALL
    -- Problem #9: Binary Search (EASY, Searching)
    SELECT
        'Binary Search',
        'Given a sorted ascending array of n distinct integers and a target integer t, find the 0-based index of t. Return -1 if t is not present in the array.',
        'EASY',
        'Searching',
        'Line 1: integer n. Line 2: n space-separated distinct integers sorted in strictly ascending order. Line 3: integer target t.',
        'Print the 0-based index of t if found; otherwise, print -1.',
        '6\n-1 0 3 5 9 12\n9',
        '4',
        '1 <= n <= 100000; -10^9 <= a[i], t <= 10^9'
    UNION ALL
    -- Problem #10: Valid Parentheses (EASY, Stacks & Queues)
    SELECT
        'Valid Parentheses',
        'Given a string containing only the bracket characters ''('', '')'', ''{'', ''}'', ''['', and '']'', determine whether every opening bracket is closed by the same type of bracket in the correct order.',
        'EASY',
        'Stacks & Queues',
        'A single line containing string s.',
        'Print true if the bracket sequence is valid; otherwise, print false.',
        '()',
        'true',
        '1 <= length of s <= 10000; s contains only ''()[]{}'''
    UNION ALL
    -- Problem #11: Two Sum (MEDIUM, Hashing)
    SELECT
        'Two Sum',
        'Given an array of n integers and a target sum t, find the unique pair of distinct 0-based indices i < j such that a[i] + a[j] == t. Exactly one valid pair is guaranteed. Use 64-bit integers when computing sums to avoid overflow on extreme values.',
        'MEDIUM',
        'Hashing',
        'Line 1: integer n. Line 2: n space-separated integers. Line 3: integer target t.',
        'Print the two indices i and j separated by a single space with i < j.',
        '4\n2 7 11 15\n9',
        '0 1',
        '2 <= n <= 100000; -10^9 <= a[i], t <= 10^9; exactly one valid pair exists'
    UNION ALL
    -- Problem #12: Move Zeroes to End (MEDIUM, Arrays)
    SELECT
        'Move Zeroes to End',
        'Given an array of n integers, move all zeroes to the end while preserving the relative order of all non-zero elements.',
        'MEDIUM',
        'Arrays',
        'Line 1: integer n. Line 2: n space-separated integers.',
        'Print the resulting array on a single line with elements separated by single spaces (no trailing spaces).',
        '5\n0 1 0 3 12',
        '1 3 12 0 0',
        '1 <= n <= 100000; -10^9 <= a[i] <= 10^9'
    UNION ALL
    -- Problem #13: Maximum Subarray Sum (MEDIUM, Arrays)
    SELECT
        'Maximum Subarray Sum',
        'Given an array of n integers, find the maximum possible sum of any contiguous non-empty subarray. Use 64-bit integer arithmetic (long in Java, long long in C/C++), because the maximum sum can exceed the 32-bit signed integer limit.',
        'MEDIUM',
        'Arrays',
        'Line 1: integer n. Line 2: n space-separated integers.',
        'Print a single integer: the maximum contiguous subarray sum (64-bit safe).',
        '9\n-2 1 -3 4 -1 2 1 -5 4',
        '6',
        '1 <= n <= 100000; -10^9 <= a[i] <= 10^9; output fits in signed 64-bit integer (up to 10^14)'
    UNION ALL
    -- Problem #14: Find First and Last Position (MEDIUM, Searching)
    SELECT
        'Find First and Last Position',
        'Given a non-decreasing sorted array of n integers and a target value t, find the first and last 0-based indices where t appears. Print -1 -1 if t is not found.',
        'MEDIUM',
        'Searching',
        'Line 1: integer n. Line 2: n space-separated integers in non-decreasing order. Line 3: integer target t.',
        'Print two space-separated integers: first last (or -1 -1 if absent).',
        '6\n5 7 7 8 8 10\n8',
        '3 4',
        '1 <= n <= 100000; -10^9 <= a[i], t <= 10^9'
    UNION ALL
    -- Problem #15: Merge Intervals (MEDIUM, Sorting)
    SELECT
        'Merge Intervals',
        'Given n closed intervals [start, end], merge all overlapping or touching intervals and output the resulting disjoint intervals sorted in ascending order.',
        'MEDIUM',
        'Sorting',
        'Line 1: integer n. Next n lines: two space-separated integers start and end.',
        'Print each merged interval as start end on its own line in ascending order.',
        '4\n1 3\n2 6\n8 10\n15 18',
        '1 6\n8 10\n15 18',
        '1 <= n <= 100000; 0 <= start <= end <= 10^9'
    UNION ALL
    -- Problem #16: Longest Substring Without Repeating Characters (MEDIUM, Strings)
    SELECT
        'Longest Substring Without Repeating Characters',
        'Given a string s, find the length of the longest contiguous substring that contains no duplicate characters.',
        'MEDIUM',
        'Strings',
        'A single line containing string s. Read the entire line (for example: nextLine(), input(), fgets(), or getline()).',
        'Print a single integer: the maximum length of a substring with all unique characters.',
        'abcabcbb',
        '3',
        '1 <= length of s <= 100000'
    UNION ALL
    -- Problem #17: Next Greater Element (MEDIUM, Stacks & Queues)
    SELECT
        'Next Greater Element',
        'For each element in an array of n integers, find the first strictly greater element to its right. Output -1 if no greater element exists to its right.',
        'MEDIUM',
        'Stacks & Queues',
        'Line 1: integer n. Line 2: n space-separated integers.',
        'Print n space-separated integers representing the next greater element for each position (no trailing spaces).',
        '4\n4 5 2 25',
        '5 25 25 -1',
        '1 <= n <= 100000; -10^9 <= a[i] <= 10^9'
    UNION ALL
    -- Problem #18: Subset Sum Exists (MEDIUM, Recursion)
    SELECT
        'Subset Sum Exists',
        'Given an array of n non-negative integers and a target sum S, determine whether there exists a subset whose elements sum to exactly S. The empty subset has sum 0.',
        'MEDIUM',
        'Recursion',
        'Line 1: integer n. Line 2: n space-separated non-negative integers. Line 3: target sum S.',
        'Print true if a subset summing to S exists; otherwise, print false.',
        '6\n3 34 4 12 5 2\n9',
        'true',
        '1 <= n <= 20; 0 <= a[i], S <= 100000'
    UNION ALL
    -- Problem #19: Coin Change (Minimum Coins) (MEDIUM, Dynamic Programming)
    SELECT
        'Coin Change (Minimum Coins)',
        'Given n positive coin denominations (with infinite supply of each) and a target amount A, compute the minimum number of coins required to make A. Print -1 if A cannot be formed.',
        'MEDIUM',
        'Dynamic Programming',
        'Line 1: integer n. Line 2: n space-separated positive coin denominations. Line 3: target amount A.',
        'Print the minimum number of coins needed to form A, or -1 if impossible.',
        '3\n1 2 5\n11',
        '3',
        '1 <= n <= 12; 1 <= coin <= 10000; 0 <= A <= 10000'
    UNION ALL
    -- Problem #20: Spiral Matrix Traversal (MEDIUM, Matrices)
    SELECT
        'Spiral Matrix Traversal',
        'Given an r x c integer matrix, return all elements in clockwise spiral order starting from the top-left corner.',
        'MEDIUM',
        'Matrices',
        'Line 1: two space-separated integers r and c. Next r lines: c space-separated integers per row.',
        'Print all r * c integers on a single line separated by single spaces (no trailing spaces).',
        '3 3\n1 2 3\n4 5 6\n7 8 9',
        '1 2 3 6 9 8 7 4 5',
        '1 <= r, c <= 100; -10^6 <= grid[i][j] <= 10^6'
    UNION ALL
    -- Problem #21: Trapping Rain Water (HARD, Arrays)
    SELECT
        'Trapping Rain Water',
        'Given n non-negative integers representing an elevation map where each bar has width 1, compute the total amount of water trapped after raining. Use a 64-bit integer type (long in Java, long long in C/C++) for accumulating total water, since heights reach 10^9.',
        'HARD',
        'Arrays',
        'Line 1: integer n. Line 2: n space-separated non-negative bar heights.',
        'Print a single integer: the total volume of trapped water (64-bit safe).',
        '12\n0 1 0 2 1 0 1 3 2 1 2 1',
        '6',
        '1 <= n <= 100000; 0 <= h[i] <= 10^9; output fits in signed 64-bit integer'
    UNION ALL
    -- Problem #22: Longest Increasing Subsequence (HARD, Dynamic Programming)
    SELECT
        'Longest Increasing Subsequence',
        'Given an array of n integers, find the length of the longest strictly increasing subsequence.',
        'HARD',
        'Dynamic Programming',
        'Line 1: integer n. Line 2: n space-separated integers.',
        'Print a single integer: the length of the longest strictly increasing subsequence.',
        '8\n10 9 2 5 3 7 101 18',
        '4',
        '1 <= n <= 10000; -10^9 <= a[i] <= 10^9'
    UNION ALL
    -- Problem #23: Edit Distance (HARD, Dynamic Programming)
    SELECT
        'Edit Distance',
        'Given two strings s and t, compute the minimum number of single-character insertions, deletions, or substitutions required to transform s into t.',
        'HARD',
        'Dynamic Programming',
        'Line 1: string s. Line 2: string t. Read each string as a full line (for example: nextLine(), input(), fgets(), or getline()).',
        'Print a single integer: the minimum edit distance between s and t.',
        'horse\nros',
        '3',
        '1 <= length of s, t <= 500'
    UNION ALL
    -- Problem #24: Shortest Path in a Grid (HARD, Graphs)
    SELECT
        'Shortest Path in a Grid',
        'Given an r x c grid where 0 represents an open cell and 1 represents a blocked cell, find the minimum number of 4-directional steps from (0, 0) to (r - 1, c - 1). Print -1 if no path exists (including when start or destination is blocked).',
        'HARD',
        'Graphs',
        'Line 1: two space-separated integers r and c. Next r lines: c space-separated values (0 or 1).',
        'Print the minimum number of steps from top-left to bottom-right, or -1 if unreachable.',
        '3 3\n0 0 0\n1 1 0\n0 0 0',
        '4',
        '1 <= r, c <= 100; grid[i][j] in {0, 1}'
    UNION ALL
    -- Problem #25: Course Schedule (HARD, Graphs)
    SELECT
        'Course Schedule',
        'There are n courses labeled 0 through n - 1 and m prerequisite pairs (a, b) meaning course b must be completed before course a. Determine whether it is possible to finish all courses (i.e., the prerequisite graph has no cycle). Iterative Kahn''s BFS topological sort is recommended to avoid recursion-stack limits.',
        'HARD',
        'Graphs',
        'Line 1: two space-separated integers n and m. Next m lines: two space-separated integers a and b.',
        'Print true if all courses can be completed; otherwise, print false.',
        '2 1\n1 0',
        'true',
        '1 <= n <= 10000; 0 <= m <= 10000; 0 <= a, b < n'
) AS np
WHERE NOT EXISTS (
    SELECT 1
    FROM problems existing_problem
    WHERE existing_problem.title = np.title
);

-- =============================================================================
-- SECTION 2: Insert 100 Test Cases (2 Sample + 3 Hidden per New Problem)
-- =============================================================================

-- Problem #6: Palindrome Number (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '121' AS input_data, 'true' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '-121',      'false', FALSE, 2
    UNION ALL SELECT '0',         'true',  TRUE,  3
    UNION ALL SELECT '10',        'false', TRUE,  4
    UNION ALL SELECT '123454321', 'true',  TRUE,  5
) AS v
WHERE p.title = 'Palindrome Number'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #7: Valid Palindrome (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT 'A man, a plan, a canal: Panama' AS input_data, 'true' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT 'race a car',       'false', FALSE, 2
    UNION ALL SELECT 'No ''x'' in Nixon', 'true',  TRUE,  3
    UNION ALL SELECT '0P',               'false', TRUE,  4
    UNION ALL SELECT 'a',                'true',  TRUE,  5
) AS v
WHERE p.title = 'Valid Palindrome'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #8: Valid Anagram (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT 'anagram\nnagaram' AS input_data, 'true' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT 'rat\ncar',       'false', FALSE, 2
    UNION ALL SELECT 'aacc\nccac',     'false', TRUE,  3
    UNION ALL SELECT 'listen\nsilent', 'true',  TRUE,  4
    UNION ALL SELECT 'ab\na',          'false', TRUE,  5
) AS v
WHERE p.title = 'Valid Anagram'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #9: Binary Search (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '6\n-1 0 3 5 9 12\n9' AS input_data, '4' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '6\n-1 0 3 5 9 12\n2',  '-1', FALSE, 2
    UNION ALL SELECT '1\n7\n7',              '0',  TRUE,  3
    UNION ALL SELECT '1\n7\n3',              '-1', TRUE,  4
    UNION ALL SELECT '5\n-10 -5 0 5 10\n-10', '0', TRUE,  5
) AS v
WHERE p.title = 'Binary Search'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #10: Valid Parentheses (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '()' AS input_data, 'true' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '()[]{}', 'true',  FALSE, 2
    UNION ALL SELECT '(]',     'false', TRUE,  3
    UNION ALL SELECT '([{}])', 'true',  TRUE,  4
    UNION ALL SELECT ')(',     'false', TRUE,  5
) AS v
WHERE p.title = 'Valid Parentheses'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #11: Two Sum (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '4\n2 7 11 15\n9' AS input_data, '0 1' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '3\n3 2 4\n6',                         '1 2', FALSE, 2
    UNION ALL SELECT '2\n3 3\n6',                           '0 1', TRUE,  3
    UNION ALL SELECT '5\n-3 4 3 90 1\n0',                   '0 2', TRUE,  4
    UNION ALL SELECT '4\n1000000000 -1000000000 5 8\n0',    '0 1', TRUE,  5
) AS v
WHERE p.title = 'Two Sum'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #12: Move Zeroes to End (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '5\n0 1 0 3 12' AS input_data, '1 3 12 0 0' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '1\n0',             '0',            FALSE, 2
    UNION ALL SELECT '4\n0 0 0 0',       '0 0 0 0',      TRUE,  3
    UNION ALL SELECT '4\n1 2 3 4',       '1 2 3 4',      TRUE,  4
    UNION ALL SELECT '6\n0 0 -1 0 5 -2', '-1 5 -2 0 0 0', TRUE, 5
) AS v
WHERE p.title = 'Move Zeroes to End'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #13: Maximum Subarray Sum (2 sample + 3 hidden; test #4 requires 64-bit: 5000000000)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '9\n-2 1 -3 4 -1 2 1 -5 4' AS input_data, '6' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '1\n1',                                                       '1',          FALSE, 2
    UNION ALL SELECT '4\n-5 -2 -9 -3',                                             '-2',         TRUE,  3
    UNION ALL SELECT '5\n1000000000 1000000000 1000000000 1000000000 1000000000',  '5000000000', TRUE,  4
    UNION ALL SELECT '3\n0 0 0',                                                   '0',          TRUE,  5
) AS v
WHERE p.title = 'Maximum Subarray Sum'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #14: Find First and Last Position (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '6\n5 7 7 8 8 10\n8' AS input_data, '3 4' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '6\n5 7 7 8 8 10\n6', '-1 -1', FALSE, 2
    UNION ALL SELECT '1\n5\n5',            '0 0',   TRUE,  3
    UNION ALL SELECT '5\n2 2 2 2 2\n2',    '0 4',   TRUE,  4
    UNION ALL SELECT '4\n1 3 5 7\n7',      '3 3',   TRUE,  5
) AS v
WHERE p.title = 'Find First and Last Position'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #15: Merge Intervals (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '4\n1 3\n2 6\n8 10\n15 18' AS input_data, '1 6\n8 10\n15 18' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '2\n1 4\n4 5',      '1 5',  FALSE, 2
    UNION ALL SELECT '3\n5 10\n1 3\n2 6', '1 10', TRUE, 3
    UNION ALL SELECT '1\n7 7',           '7 7',  TRUE,  4
    UNION ALL SELECT '3\n1 10\n2 5\n6 8', '1 10', TRUE, 5
) AS v
WHERE p.title = 'Merge Intervals'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #16: Longest Substring Without Repeating Characters (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT 'abcabcbb' AS input_data, '3' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT 'bbbbb',  '1', FALSE, 2
    UNION ALL SELECT 'pwwkew', '3', TRUE,  3
    UNION ALL SELECT 'abcdef', '6', TRUE,  4
    UNION ALL SELECT 'dvdf',   '3', TRUE,  5
) AS v
WHERE p.title = 'Longest Substring Without Repeating Characters'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #17: Next Greater Element (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '4\n4 5 2 25' AS input_data, '5 25 25 -1' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '4\n13 7 6 12',  '-1 12 12 -1',    FALSE, 2
    UNION ALL SELECT '5\n5 4 3 2 1',  '-1 -1 -1 -1 -1', TRUE,  3
    UNION ALL SELECT '1\n10',         '-1',             TRUE,  4
    UNION ALL SELECT '5\n2 2 2 2 3',  '3 3 3 3 -1',     TRUE,  5
) AS v
WHERE p.title = 'Next Greater Element'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #18: Subset Sum Exists (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '6\n3 34 4 12 5 2\n9' AS input_data, 'true' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '6\n3 34 4 12 5 2\n30', 'false', FALSE, 2
    UNION ALL SELECT '1\n5\n5',              'true',  TRUE,  3
    UNION ALL SELECT '4\n1 2 3 4\n0',        'true',  TRUE,  4
    UNION ALL SELECT '5\n2 4 6 8 10\n11',    'false', TRUE,  5
) AS v
WHERE p.title = 'Subset Sum Exists'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #19: Coin Change (Minimum Coins) (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '3\n1 2 5\n11' AS input_data, '3' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '1\n2\n3',       '-1', FALSE, 2
    UNION ALL SELECT '1\n1\n0',       '0',  TRUE,  3
    UNION ALL SELECT '3\n1 3 4\n6',   '2',  TRUE,  4
    UNION ALL SELECT '3\n2 5 10\n1',  '-1', TRUE,  5
) AS v
WHERE p.title = 'Coin Change (Minimum Coins)'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #20: Spiral Matrix Traversal (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '3 3\n1 2 3\n4 5 6\n7 8 9' AS input_data, '1 2 3 6 9 8 7 4 5' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '3 4\n1 2 3 4\n5 6 7 8\n9 10 11 12', '1 2 3 4 8 12 11 10 9 5 6 7', FALSE, 2
    UNION ALL SELECT '1 4\n10 20 30 40',                  '10 20 30 40',                TRUE,  3
    UNION ALL SELECT '4 1\n1\n2\n3\n4',                   '1 2 3 4',                    TRUE,  4
    UNION ALL SELECT '1 1\n42',                           '42',                         TRUE,  5
) AS v
WHERE p.title = 'Spiral Matrix Traversal'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #21: Trapping Rain Water (2 sample + 3 hidden; test #5 uses 10^9 heights)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '12\n0 1 0 2 1 0 1 3 2 1 2 1' AS input_data, '6' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '6\n4 2 0 3 2 5',            '9',          FALSE, 2
    UNION ALL SELECT '3\n1 2 3',                  '0',          TRUE,  3
    UNION ALL SELECT '4\n5 5 5 5',                '0',          TRUE,  4
    UNION ALL SELECT '3\n1000000000 0 1000000000', '1000000000', TRUE, 5
) AS v
WHERE p.title = 'Trapping Rain Water'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #22: Longest Increasing Subsequence (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '8\n10 9 2 5 3 7 101 18' AS input_data, '4' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '6\n0 1 0 3 2 3',      '4', FALSE, 2
    UNION ALL SELECT '4\n7 7 7 7',          '1', TRUE,  3
    UNION ALL SELECT '5\n5 4 3 2 1',        '1', TRUE,  4
    UNION ALL SELECT '5\n-10 -5 0 5 10',    '5', TRUE,  5
) AS v
WHERE p.title = 'Longest Increasing Subsequence'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #23: Edit Distance (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT 'horse\nros' AS input_data, '3' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT 'intention\nexecution', '5', FALSE, 2
    UNION ALL SELECT 'abc\nabc',             '0', TRUE,  3
    UNION ALL SELECT 'a\nabcd',              '3', TRUE,  4
    UNION ALL SELECT 'sunday\nsaturday',     '3', TRUE,  5
) AS v
WHERE p.title = 'Edit Distance'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #24: Shortest Path in a Grid (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '3 3\n0 0 0\n1 1 0\n0 0 0' AS input_data, '4' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '2 2\n0 1\n1 0',                      '-1', FALSE, 2
    UNION ALL SELECT '1 1\n0',                             '0',  TRUE,  3
    UNION ALL SELECT '1 1\n1',                             '-1', TRUE,  4
    UNION ALL SELECT '3 4\n0 0 1 0\n1 0 0 0\n0 0 1 0',     '5',  TRUE,  5
) AS v
WHERE p.title = 'Shortest Path in a Grid'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- Problem #25: Course Schedule (2 sample + 3 hidden)
INSERT INTO test_cases (problem_id, input_data, expected_output, is_hidden, sort_order)
SELECT p.id, v.input_data, v.expected_output, v.is_hidden, v.sort_order
FROM problems p
JOIN (
    SELECT '2 1\n1 0' AS input_data, 'true' AS expected_output, FALSE AS is_hidden, 1 AS sort_order
    UNION ALL SELECT '2 2\n1 0\n0 1',                 'false', FALSE, 2
    UNION ALL SELECT '4 4\n1 0\n2 0\n3 1\n3 2',       'true',  TRUE,  3
    UNION ALL SELECT '3 0',                           'true',  TRUE,  4
    UNION ALL SELECT '3 3\n0 1\n1 2\n2 0',            'false', TRUE,  5
) AS v
WHERE p.title = 'Course Schedule'
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND CAST(tc.input_data AS BINARY) = CAST(v.input_data AS BINARY)
        AND CAST(tc.expected_output AS BINARY) = CAST(v.expected_output AS BINARY)
        AND tc.is_hidden = v.is_hidden
  )
  AND NOT EXISTS (
      SELECT 1 FROM test_cases tc
      WHERE tc.problem_id = p.id
        AND tc.sort_order = v.sort_order
        AND (
            CAST(tc.input_data AS BINARY) <> CAST(v.input_data AS BINARY)
            OR CAST(tc.expected_output AS BINARY) <> CAST(v.expected_output AS BINARY)
            OR tc.is_hidden <> v.is_hidden
        )
  );

-- =============================================================================
-- SECTION 3: Post-Migration Read-Only Verification Queries (COMMENTED OUT)
-- Expected post-V8 baseline:
--   Problems: 25 (EASY: 10, MEDIUM: 10, HARD: 5)
--   Test cases: 122 (Sample: 48, Hidden: 74)
--   Users: 6 | Submissions: 6
-- =============================================================================

/*
-- 1. Flyway migration version history (expect version 8 with success = 1)
SELECT installed_rank, version, description, type, script, installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;

-- 2. Problem counts by difficulty (expect EASY = 10, MEDIUM = 10, HARD = 5)
SELECT difficulty, COUNT(*) AS problem_count
FROM problems
GROUP BY difficulty
ORDER BY FIELD(difficulty, 'EASY', 'MEDIUM', 'HARD');

-- 3. Problem counts by topic (expect 12 topics, total = 25)
--    Fundamentals=1, Mathematics=4, Arrays=3, Strings=3, Hashing=2, Searching=2,
--    Sorting=1, Stacks & Queues=2, Recursion=1, Dynamic Programming=3, Graphs=2, Matrices=1
SELECT topic, COUNT(*) AS problem_count
FROM problems
GROUP BY topic
ORDER BY topic;

-- 4. Test-case counts per problem (expect 5 for each of #6-#25; #1=1, #2=3, #3-#5=6)
SELECT
    p.id,
    p.title,
    p.difficulty,
    p.topic,
    COUNT(tc.id) AS total_cases,
    SUM(CASE WHEN tc.is_hidden = FALSE THEN 1 ELSE 0 END) AS sample_cases,
    SUM(CASE WHEN tc.is_hidden = TRUE THEN 1 ELSE 0 END) AS hidden_cases
FROM problems p
LEFT JOIN test_cases tc ON tc.problem_id = p.id
GROUP BY p.id, p.title, p.difficulty, p.topic
ORDER BY p.id;

-- 5. Global sample / hidden counts (expect total = 122, sample = 48, hidden = 74)
SELECT
    COUNT(*) AS total_test_cases,
    SUM(CASE WHEN is_hidden = FALSE THEN 1 ELSE 0 END) AS sample_cases,
    SUM(CASE WHEN is_hidden = TRUE THEN 1 ELSE 0 END) AS hidden_cases
FROM test_cases;

-- 6. Total database entity counts (expect problems=25, test_cases=122, users=6, submissions=6)
SELECT 'problems' AS table_name, COUNT(*) AS row_count FROM problems
UNION ALL SELECT 'test_cases',  COUNT(*) FROM test_cases
UNION ALL SELECT 'users',       COUNT(*) FROM users
UNION ALL SELECT 'submissions', COUNT(*) FROM submissions;

-- 7. Duplicate problem titles (expect 0 rows)
SELECT title, COUNT(*) AS duplicate_count
FROM problems
GROUP BY title
HAVING COUNT(*) > 1;

-- 8. Duplicate test-case (problem_id, sort_order) pairs (expect 0 rows)
SELECT problem_id, sort_order, COUNT(*) AS duplicate_count
FROM test_cases
GROUP BY problem_id, sort_order
HAVING COUNT(*) > 1;

-- 9. Conflicting test-case data for V8 problems (expect 0 rows)
--    Surfaces any existing (problem_id, sort_order) whose input_data, expected_output,
--    or is_hidden differs byte-for-byte from the approved V8 specification.
WITH expected_v8 (title, sort_order, input_data, expected_output, is_hidden) AS (
    SELECT 'Palindrome Number', 1, '121', 'true', FALSE
    UNION ALL SELECT 'Palindrome Number', 2, '-121', 'false', FALSE
    UNION ALL SELECT 'Palindrome Number', 3, '0', 'true', TRUE
    UNION ALL SELECT 'Palindrome Number', 4, '10', 'false', TRUE
    UNION ALL SELECT 'Palindrome Number', 5, '123454321', 'true', TRUE
    UNION ALL SELECT 'Valid Palindrome', 1, 'A man, a plan, a canal: Panama', 'true', FALSE
    UNION ALL SELECT 'Valid Palindrome', 2, 'race a car', 'false', FALSE
    UNION ALL SELECT 'Valid Palindrome', 3, 'No ''x'' in Nixon', 'true', TRUE
    UNION ALL SELECT 'Valid Palindrome', 4, '0P', 'false', TRUE
    UNION ALL SELECT 'Valid Palindrome', 5, 'a', 'true', TRUE
    UNION ALL SELECT 'Valid Anagram', 1, 'anagram\nnagaram', 'true', FALSE
    UNION ALL SELECT 'Valid Anagram', 2, 'rat\ncar', 'false', FALSE
    UNION ALL SELECT 'Valid Anagram', 3, 'aacc\nccac', 'false', TRUE
    UNION ALL SELECT 'Valid Anagram', 4, 'listen\nsilent', 'true', TRUE
    UNION ALL SELECT 'Valid Anagram', 5, 'ab\na', 'false', TRUE
    UNION ALL SELECT 'Binary Search', 1, '6\n-1 0 3 5 9 12\n9', '4', FALSE
    UNION ALL SELECT 'Binary Search', 2, '6\n-1 0 3 5 9 12\n2', '-1', FALSE
    UNION ALL SELECT 'Binary Search', 3, '1\n7\n7', '0', TRUE
    UNION ALL SELECT 'Binary Search', 4, '1\n7\n3', '-1', TRUE
    UNION ALL SELECT 'Binary Search', 5, '5\n-10 -5 0 5 10\n-10', '0', TRUE
    UNION ALL SELECT 'Valid Parentheses', 1, '()', 'true', FALSE
    UNION ALL SELECT 'Valid Parentheses', 2, '()[]{}', 'true', FALSE
    UNION ALL SELECT 'Valid Parentheses', 3, '(]', 'false', TRUE
    UNION ALL SELECT 'Valid Parentheses', 4, '([{}])', 'true', TRUE
    UNION ALL SELECT 'Valid Parentheses', 5, ')(', 'false', TRUE
    UNION ALL SELECT 'Two Sum', 1, '4\n2 7 11 15\n9', '0 1', FALSE
    UNION ALL SELECT 'Two Sum', 2, '3\n3 2 4\n6', '1 2', FALSE
    UNION ALL SELECT 'Two Sum', 3, '2\n3 3\n6', '0 1', TRUE
    UNION ALL SELECT 'Two Sum', 4, '5\n-3 4 3 90 1\n0', '0 2', TRUE
    UNION ALL SELECT 'Two Sum', 5, '4\n1000000000 -1000000000 5 8\n0', '0 1', TRUE
    UNION ALL SELECT 'Move Zeroes to End', 1, '5\n0 1 0 3 12', '1 3 12 0 0', FALSE
    UNION ALL SELECT 'Move Zeroes to End', 2, '1\n0', '0', FALSE
    UNION ALL SELECT 'Move Zeroes to End', 3, '4\n0 0 0 0', '0 0 0 0', TRUE
    UNION ALL SELECT 'Move Zeroes to End', 4, '4\n1 2 3 4', '1 2 3 4', TRUE
    UNION ALL SELECT 'Move Zeroes to End', 5, '6\n0 0 -1 0 5 -2', '-1 5 -2 0 0 0', TRUE
    UNION ALL SELECT 'Maximum Subarray Sum', 1, '9\n-2 1 -3 4 -1 2 1 -5 4', '6', FALSE
    UNION ALL SELECT 'Maximum Subarray Sum', 2, '1\n1', '1', FALSE
    UNION ALL SELECT 'Maximum Subarray Sum', 3, '4\n-5 -2 -9 -3', '-2', TRUE
    UNION ALL SELECT 'Maximum Subarray Sum', 4, '5\n1000000000 1000000000 1000000000 1000000000 1000000000', '5000000000', TRUE
    UNION ALL SELECT 'Maximum Subarray Sum', 5, '3\n0 0 0', '0', TRUE
    UNION ALL SELECT 'Find First and Last Position', 1, '6\n5 7 7 8 8 10\n8', '3 4', FALSE
    UNION ALL SELECT 'Find First and Last Position', 2, '6\n5 7 7 8 8 10\n6', '-1 -1', FALSE
    UNION ALL SELECT 'Find First and Last Position', 3, '1\n5\n5', '0 0', TRUE
    UNION ALL SELECT 'Find First and Last Position', 4, '5\n2 2 2 2 2\n2', '0 4', TRUE
    UNION ALL SELECT 'Find First and Last Position', 5, '4\n1 3 5 7\n7', '3 3', TRUE
    UNION ALL SELECT 'Merge Intervals', 1, '4\n1 3\n2 6\n8 10\n15 18', '1 6\n8 10\n15 18', FALSE
    UNION ALL SELECT 'Merge Intervals', 2, '2\n1 4\n4 5', '1 5', FALSE
    UNION ALL SELECT 'Merge Intervals', 3, '3\n5 10\n1 3\n2 6', '1 10', TRUE
    UNION ALL SELECT 'Merge Intervals', 4, '1\n7 7', '7 7', TRUE
    UNION ALL SELECT 'Merge Intervals', 5, '3\n1 10\n2 5\n6 8', '1 10', TRUE
    UNION ALL SELECT 'Longest Substring Without Repeating Characters', 1, 'abcabcbb', '3', FALSE
    UNION ALL SELECT 'Longest Substring Without Repeating Characters', 2, 'bbbbb', '1', FALSE
    UNION ALL SELECT 'Longest Substring Without Repeating Characters', 3, 'pwwkew', '3', TRUE
    UNION ALL SELECT 'Longest Substring Without Repeating Characters', 4, 'abcdef', '6', TRUE
    UNION ALL SELECT 'Longest Substring Without Repeating Characters', 5, 'dvdf', '3', TRUE
    UNION ALL SELECT 'Next Greater Element', 1, '4\n4 5 2 25', '5 25 25 -1', FALSE
    UNION ALL SELECT 'Next Greater Element', 2, '4\n13 7 6 12', '-1 12 12 -1', FALSE
    UNION ALL SELECT 'Next Greater Element', 3, '5\n5 4 3 2 1', '-1 -1 -1 -1 -1', TRUE
    UNION ALL SELECT 'Next Greater Element', 4, '1\n10', '-1', TRUE
    UNION ALL SELECT 'Next Greater Element', 5, '5\n2 2 2 2 3', '3 3 3 3 -1', TRUE
    UNION ALL SELECT 'Subset Sum Exists', 1, '6\n3 34 4 12 5 2\n9', 'true', FALSE
    UNION ALL SELECT 'Subset Sum Exists', 2, '6\n3 34 4 12 5 2\n30', 'false', FALSE
    UNION ALL SELECT 'Subset Sum Exists', 3, '1\n5\n5', 'true', TRUE
    UNION ALL SELECT 'Subset Sum Exists', 4, '4\n1 2 3 4\n0', 'true', TRUE
    UNION ALL SELECT 'Subset Sum Exists', 5, '5\n2 4 6 8 10\n11', 'false', TRUE
    UNION ALL SELECT 'Coin Change (Minimum Coins)', 1, '3\n1 2 5\n11', '3', FALSE
    UNION ALL SELECT 'Coin Change (Minimum Coins)', 2, '1\n2\n3', '-1', FALSE
    UNION ALL SELECT 'Coin Change (Minimum Coins)', 3, '1\n1\n0', '0', TRUE
    UNION ALL SELECT 'Coin Change (Minimum Coins)', 4, '3\n1 3 4\n6', '2', TRUE
    UNION ALL SELECT 'Coin Change (Minimum Coins)', 5, '3\n2 5 10\n1', '-1', TRUE
    UNION ALL SELECT 'Spiral Matrix Traversal', 1, '3 3\n1 2 3\n4 5 6\n7 8 9', '1 2 3 6 9 8 7 4 5', FALSE
    UNION ALL SELECT 'Spiral Matrix Traversal', 2, '3 4\n1 2 3 4\n5 6 7 8\n9 10 11 12', '1 2 3 4 8 12 11 10 9 5 6 7', FALSE
    UNION ALL SELECT 'Spiral Matrix Traversal', 3, '1 4\n10 20 30 40', '10 20 30 40', TRUE
    UNION ALL SELECT 'Spiral Matrix Traversal', 4, '4 1\n1\n2\n3\n4', '1 2 3 4', TRUE
    UNION ALL SELECT 'Spiral Matrix Traversal', 5, '1 1\n42', '42', TRUE
    UNION ALL SELECT 'Trapping Rain Water', 1, '12\n0 1 0 2 1 0 1 3 2 1 2 1', '6', FALSE
    UNION ALL SELECT 'Trapping Rain Water', 2, '6\n4 2 0 3 2 5', '9', FALSE
    UNION ALL SELECT 'Trapping Rain Water', 3, '3\n1 2 3', '0', TRUE
    UNION ALL SELECT 'Trapping Rain Water', 4, '4\n5 5 5 5', '0', TRUE
    UNION ALL SELECT 'Trapping Rain Water', 5, '3\n1000000000 0 1000000000', '1000000000', TRUE
    UNION ALL SELECT 'Longest Increasing Subsequence', 1, '8\n10 9 2 5 3 7 101 18', '4', FALSE
    UNION ALL SELECT 'Longest Increasing Subsequence', 2, '6\n0 1 0 3 2 3', '4', FALSE
    UNION ALL SELECT 'Longest Increasing Subsequence', 3, '4\n7 7 7 7', '1', TRUE
    UNION ALL SELECT 'Longest Increasing Subsequence', 4, '5\n5 4 3 2 1', '1', TRUE
    UNION ALL SELECT 'Longest Increasing Subsequence', 5, '5\n-10 -5 0 5 10', '5', TRUE
    UNION ALL SELECT 'Edit Distance', 1, 'horse\nros', '3', FALSE
    UNION ALL SELECT 'Edit Distance', 2, 'intention\nexecution', '5', FALSE
    UNION ALL SELECT 'Edit Distance', 3, 'abc\nabc', '0', TRUE
    UNION ALL SELECT 'Edit Distance', 4, 'a\nabcd', '3', TRUE
    UNION ALL SELECT 'Edit Distance', 5, 'sunday\nsaturday', '3', TRUE
    UNION ALL SELECT 'Shortest Path in a Grid', 1, '3 3\n0 0 0\n1 1 0\n0 0 0', '4', FALSE
    UNION ALL SELECT 'Shortest Path in a Grid', 2, '2 2\n0 1\n1 0', '-1', FALSE
    UNION ALL SELECT 'Shortest Path in a Grid', 3, '1 1\n0', '0', TRUE
    UNION ALL SELECT 'Shortest Path in a Grid', 4, '1 1\n1', '-1', TRUE
    UNION ALL SELECT 'Shortest Path in a Grid', 5, '3 4\n0 0 1 0\n1 0 0 0\n0 0 1 0', '5', TRUE
    UNION ALL SELECT 'Course Schedule', 1, '2 1\n1 0', 'true', FALSE
    UNION ALL SELECT 'Course Schedule', 2, '2 2\n1 0\n0 1', 'false', FALSE
    UNION ALL SELECT 'Course Schedule', 3, '4 4\n1 0\n2 0\n3 1\n3 2', 'true', TRUE
    UNION ALL SELECT 'Course Schedule', 4, '3 0', 'true', TRUE
    UNION ALL SELECT 'Course Schedule', 5, '3 3\n0 1\n1 2\n2 0', 'false', TRUE
)
SELECT
    p.id AS problem_id,
    e.title,
    e.sort_order,
    tc.input_data AS actual_input,
    e.input_data AS expected_input,
    tc.expected_output AS actual_output,
    e.expected_output AS expected_output,
    tc.is_hidden AS actual_hidden,
    e.is_hidden AS expected_hidden
FROM expected_v8 e
JOIN problems p ON p.title = e.title
JOIN test_cases tc ON tc.problem_id = p.id AND tc.sort_order = e.sort_order
WHERE CAST(tc.input_data AS BINARY) <> CAST(e.input_data AS BINARY)
   OR CAST(tc.expected_output AS BINARY) <> CAST(e.expected_output AS BINARY)
   OR tc.is_hidden <> e.is_hidden
ORDER BY p.id, e.sort_order;
*/
