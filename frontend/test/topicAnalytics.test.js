import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { PROBLEM_TOPICS } from '../src/utils/problemTopics.js';
import { getStudentDashboardStats } from '../src/services/api.js';
import {
  formatAcceptanceRate,
  getSolveProgressPercent,
  getStrengthMeta,
  getTopicAnalyticsViewState,
  getWeakTopics,
  normalizeTopicStats
} from '../src/utils/topicAnalytics.js';

describe('Topic-Wise Performance Analytics Utilities', () => {
  it('returns all 12 canonical topics in order even when topicStats payload is missing', () => {
    const normalized = normalizeTopicStats(null);

    assert.equal(normalized.length, 12);
    assert.deepEqual(normalized.map((item) => item.topic), PROBLEM_TOPICS);
    for (const item of normalized) {
      assert.equal(item.totalProblems, 0);
      assert.equal(item.distinctAttemptedProblems, 0);
      assert.equal(item.distinctSolvedProblems, 0);
      assert.equal(item.acceptanceRate, 0);
      assert.equal(item.weak, false);
      assert.equal(item.strengthLevel, 'NOT_ATTEMPTED');
    }
    assert.deepEqual(getWeakTopics(normalized, undefined), []);
  });

  it('merges partial backend topicStats and keeps missing topics as NOT_ATTEMPTED', () => {
    const normalized = normalizeTopicStats({
      topicStats: [
        {
          topic: 'Graphs',
          totalProblems: 2,
          distinctAttemptedProblems: 2,
          distinctSolvedProblems: 0,
          totalSubmissions: 3,
          acceptedSubmissions: 0,
          wrongAnswerSubmissions: 2,
          otherErrorSubmissions: 1,
          acceptanceRate: 0.0,
          weak: true,
          strengthLevel: 'WEAK'
        },
        {
          topic: 'Arrays',
          totalProblems: 3,
          distinctAttemptedProblems: 2,
          distinctSolvedProblems: 2,
          totalSubmissions: 4,
          acceptedSubmissions: 3,
          wrongAnswerSubmissions: 1,
          otherErrorSubmissions: 0,
          acceptanceRate: 75.0,
          weak: false,
          strengthLevel: 'STRONG'
        }
      ],
      weakTopics: ['Graphs']
    });

    assert.equal(normalized.length, 12);
    const graphs = normalized.find((item) => item.topic === 'Graphs');
    const arrays = normalized.find((item) => item.topic === 'Arrays');
    const sorting = normalized.find((item) => item.topic === 'Sorting');

    assert.equal(graphs.weak, true);
    assert.equal(graphs.strengthLevel, 'WEAK');
    assert.equal(graphs.totalSubmissions, 3);
    assert.equal(arrays.weak, false);
    assert.equal(arrays.strengthLevel, 'STRONG');
    assert.equal(arrays.acceptanceRate, 75);
    assert.equal(sorting.strengthLevel, 'NOT_ATTEMPTED');
    assert.equal(sorting.weak, false);
  });

  it('never marks or labels a topic as weak when backend reports weak=false', () => {
    const normalized = normalizeTopicStats({
      topicStats: [
        {
          topic: 'Recursion',
          totalProblems: 1,
          distinctAttemptedProblems: 1,
          distinctSolvedProblems: 0,
          totalSubmissions: 3,
          acceptedSubmissions: 0,
          wrongAnswerSubmissions: 3,
          otherErrorSubmissions: 0,
          acceptanceRate: 0,
          weak: false,
          strengthLevel: 'WEAK'
        }
      ],
      weakTopics: ['Recursion']
    });

    const recursion = normalized.find((item) => item.topic === 'Recursion');
    assert.equal(recursion.weak, false);
    assert.notEqual(recursion.strengthLevel, 'WEAK');
    assert.deepEqual(getWeakTopics(normalized, ['Recursion']), []);
    assert.notEqual(getStrengthMeta('WEAK', false).tone, 'weak');
  });

  it('preserves backend weakTopics ordering for genuinely weak topics', () => {
    const normalized = normalizeTopicStats({
      topicStats: [
        {
          topic: 'Dynamic Programming',
          totalProblems: 3,
          distinctAttemptedProblems: 2,
          distinctSolvedProblems: 1,
          totalSubmissions: 3,
          acceptedSubmissions: 1,
          wrongAnswerSubmissions: 2,
          otherErrorSubmissions: 0,
          acceptanceRate: 33.3,
          weak: true,
          strengthLevel: 'WEAK'
        },
        {
          topic: 'Graphs',
          totalProblems: 2,
          distinctAttemptedProblems: 2,
          distinctSolvedProblems: 0,
          totalSubmissions: 4,
          acceptedSubmissions: 0,
          wrongAnswerSubmissions: 3,
          otherErrorSubmissions: 1,
          acceptanceRate: 0.0,
          weak: true,
          strengthLevel: 'WEAK'
        }
      ],
      weakTopics: ['Graphs', 'Dynamic Programming']
    });

    assert.deepEqual(
      getWeakTopics(normalized, ['Graphs', 'Dynamic Programming']),
      ['Graphs', 'Dynamic Programming']
    );
  });

  it('formats strength metadata and acceptance rates accurately for NOT_ATTEMPTED and INSUFFICIENT_DATA', () => {
    assert.deepEqual(getStrengthMeta('NOT_ATTEMPTED', false), { label: 'Not Started', tone: 'unattempted' });
    assert.deepEqual(getStrengthMeta('INSUFFICIENT_DATA', false), { label: 'More Data Needed', tone: 'insufficient' });
    assert.deepEqual(getStrengthMeta('WEAK', true), { label: 'Needs Practice', tone: 'weak' });
    assert.deepEqual(getStrengthMeta('DEVELOPING', false), { label: 'Developing', tone: 'developing' });
    assert.deepEqual(getStrengthMeta('STRONG', false), { label: 'Strong', tone: 'strong' });

    assert.equal(formatAcceptanceRate({
      strengthLevel: 'NOT_ATTEMPTED',
      acceptedSubmissions: 0,
      wrongAnswerSubmissions: 0,
      otherErrorSubmissions: 0,
      acceptanceRate: 0
    }), '—');

    assert.equal(formatAcceptanceRate({
      strengthLevel: 'INSUFFICIENT_DATA',
      acceptedSubmissions: 0,
      wrongAnswerSubmissions: 2,
      otherErrorSubmissions: 0,
      acceptanceRate: 0
    }), '0%');

    assert.equal(formatAcceptanceRate({
      strengthLevel: 'INSUFFICIENT_DATA',
      acceptedSubmissions: 0,
      wrongAnswerSubmissions: 0,
      otherErrorSubmissions: 0,
      acceptanceRate: 0
    }), '—');

    assert.equal(formatAcceptanceRate({
      strengthLevel: 'DEVELOPING',
      acceptedSubmissions: 2,
      wrongAnswerSubmissions: 1,
      otherErrorSubmissions: 0,
      acceptanceRate: 66.7
    }), '66.7%');
  });

  it('computes safe clamped solve progress percentages', () => {
    assert.equal(getSolveProgressPercent(0, 0), 0);
    assert.equal(getSolveProgressPercent(2, 4), 50);
    assert.equal(getSolveProgressPercent(1, 3), 33);
    assert.equal(getSolveProgressPercent(5, 3), 100);
    assert.equal(getSolveProgressPercent(-1, 3), 0);
  });

  it('resolves loading, error, empty, and ready view states', () => {
    const emptyItems = normalizeTopicStats({});
    const readyItems = normalizeTopicStats({
      topicStats: [{
        topic: 'Hashing',
        totalProblems: 2,
        distinctAttemptedProblems: 1,
        distinctSolvedProblems: 1,
        totalSubmissions: 1,
        acceptedSubmissions: 1,
        wrongAnswerSubmissions: 0,
        otherErrorSubmissions: 0,
        acceptanceRate: 100,
        weak: false,
        strengthLevel: 'INSUFFICIENT_DATA'
      }]
    });

    assert.equal(getTopicAnalyticsViewState({ isLoading: true, topicItems: readyItems }), 'loading');
    assert.equal(getTopicAnalyticsViewState({ isLoading: false, error: 'Network error', topicItems: readyItems }), 'error');
    assert.equal(getTopicAnalyticsViewState({ isLoading: false, error: null, topicItems: emptyItems }), 'empty');
    assert.equal(getTopicAnalyticsViewState({ isLoading: false, error: null, topicItems: readyItems }), 'ready');
  });

  it('preserves topicStats and weakTopics returned by getStudentDashboardStats', async () => {
    const mockAuthFetch = async (url, options) => {
      assert.equal(url, '/api/student/dashboard-stats');
      assert.equal(options.method, 'GET');
      return {
        totalProblems: 25,
        distinctProblemsSolved: 2,
        topicStats: [
          {
            topic: 'Arrays',
            totalProblems: 3,
            distinctAttemptedProblems: 2,
            distinctSolvedProblems: 2,
            totalSubmissions: 4,
            acceptedSubmissions: 3,
            wrongAnswerSubmissions: 1,
            otherErrorSubmissions: 0,
            acceptanceRate: 75.0,
            weak: false,
            strengthLevel: 'STRONG'
          }
        ],
        weakTopics: []
      };
    };

    const stats = await getStudentDashboardStats(mockAuthFetch);
    const items = normalizeTopicStats(stats);
    assert.equal(items.length, 12);
    assert.equal(items.find((item) => item.topic === 'Arrays').strengthLevel, 'STRONG');
    assert.deepEqual(getWeakTopics(items, stats.weakTopics), []);
  });
});
