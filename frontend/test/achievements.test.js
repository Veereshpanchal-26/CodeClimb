import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import {
  ACHIEVEMENT_CATEGORIES,
  filterAchievementsByCategory,
  formatAchievementDate,
  getAchievementProgressText,
  getCategoryLabel,
  normalizeAchievement,
  normalizeAchievementsResponse,
  normalizeAchievementsSummary
} from '../src/utils/achievements.js';
import {
  getStudentAchievements,
  getStudentAchievementsProgress,
  getStudentAchievementsSummary
} from '../src/services/api.js';
import { createRequestCache } from '../src/utils/requestCache.js';

describe('achievements utility helpers', () => {
  it('normalizes an empty or null response safely without throwing', () => {
    const empty = normalizeAchievementsResponse(null);
    assert.equal(empty.summary.totalBadges, 0);
    assert.equal(empty.summary.earnedBadges, 0);
    assert.equal(empty.summary.lockedBadges, 0);
    assert.equal(empty.summary.completionPercentage, 0);
    assert.deepEqual(empty.earned, []);
    assert.deepEqual(empty.locked, []);
    assert.deepEqual(empty.achievements, []);
    for (const cat of ACHIEVEMENT_CATEGORIES) {
      assert.equal(empty.summary.earnedByCategory[cat], 0);
    }
  });

  it('normalizes earned and locked achievements, clamping progress and preserving earnedAt only when earned', () => {
    const earned = normalizeAchievement({
      code: 'FIRST_SOLVE',
      title: 'First Solve',
      description: 'Solve 1 problem.',
      category: 'milestones',
      icon: '🎯',
      earned: true,
      currentProgress: 5,
      target: 1,
      progressPercentage: 100,
      earnedAt: '2026-04-01T10:00:00'
    });
    assert.equal(earned.category, 'MILESTONES');
    assert.equal(earned.currentProgress, 1);
    assert.equal(earned.progressPercentage, 100);
    assert.equal(earned.earnedAt, '2026-04-01T10:00:00');

    const locked = normalizeAchievement({
      code: 'SOLVE_50',
      title: '50 Problems Solved',
      description: 'Solve 50 problems.',
      category: 'MILESTONES',
      earned: false,
      currentProgress: 25,
      target: 50,
      earnedAt: '2026-04-01T10:00:00'
    });
    assert.equal(locked.earned, false);
    assert.equal(locked.currentProgress, 25);
    assert.equal(locked.progressPercentage, 50);
    assert.equal(locked.earnedAt, null);
  });

  it('computes summary defaults cleanly when partial payload is given', () => {
    const summary = normalizeAchievementsSummary({
      totalBadges: 17,
      earnedBadges: 3,
      earnedByCategory: { MILESTONES: 1, DIFFICULTY: 2 }
    });
    assert.equal(summary.lockedBadges, 14);
    assert.equal(summary.completionPercentage, 18);
    assert.equal(summary.earnedByCategory.MILESTONES, 1);
    assert.equal(summary.earnedByCategory.DIFFICULTY, 2);
    assert.equal(summary.earnedByCategory.CONSISTENCY, 0);
  });

  it('filters achievements by category case-insensitively and returns all for ALL', () => {
    const items = [
      { code: 'A', category: 'MILESTONES' },
      { code: 'B', category: 'DIFFICULTY' },
      { code: 'C', category: 'LEARNING' }
    ];
    assert.equal(filterAchievementsByCategory(items, 'ALL').length, 3);
    assert.deepEqual(
      filterAchievementsByCategory(items, 'difficulty').map((x) => x.code),
      ['B']
    );
    assert.deepEqual(filterAchievementsByCategory(items, 'TOPICS'), []);
  });

  it('formats progress text, category labels, and earned dates safely', () => {
    assert.equal(getAchievementProgressText({ currentProgress: 3, target: 12 }), '3 / 12');
    assert.equal(getAchievementProgressText({ currentProgress: 99, target: 10 }), '10 / 10');
    assert.equal(getAchievementProgressText(null), '0 / 1');
    assert.equal(getCategoryLabel('LEARNING'), 'Learning');
    assert.equal(getCategoryLabel('ALL'), 'All');
    assert.equal(formatAchievementDate(null), null);
    assert.equal(formatAchievementDate('invalid-date'), null);
    assert.match(formatAchievementDate('2026-04-01T10:00:00'), /Apr\s+1,\s+2026/);
  });
});

describe('achievements API dispatch and session-isolated caching', () => {
  it('calls the exact GET endpoints through authFetch', async () => {
    const calls = [];
    const mockAuthFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method });
      return { ok: true };
    };

    await getStudentAchievements(mockAuthFetch);
    await getStudentAchievementsSummary(mockAuthFetch);
    await getStudentAchievementsProgress(mockAuthFetch);

    assert.deepEqual(calls, [
      { endpoint: '/api/student/achievements', method: 'GET' },
      { endpoint: '/api/student/achievements/summary', method: 'GET' },
      { endpoint: '/api/student/achievements/progress', method: 'GET' }
    ]);
  });

  it('deduplicates concurrent achievement requests per session and isolates across sessions', async () => {
    const cache = createRequestCache();
    let count = 0;
    const loader = async () => {
      count += 1;
      await Promise.resolve();
      return { earnedBadges: count };
    };

    const [a1, a2] = await Promise.all([
      cache.getOrFetch('user-1:1', 'student-achievements', loader),
      cache.getOrFetch('user-1:1', 'student-achievements', loader)
    ]);
    assert.equal(count, 1);
    assert.equal(a1.earnedBadges, 1);
    assert.equal(a2.earnedBadges, 1);

    const b1 = await cache.getOrFetch('user-2:1', 'student-achievements', loader);
    assert.equal(count, 2);
    assert.equal(b1.earnedBadges, 2);

    const aForced = await cache.getOrFetch('user-1:1', 'student-achievements', loader, { force: true });
    assert.equal(count, 3);
    assert.equal(aForced.earnedBadges, 3);
  });
});
