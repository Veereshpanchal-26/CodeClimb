/**
 * Shared controlled topic vocabulary, filtering, progress, and URL query helpers
 * for CodeClimb problems.
 * Kept aligned with backend Problem.ALLOWED_TOPICS and V6__add_problem_topic.sql.
 */

export const DEFAULT_PROBLEM_TOPIC = 'Fundamentals';

export const PROBLEM_TOPICS = [
  'Fundamentals',
  'Mathematics',
  'Arrays',
  'Strings',
  'Hashing',
  'Searching',
  'Sorting',
  'Stacks & Queues',
  'Recursion',
  'Dynamic Programming',
  'Graphs',
  'Matrices'
];

export const PROBLEM_DIFFICULTIES = ['ALL', 'EASY', 'MEDIUM', 'HARD'];

export const PROBLEM_STATUSES = ['ALL', 'SOLVED', 'ATTEMPTED', 'NEW'];

export const DEFAULT_PROBLEM_SORT = 'id-asc';

export const PROBLEM_SORT_OPTIONS = [
  { value: 'id-asc', label: 'Default (ID: Low → High)' },
  { value: 'id-desc', label: 'ID: High → Low' },
  { value: 'title-asc', label: 'Title: A–Z' },
  { value: 'title-desc', label: 'Title: Z–A' },
  { value: 'difficulty-asc', label: 'Difficulty: Easy → Hard' },
  { value: 'difficulty-desc', label: 'Difficulty: Hard → Easy' },
  { value: 'status', label: 'Status: New → Solved' }
];

const PROBLEM_SORT_VALUES = new Set(PROBLEM_SORT_OPTIONS.map((option) => option.value));

const DIFFICULTY_RANK = {
  EASY: 0,
  MEDIUM: 1,
  HARD: 2
};

const STATUS_RANK = {
  NEW: 0,
  ATTEMPTED: 1,
  SOLVED: 2
};

export const DEFAULT_CATALOG_FILTERS = {
  searchQuery: '',
  difficulty: 'ALL',
  topic: 'ALL',
  status: 'ALL',
  sort: DEFAULT_PROBLEM_SORT,
  page: 1
};

/**
 * Normalizes a topic string to its canonical value in PROBLEM_TOPICS.
 * Returns empty string if missing or not a recognized topic.
 */
export function normalizeTopic(value) {
  if (typeof value !== 'string') return '';
  const trimmed = value.trim();
  if (!trimmed) return '';
  const match = PROBLEM_TOPICS.find(
    (topic) => topic.toLowerCase() === trimmed.toLowerCase()
  );
  return match || '';
}

/**
 * Builds a Map<number, 'SOLVED' | 'ATTEMPTED'> from a student's submission history.
 * A problem is SOLVED if any submission has status ACCEPTED; otherwise ATTEMPTED.
 */
export function buildProblemStatusMap(submissions) {
  if (!Array.isArray(submissions)) {
    return null;
  }

  const map = new Map();
  for (const submission of submissions) {
    if (!submission || submission.problemId == null) continue;
    const numericId = Number(submission.problemId);
    if (!Number.isInteger(numericId) || numericId <= 0) continue;

    const rawStatus = String(submission.status || '').trim().toUpperCase();
    const isAccepted = rawStatus === 'ACCEPTED';
    const current = map.get(numericId);

    if (isAccepted) {
      map.set(numericId, 'SOLVED');
    } else if (current !== 'SOLVED') {
      map.set(numericId, 'ATTEMPTED');
    }
  }
  return map;
}

/**
 * Counts distinct solved problems against the currently published problem list.
 * Attempted problems are never counted as solved.
 * Returns { solved: null, total } when statusMap is unavailable.
 */
export function countSolvedProblems(problems, statusMap) {
  const total = Array.isArray(problems) ? problems.length : 0;
  if (!(statusMap instanceof Map) || !Array.isArray(problems)) {
    return { solved: null, total };
  }

  let solved = 0;
  const seenIds = new Set();
  for (const problem of problems) {
    const numericId = Number(problem?.id);
    if (!Number.isInteger(numericId) || numericId <= 0 || seenIds.has(numericId)) {
      continue;
    }
    seenIds.add(numericId);
    if (statusMap.get(numericId) === 'SOLVED') {
      solved += 1;
    }
  }

  return { solved, total: seenIds.size };
}

/**
 * Filters a problem list by search query (title, #ID/ID, topic, description),
 * difficulty, topic, and solved status together.
 *
 * When statusMap is unavailable (null/undefined), status filtering is skipped so
 * the catalog is never hidden solely because progress failed to load.
 */
export function filterProblems(
  problems,
  { searchQuery = '', difficulty = 'ALL', topic = 'ALL', status = 'ALL', statusMap = null } = {}
) {
  if (!Array.isArray(problems)) return [];
  const rawQuery = String(searchQuery || '').trim().toLowerCase();
  const idQuery = rawQuery.startsWith('#') ? rawQuery.slice(1).trim() : rawQuery;
  const isNumericIdQuery = /^\d+$/.test(idQuery);
  const normalizedDifficulty = String(difficulty || 'ALL').trim().toUpperCase();
  const normalizedTopicFilter = String(topic || 'ALL').trim().toLowerCase();
  const normalizedStatus = String(status || 'ALL').trim().toUpperCase();

  return problems.filter((problem) => {
    const problemTopic = String(problem?.topic || DEFAULT_PROBLEM_TOPIC).trim().toLowerCase();
    const matchesSearch = !rawQuery
      || String(problem?.title || '').toLowerCase().includes(rawQuery)
      || (isNumericIdQuery && String(problem?.id ?? '') === idQuery)
      || problemTopic.includes(rawQuery)
      || String(problem?.description || '').toLowerCase().includes(rawQuery);

    const matchesDifficulty =
      normalizedDifficulty === 'ALL' ||
      String(problem?.difficulty || '').trim().toUpperCase() === normalizedDifficulty;

    const matchesTopic =
      normalizedTopicFilter === 'all' ||
      problemTopic === normalizedTopicFilter;

    let matchesStatus = true;
    if (normalizedStatus !== 'ALL' && statusMap instanceof Map) {
      const problemStatus = statusMap.get(Number(problem?.id)) || 'NEW';
      matchesStatus = problemStatus === normalizedStatus;
    }

    return matchesSearch && matchesDifficulty && matchesTopic && matchesStatus;
  });
}

function compareNumericIds(a, b) {
  const idA = Number(a?.id);
  const idB = Number(b?.id);
  const validA = Number.isFinite(idA) ? idA : Number.MAX_SAFE_INTEGER;
  const validB = Number.isFinite(idB) ? idB : Number.MAX_SAFE_INTEGER;
  return validA - validB;
}

/**
 * Returns a new array of problems sorted according to the selected sort option.
 * Uses numeric ID ascending as a deterministic tie-breaker.
 */
export function sortProblems(problems, sortBy = DEFAULT_PROBLEM_SORT, statusMap = null) {
  if (!Array.isArray(problems)) return [];
  const normalizedSort = PROBLEM_SORT_VALUES.has(sortBy) ? sortBy : DEFAULT_PROBLEM_SORT;

  return [...problems].sort((a, b) => {
    switch (normalizedSort) {
      case 'id-desc':
        return compareNumericIds(b, a);
      case 'title-asc': {
        const cmp = String(a?.title || '').localeCompare(String(b?.title || ''), undefined, {
          sensitivity: 'base'
        });
        return cmp !== 0 ? cmp : compareNumericIds(a, b);
      }
      case 'title-desc': {
        const cmp = String(b?.title || '').localeCompare(String(a?.title || ''), undefined, {
          sensitivity: 'base'
        });
        return cmp !== 0 ? cmp : compareNumericIds(a, b);
      }
      case 'difficulty-asc': {
        const rankA = DIFFICULTY_RANK[String(a?.difficulty || '').trim().toUpperCase()] ?? 3;
        const rankB = DIFFICULTY_RANK[String(b?.difficulty || '').trim().toUpperCase()] ?? 3;
        return rankA !== rankB ? rankA - rankB : compareNumericIds(a, b);
      }
      case 'difficulty-desc': {
        const rankA = DIFFICULTY_RANK[String(a?.difficulty || '').trim().toUpperCase()] ?? 3;
        const rankB = DIFFICULTY_RANK[String(b?.difficulty || '').trim().toUpperCase()] ?? 3;
        if (rankA === 3 || rankB === 3) {
          return rankA !== rankB ? rankA - rankB : compareNumericIds(a, b);
        }
        return rankA !== rankB ? rankB - rankA : compareNumericIds(a, b);
      }
      case 'status': {
        if (!(statusMap instanceof Map)) {
          return compareNumericIds(a, b);
        }
        const statusA = statusMap.get(Number(a?.id)) || 'NEW';
        const statusB = statusMap.get(Number(b?.id)) || 'NEW';
        const rankA = STATUS_RANK[statusA] ?? 0;
        const rankB = STATUS_RANK[statusB] ?? 0;
        return rankA !== rankB ? rankA - rankB : compareNumericIds(a, b);
      }
      case 'id-asc':
      default:
        return compareNumericIds(a, b);
    }
  });
}

/**
 * Parses catalog filter state from a URL search string (e.g. window.location.search).
 * Unknown or invalid values fall back safely to defaults.
 */
export function parseCatalogQueryParams(searchString = '') {
  const params = new URLSearchParams(typeof searchString === 'string' ? searchString : '');

  const searchQuery = params.get('q') || '';

  const rawDifficulty = String(params.get('difficulty') || 'ALL').trim().toUpperCase();
  const difficulty = PROBLEM_DIFFICULTIES.includes(rawDifficulty) ? rawDifficulty : 'ALL';

  const rawTopic = params.get('topic') || 'ALL';
  const normalizedTopic = normalizeTopic(rawTopic);
  const topic = rawTopic.trim().toUpperCase() === 'ALL'
    ? 'ALL'
    : (normalizedTopic || 'ALL');

  const rawStatus = String(params.get('status') || 'ALL').trim().toUpperCase();
  const status = PROBLEM_STATUSES.includes(rawStatus) ? rawStatus : 'ALL';

  const rawSort = String(params.get('sort') || DEFAULT_PROBLEM_SORT).trim().toLowerCase();
  const sort = PROBLEM_SORT_VALUES.has(rawSort) ? rawSort : DEFAULT_PROBLEM_SORT;

  const rawPage = Number(params.get('page'));
  const page = Number.isInteger(rawPage) && rawPage > 0 ? rawPage : 1;

  return { searchQuery, difficulty, topic, status, sort, page };
}

/**
 * Serializes catalog filter state into a clean URL query string.
 * Default values are omitted so unfiltered /problems stays clean.
 */
export function buildCatalogQueryString({
  searchQuery = '',
  difficulty = 'ALL',
  topic = 'ALL',
  status = 'ALL',
  sort = DEFAULT_PROBLEM_SORT,
  page = 1
} = {}) {
  const params = new URLSearchParams();

  const trimmedQuery = typeof searchQuery === 'string' ? searchQuery.trim() : '';
  if (trimmedQuery) {
    params.set('q', trimmedQuery);
  }

  const normalizedDifficulty = String(difficulty || 'ALL').trim().toUpperCase();
  if (normalizedDifficulty !== 'ALL' && PROBLEM_DIFFICULTIES.includes(normalizedDifficulty)) {
    params.set('difficulty', normalizedDifficulty);
  }

  const normalizedTopic = String(topic || 'ALL').trim().toUpperCase() === 'ALL'
    ? 'ALL'
    : normalizeTopic(topic);
  if (normalizedTopic && normalizedTopic !== 'ALL') {
    params.set('topic', normalizedTopic);
  }

  const normalizedStatus = String(status || 'ALL').trim().toUpperCase();
  if (normalizedStatus !== 'ALL' && PROBLEM_STATUSES.includes(normalizedStatus)) {
    params.set('status', normalizedStatus);
  }

  const normalizedSort = String(sort || DEFAULT_PROBLEM_SORT).trim().toLowerCase();
  if (normalizedSort !== DEFAULT_PROBLEM_SORT && PROBLEM_SORT_VALUES.has(normalizedSort)) {
    params.set('sort', normalizedSort);
  }

  const numericPage = Number(page);
  if (Number.isInteger(numericPage) && numericPage > 1) {
    params.set('page', String(numericPage));
  }

  const query = params.toString();
  return query ? `?${query}` : '';
}
