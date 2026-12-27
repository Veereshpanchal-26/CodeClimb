import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  formatRankLabel,
  getRankAccentTone,
  getSafeInitials,
  normalizeLeaderboardEntry,
  normalizeLeaderboardResponse
} from '../src/utils/leaderboard.js';
import { getStudentLeaderboard, getStudentLeaderboardMe } from '../src/services/api.js';
import { createRequestCache } from '../src/utils/requestCache.js';

describe('Student Leaderboard Utilities & API Helpers', () => {
  it('computes safe initials and rank tones without exposing missing fields', () => {
    assert.equal(getSafeInitials({ displayName: 'Alice Smith' }), 'AS');
    assert.equal(getSafeInitials({ displayName: 'bob' }), 'B');
    assert.equal(getSafeInitials({ initials: 'xy', displayName: 'Ignored Name' }), 'XY');
    assert.equal(getSafeInitials({}), 'S');

    assert.equal(getRankAccentTone(1), 'gold');
    assert.equal(getRankAccentTone(2), 'silver');
    assert.equal(getRankAccentTone(3), 'bronze');
    assert.equal(getRankAccentTone(4), 'default');
    assert.equal(formatRankLabel(1), '#1');
    assert.equal(formatRankLabel(0), '—');
  });

  it('normalizes empty leaderboard responses without fabricating rankings', () => {
    const empty = normalizeLeaderboardResponse(null);
    assert.deepEqual(empty.entries, []);
    assert.deepEqual(empty.topThree, []);
    assert.equal(empty.currentStudent, null);
    assert.equal(empty.totalStudents, 0);
    assert.equal(empty.totalPages, 0);
    assert.equal(empty.hasNext, false);
    assert.equal(empty.hasPrevious, false);
  });

  it('normalizes valid leaderboard entries and pagination metadata accurately', () => {
    const raw = {
      entries: [
        {
          rank: 1,
          displayName: 'Bob Jones',
          initials: 'BJ',
          hasProfilePhoto: true,
          totalSolved: 10,
          easySolved: 5,
          mediumSolved: 3,
          hardSolved: 2,
          currentUser: false
        },
        {
          rank: 2,
          displayName: 'Alice Smith',
          initials: 'AS',
          hasProfilePhoto: false,
          totalSolved: 8,
          easySolved: 4,
          mediumSolved: 3,
          hardSolved: 1,
          currentUser: true
        }
      ],
      topThree: [],
      currentStudent: { rank: 2, displayName: 'Alice Smith', totalSolved: 8, currentUser: true },
      page: 0,
      size: 20,
      totalStudents: 2,
      totalPages: 1,
      hasNext: false,
      hasPrevious: false
    };

    const normalized = normalizeLeaderboardResponse(raw);
    assert.equal(normalized.entries.length, 2);
    assert.equal(normalized.entries[0].rank, 1);
    assert.equal(normalized.entries[1].currentUser, true);
    assert.equal(normalized.currentStudent.rank, 2);
    assert.equal(normalizeLeaderboardEntry(null), null);
  });

  it('dispatches exact REST endpoints and supports session-isolated caching/retry', async () => {
    const calls = [];
    const authFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method });
      return { entries: [] };
    };

    await getStudentLeaderboard(authFetch, { page: 1, size: 20 });
    await getStudentLeaderboard(authFetch, { page: -3, size: 0 });
    await getStudentLeaderboardMe(authFetch);

    assert.deepEqual(calls, [
      { endpoint: '/api/student/leaderboard?page=1&size=20', method: 'GET' },
      { endpoint: '/api/student/leaderboard?page=0&size=20', method: 'GET' },
      { endpoint: '/api/student/leaderboard/me', method: 'GET' }
    ]);

    const cache = createRequestCache();
    let fetches = 0;
    await assert.rejects(
      () => cache.getOrFetch('1:1', 'leaderboard:0:20', async () => {
        fetches += 1;
        throw new Error('server error');
      }),
      /server error/
    );
    const recovered = await cache.getOrFetch('1:1', 'leaderboard:0:20', async () => {
      fetches += 1;
      return { totalStudents: 2 };
    });
    assert.equal(fetches, 2);
    assert.equal(recovered.totalStudents, 2);

    cache.clearAll();
    await cache.getOrFetch('2:2', 'leaderboard:0:20', async () => {
      fetches += 1;
      return { totalStudents: 0 };
    });
    assert.equal(fetches, 3);
  });
});
