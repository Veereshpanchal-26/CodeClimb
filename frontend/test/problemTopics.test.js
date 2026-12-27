import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_PROBLEM_SORT,
  DEFAULT_PROBLEM_TOPIC,
  PROBLEM_SORT_OPTIONS,
  PROBLEM_TOPICS,
  buildCatalogQueryString,
  buildProblemStatusMap,
  countSolvedProblems,
  filterProblems,
  normalizeTopic,
  parseCatalogQueryParams,
  sortProblems
} from '../src/utils/problemTopics.js';

describe('Problem Topic Metadata & Filtering Utilities', () => {
  const sampleProblems = [
    {
      id: 1,
      title: 'Hello World',
      description: 'Print a greeting to standard output.',
      difficulty: 'Easy',
      topic: 'Fundamentals'
    },
    {
      id: 2,
      title: 'Add Two Numbers',
      description: 'Compute the sum of two integers.',
      difficulty: 'Easy',
      topic: 'Mathematics'
    },
    {
      id: 3,
      title: 'Check Even or Odd',
      description: 'Determine parity using modulo arithmetic.',
      difficulty: 'Easy',
      topic: 'Mathematics'
    },
    {
      id: 4,
      title: 'Find the Largest of Three Numbers',
      description: 'Compare three integer inputs.',
      difficulty: 'Medium',
      topic: 'Mathematics'
    },
    {
      id: 5,
      title: 'Reverse a String',
      description: 'Return the characters in reverse order.',
      difficulty: 'Medium',
      topic: 'Strings'
    },
    {
      id: 11,
      title: 'Two Sum',
      description: 'Find indices of two numbers that add up to target.',
      difficulty: 'Medium',
      topic: 'Hashing'
    },
    {
      id: 6,
      title: 'Legacy Problem Without Topic',
      description: 'A fallback problem entry.',
      difficulty: 'Hard'
    }
  ];

  const sampleStatusMap = buildProblemStatusMap([
    { problemId: 1, status: 'WRONG_ANSWER' },
    { problemId: 1, status: 'ACCEPTED' },
    { problemId: 2, status: 'ACCEPTED' },
    { problemId: 3, status: 'WRONG_ANSWER' },
    { problemId: 3, status: 'TIME_LIMIT_EXCEEDED' },
    { problemId: 11, status: 'COMPILATION_ERROR' },
    { problemId: 999, status: 'ACCEPTED' }
  ]);

  it('exposes the controlled topic list including core topics', () => {
    assert.ok(PROBLEM_TOPICS.includes('Fundamentals'));
    assert.ok(PROBLEM_TOPICS.includes('Mathematics'));
    assert.ok(PROBLEM_TOPICS.includes('Arrays'));
    assert.ok(PROBLEM_TOPICS.includes('Strings'));
    assert.ok(PROBLEM_TOPICS.includes('Dynamic Programming'));
  });

  it('normalizes valid topics case-insensitively and rejects invalid values', () => {
    assert.equal(normalizeTopic('mathematics'), 'Mathematics');
    assert.equal(normalizeTopic('  strings  '), 'Strings');
    assert.equal(normalizeTopic('STACKS & QUEUES'), 'Stacks & Queues');
    assert.equal(normalizeTopic('Unknown'), '');
    assert.equal(normalizeTopic(''), '');
    assert.equal(normalizeTopic(null), '');
  });

  it('filters by topic only', () => {
    const math = filterProblems(sampleProblems, { topic: 'Mathematics' });
    assert.deepEqual(math.map((p) => p.id), [2, 3, 4]);
  });

  it('combines topic and difficulty filters accurately', () => {
    const easyMath = filterProblems(sampleProblems, { difficulty: 'EASY', topic: 'Mathematics' });
    assert.deepEqual(easyMath.map((p) => p.id), [2, 3]);

    const medMath = filterProblems(sampleProblems, { difficulty: 'MEDIUM', topic: 'Mathematics' });
    assert.deepEqual(medMath.map((p) => p.id), [4]);

    const hardStrings = filterProblems(sampleProblems, { difficulty: 'HARD', topic: 'Strings' });
    assert.deepEqual(hardStrings, []);
  });

  it('combines search query, difficulty, and topic filters', () => {
    const res = filterProblems(sampleProblems, {
      searchQuery: 'even',
      difficulty: 'EASY',
      topic: 'Mathematics'
    });
    assert.deepEqual(res.map((p) => p.id), [3]);
  });

  it('defaults missing topic safely for backward compatibility', () => {
    const defaults = filterProblems(sampleProblems, { topic: DEFAULT_PROBLEM_TOPIC });
    assert.deepEqual(defaults.map((p) => p.id), [1, 6]);
  });

  it('searches case-insensitively by ID (#1 or 1), title, topic, and description', () => {
    assert.deepEqual(
      filterProblems(sampleProblems, { searchQuery: '#1' }).map((p) => p.id),
      [1]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { searchQuery: '1' }).map((p) => p.id),
      [1]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { searchQuery: '#11' }).map((p) => p.id),
      [11]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { searchQuery: 'hAsHiNg' }).map((p) => p.id),
      [11]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { searchQuery: 'MODULO' }).map((p) => p.id),
      [3]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { searchQuery: 'greeting' }).map((p) => p.id),
      [1]
    );
  });

  it('filters by solved status (ALL, SOLVED, ATTEMPTED, NEW) and combines with other filters', () => {
    assert.deepEqual(
      filterProblems(sampleProblems, { status: 'SOLVED', statusMap: sampleStatusMap }).map((p) => p.id),
      [1, 2]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { status: 'ATTEMPTED', statusMap: sampleStatusMap }).map((p) => p.id),
      [3, 11]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, { status: 'NEW', statusMap: sampleStatusMap }).map((p) => p.id),
      [4, 5, 6]
    );
    assert.deepEqual(
      filterProblems(sampleProblems, {
        searchQuery: 'math',
        difficulty: 'EASY',
        topic: 'Mathematics',
        status: 'ATTEMPTED',
        statusMap: sampleStatusMap
      }).map((p) => p.id),
      [3]
    );

    // When progress failed to load (statusMap null), catalog is not hidden.
    assert.equal(
      filterProblems(sampleProblems, { status: 'SOLVED', statusMap: null }).length,
      sampleProblems.length
    );
  });

  it('builds status map and counts only distinct solved published problems', () => {
    assert.equal(sampleStatusMap.get(1), 'SOLVED');
    assert.equal(sampleStatusMap.get(3), 'ATTEMPTED');
    assert.equal(sampleStatusMap.get(4), undefined);
    assert.equal(buildProblemStatusMap(null), null);

    // Problem #999 is not in sampleProblems so it must not inflate the count.
    assert.deepEqual(countSolvedProblems(sampleProblems, sampleStatusMap), {
      solved: 2,
      total: sampleProblems.length
    });
    assert.deepEqual(countSolvedProblems(sampleProblems, null), {
      solved: null,
      total: sampleProblems.length
    });
  });

  it('parses and builds catalog URL query parameters cleanly', () => {
    assert.deepEqual(
      parseCatalogQueryParams('?q=two&difficulty=medium&topic=hashing&status=attempted&sort=title-asc&page=2'),
      {
        searchQuery: 'two',
        difficulty: 'MEDIUM',
        topic: 'Hashing',
        status: 'ATTEMPTED',
        sort: 'title-asc',
        page: 2
      }
    );

    assert.deepEqual(
      parseCatalogQueryParams('?difficulty=invalid&topic=unknown&status=bogus&sort=random&page=-3'),
      {
        searchQuery: '',
        difficulty: 'ALL',
        topic: 'ALL',
        status: 'ALL',
        sort: DEFAULT_PROBLEM_SORT,
        page: 1
      }
    );

    assert.equal(
      buildCatalogQueryString({
        searchQuery: '  ',
        difficulty: 'ALL',
        topic: 'ALL',
        status: 'ALL',
        sort: DEFAULT_PROBLEM_SORT,
        page: 1
      }),
      ''
    );

    assert.equal(
      buildCatalogQueryString({
        searchQuery: ' #1 ',
        difficulty: 'EASY',
        topic: 'fundamentals',
        status: 'SOLVED',
        sort: 'difficulty-desc',
        page: 3
      }),
      '?q=%231&difficulty=EASY&topic=Fundamentals&status=SOLVED&sort=difficulty-desc&page=3'
    );
  });

  it('sorts problems cleanly across all supported sort options without mutating input', () => {
    assert.ok(PROBLEM_SORT_OPTIONS.some((option) => option.value === 'id-asc'));
    const originalOrder = sampleProblems.map((p) => p.id);

    assert.deepEqual(
      sortProblems(sampleProblems, 'id-asc').map((p) => p.id),
      [1, 2, 3, 4, 5, 6, 11]
    );
    assert.deepEqual(
      sortProblems(sampleProblems, 'id-desc').map((p) => p.id),
      [11, 6, 5, 4, 3, 2, 1]
    );
    assert.deepEqual(
      sortProblems(sampleProblems, 'title-asc').map((p) => p.title),
      [
        'Add Two Numbers',
        'Check Even or Odd',
        'Find the Largest of Three Numbers',
        'Hello World',
        'Legacy Problem Without Topic',
        'Reverse a String',
        'Two Sum'
      ]
    );
    assert.deepEqual(
      sortProblems(sampleProblems, 'title-desc').map((p) => p.title),
      [
        'Two Sum',
        'Reverse a String',
        'Legacy Problem Without Topic',
        'Hello World',
        'Find the Largest of Three Numbers',
        'Check Even or Odd',
        'Add Two Numbers'
      ]
    );
    assert.deepEqual(
      sortProblems(sampleProblems, 'difficulty-asc').map((p) => p.id),
      [1, 2, 3, 4, 5, 11, 6]
    );
    assert.deepEqual(
      sortProblems(sampleProblems, 'difficulty-desc').map((p) => p.id),
      [6, 4, 5, 11, 1, 2, 3]
    );
    assert.deepEqual(
      sortProblems(sampleProblems, 'status', sampleStatusMap).map((p) => p.id),
      [4, 5, 6, 3, 11, 1, 2]
    );
    // When statusMap is unavailable, falls back deterministically to ID ascending.
    assert.deepEqual(
      sortProblems(sampleProblems, 'status', null).map((p) => p.id),
      [1, 2, 3, 4, 5, 6, 11]
    );
    // Unknown sort falls back to default ID ascending.
    assert.deepEqual(
      sortProblems(sampleProblems, 'unknown').map((p) => p.id),
      [1, 2, 3, 4, 5, 6, 11]
    );
    // Original array order must remain intact.
    assert.deepEqual(sampleProblems.map((p) => p.id), originalOrder);
  });

  it('combines filtering, sorting, and pagination slicing accurately', () => {
    const filtered = filterProblems(sampleProblems, {
      difficulty: 'MEDIUM',
      statusMap: sampleStatusMap
    });
    const sorted = sortProblems(filtered, 'title-asc', sampleStatusMap);
    const page1 = sorted.slice(0, 2);
    const page2 = sorted.slice(2, 4);

    assert.deepEqual(page1.map((p) => p.title), ['Find the Largest of Three Numbers', 'Reverse a String']);
    assert.deepEqual(page2.map((p) => p.title), ['Two Sum']);
  });
});
