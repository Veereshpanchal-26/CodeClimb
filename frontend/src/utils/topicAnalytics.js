/**
 * Utilities for normalizing and presenting backend topic-wise performance analytics
 * returned by GET /api/student/dashboard-stats (Phase F.3.1).
 *
 * Strictly trusts the backend's `weak` boolean and `strengthLevel` values so the UI
 * never labels a topic as weak when the backend reports `weak === false`.
 */

import { PROBLEM_TOPICS } from './problemTopics.js';

export const STRENGTH_META = {
  STRONG: { label: 'Strong', tone: 'strong' },
  DEVELOPING: { label: 'Developing', tone: 'developing' },
  WEAK: { label: 'Needs Practice', tone: 'weak' },
  INSUFFICIENT_DATA: { label: 'More Data Needed', tone: 'insufficient' },
  NOT_ATTEMPTED: { label: 'Not Started', tone: 'unattempted' }
};

function toNonNegativeCount(value) {
  const num = Number(value);
  if (!Number.isFinite(num) || num < 0) return 0;
  return Math.floor(num);
}

function toSafeRate(value) {
  const num = Number(value);
  if (!Number.isFinite(num)) return 0;
  return Math.max(0, Math.min(100, Math.round(num * 10) / 10));
}

function createEmptyTopicEntry(topic) {
  return {
    topic,
    totalProblems: 0,
    distinctAttemptedProblems: 0,
    distinctSolvedProblems: 0,
    totalSubmissions: 0,
    acceptedSubmissions: 0,
    wrongAnswerSubmissions: 0,
    otherErrorSubmissions: 0,
    acceptanceRate: 0,
    weak: false,
    strengthLevel: 'NOT_ATTEMPTED'
  };
}

/**
 * Normalizes backend `stats.topicStats` into an ordered list containing all 12 canonical topics.
 * Missing topics or missing payloads safely fall back to NOT_ATTEMPTED / weak = false.
 *
 * @param {Object|null|undefined} stats - StudentDashboardStatsResponse payload
 * @returns {Array<Object>}
 */
export function normalizeTopicStats(stats) {
  const rawList = Array.isArray(stats?.topicStats) ? stats.topicStats : [];
  const byLowerName = new Map();

  for (const item of rawList) {
    if (!item || typeof item !== 'object' || typeof item.topic !== 'string') continue;
    const key = item.topic.trim().toLowerCase();
    if (!key) continue;
    byLowerName.set(key, item);
  }

  return PROBLEM_TOPICS.map((canonicalTopic) => {
    const raw = byLowerName.get(canonicalTopic.toLowerCase());
    if (!raw) {
      return createEmptyTopicEntry(canonicalTopic);
    }

    const totalProblems = toNonNegativeCount(raw.totalProblems);
    const distinctAttemptedProblems = toNonNegativeCount(raw.distinctAttemptedProblems);
    const distinctSolvedProblems = toNonNegativeCount(raw.distinctSolvedProblems);
    const totalSubmissions = toNonNegativeCount(raw.totalSubmissions);
    const acceptedSubmissions = toNonNegativeCount(raw.acceptedSubmissions);
    const wrongAnswerSubmissions = toNonNegativeCount(raw.wrongAnswerSubmissions);
    const otherErrorSubmissions = toNonNegativeCount(raw.otherErrorSubmissions);
    const isWeak = raw.weak === true;

    let strengthLevel = typeof raw.strengthLevel === 'string'
      ? raw.strengthLevel.trim().toUpperCase()
      : '';
    if (!Object.prototype.hasOwnProperty.call(STRENGTH_META, strengthLevel)) {
      strengthLevel = distinctAttemptedProblems === 0 ? 'NOT_ATTEMPTED' : 'INSUFFICIENT_DATA';
    }
    if (!isWeak && strengthLevel === 'WEAK') {
      strengthLevel = 'DEVELOPING';
    }

    return {
      topic: canonicalTopic,
      totalProblems,
      distinctAttemptedProblems,
      distinctSolvedProblems,
      totalSubmissions,
      acceptedSubmissions,
      wrongAnswerSubmissions,
      otherErrorSubmissions,
      acceptanceRate: toSafeRate(raw.acceptanceRate),
      weak: isWeak,
      strengthLevel
    };
  });
}

/**
 * Returns the ordered list of weak topic names strictly from entries where `weak === true`.
 * Preserves backend `stats.weakTopics` order when present.
 *
 * @param {Array<Object>} topicItems - Output of normalizeTopicStats()
 * @param {Array<string>|null|undefined} rawWeakTopics - Backend stats.weakTopics array
 * @returns {Array<string>}
 */
export function getWeakTopics(topicItems, rawWeakTopics) {
  if (!Array.isArray(topicItems)) return [];
  const weakSet = new Set(
    topicItems.filter((item) => item?.weak === true).map((item) => item.topic)
  );
  if (weakSet.size === 0) return [];

  const ordered = [];
  if (Array.isArray(rawWeakTopics)) {
    for (const name of rawWeakTopics) {
      if (typeof name !== 'string') continue;
      const match = PROBLEM_TOPICS.find((t) => t.toLowerCase() === name.trim().toLowerCase());
      if (match && weakSet.has(match) && !ordered.includes(match)) {
        ordered.push(match);
      }
    }
  }
  for (const item of topicItems) {
    if (weakSet.has(item.topic) && !ordered.includes(item.topic)) {
      ordered.push(item.topic);
    }
  }
  return ordered;
}

/**
 * Maps a backend strengthLevel + weak flag into a clear display label and CSS tone.
 */
export function getStrengthMeta(strengthLevel, isWeak = false) {
  const key = typeof strengthLevel === 'string' ? strengthLevel.trim().toUpperCase() : '';
  if (isWeak !== true && key === 'WEAK') {
    return STRENGTH_META.DEVELOPING;
  }
  if (Object.prototype.hasOwnProperty.call(STRENGTH_META, key)) {
    return STRENGTH_META[key];
  }
  return STRENGTH_META.NOT_ATTEMPTED;
}

/**
 * Calculates a safe clamped 0..100 integer progress percentage.
 */
export function getSolveProgressPercent(solved, total) {
  const safeTotal = toNonNegativeCount(total);
  if (safeTotal <= 0) return 0;
  const safeSolved = toNonNegativeCount(solved);
  return Math.max(0, Math.min(100, Math.round((safeSolved / safeTotal) * 100)));
}

/**
 * Formats acceptance rate cleanly; shows '—' when there are no completed submissions yet.
 */
export function formatAcceptanceRate(item) {
  if (!item) return '—';
  const completed = toNonNegativeCount(item.acceptedSubmissions)
    + toNonNegativeCount(item.wrongAnswerSubmissions)
    + toNonNegativeCount(item.otherErrorSubmissions);
  if (item.strengthLevel === 'NOT_ATTEMPTED' || completed === 0) {
    return '—';
  }
  const rate = toSafeRate(item.acceptanceRate);
  return `${Number.isInteger(rate) ? rate : rate.toFixed(1)}%`;
}

/**
 * Resolves the UI state of the topic analytics panel.
 */
export function getTopicAnalyticsViewState({ isLoading = false, error = null, topicItems = [] } = {}) {
  if (isLoading) return 'loading';
  if (error) return 'error';
  if (!Array.isArray(topicItems) || topicItems.length === 0) return 'empty';
  const hasAnyAttempt = topicItems.some((item) => item.distinctAttemptedProblems > 0 || item.totalSubmissions > 0);
  return hasAnyAttempt ? 'ready' : 'empty';
}
