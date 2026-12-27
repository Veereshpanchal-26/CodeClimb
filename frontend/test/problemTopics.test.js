import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  DEFAULT_PROBLEM_TOPIC,
  PROBLEM_TOPICS,
  buildCatalogQueryString,
  buildProblemStatusMap,
  countSolvedProblems,
  filterProblems,
  normalizeTopic,
  parseCatalogQueryParams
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
      parseCatalogQueryParams('?q=two&difficulty=medium&topic=hashing&status=attempted&page=2'),
      {
        searchQuery: 'two',
        difficulty: 'MEDIUM',
        topic: 'Hashing',
        status: 'ATTEMPTED',
        page: 2
      }
    );

    assert.deepEqual(
      parseCatalogQueryParams('?difficulty=invalid&topic=unknown&status=bogus&page=-3'),
      {
        searchQuery: '',
        difficulty: 'ALL',
        topic: 'ALL',
        status: 'ALL',
        page: 1
      }
    );

    assert.equal(
      buildCatalogQueryString({
        searchQuery: '  ',
        difficulty: 'ALL',
        topic: 'ALL',
        status: 'ALL',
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
        page: 3
      }),
      '?q=%231&difficulty=EASY&topic=Fundamentals&status=SOLVED&page=3'
    );
  });
});
