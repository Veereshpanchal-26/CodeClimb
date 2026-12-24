INSERT INTO problems (
    title,
    description,
    difficulty,
    input_description,
    output_description,
    sample_input,
    sample_output,
    problem_constraints
)
SELECT
    initial_problems.title,
    initial_problems.description,
    initial_problems.difficulty,
    initial_problems.input_description,
    initial_problems.output_description,
    initial_problems.sample_input,
    initial_problems.sample_output,
    initial_problems.problem_constraints
FROM (
    SELECT
        'Hello World' AS title,
        'Write a program to display Hello World.' AS description,
        'EASY' AS difficulty,
        'No input is required.' AS input_description,
        'Print the text Hello World.' AS output_description,
        'No input' AS sample_input,
        'Hello World' AS sample_output,
        'Print the exact text Hello World.' AS problem_constraints
    UNION ALL
    SELECT
        'Add Two Numbers',
        'Read two integers and print their sum.',
        'EASY',
        'A single line containing two space-separated integers a and b.',
        'Print one integer: the sum of a and b.',
        '3 5',
        '8',
        '-10^9 <= a, b <= 10^9'
    UNION ALL
    SELECT
        'Check Even or Odd',
        'Given an integer, determine whether it is even or odd.',
        'EASY',
        'A single integer n.',
        'Print Even if n is divisible by 2; otherwise, print Odd.',
        '7',
        'Odd',
        '-10^9 <= n <= 10^9'
    UNION ALL
    SELECT
        'Find the Largest of Three Numbers',
        'Read three integers and print the largest number.',
        'MEDIUM',
        'A single line containing three space-separated integers a, b, and c.',
        'Print the largest of the three integers.',
        '12 5 19',
        '19',
        '-10^9 <= a, b, c <= 10^9'
    UNION ALL
    SELECT
        'Reverse a String',
        'Given a string, print its reverse.',
        'MEDIUM',
        'A single line containing a string s.',
        'Print the characters of s in reverse order.',
        'CodeClimb',
        'bmilCedoC',
        '1 <= length of s <= 100000'
) AS initial_problems
WHERE NOT EXISTS (
    SELECT 1
    FROM problems existing_problem
    WHERE existing_problem.title = initial_problems.title
);
