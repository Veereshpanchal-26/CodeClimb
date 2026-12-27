import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  applyBookmarkToggle,
  buildBookmarkedProblemIdSet,
  formatBookmarkDate,
  isProblemBookmarked,
  normalizeBookmarkProblemId,
  resolveSessionBookmarkState
} from '../src/utils/bookmarks.js';
import {
  addStudentBookmark,
  getStudentBookmarkStatus,
  getStudentBookmarks,
  removeStudentBookmark
} from '../src/services/api.js';
import { createRequestCache } from '../src/utils/requestCache.js';

describe('Student Bookmarks Utilities & API Helpers', () => {
  const sampleBookmarks = [
    {
      problemId: 11,
      title: 'Two Sum',
      difficulty: 'Medium',
      topic: 'Hashing',
      bookmarkedAt: '2026-12-27T14:00:00'
    },
    {
      problemId: 1,
      title: 'Hello World',
      difficulty: 'Easy',
      topic: 'Fundamentals',
      bookmarkedAt: '2026-12-27T12:00:00'
    }
  ];

  it('normalizes valid positive integer problem IDs safely', () => {
    assert.equal(normalizeBookmarkProblemId(11), 11);
    assert.equal(normalizeBookmarkProblemId('7'), 7);
    assert.equal(normalizeBookmarkProblemId(0), null);
    assert.equal(normalizeBookmarkProblemId(-3), null);
    assert.equal(normalizeBookmarkProblemId('abc'), null);
    assert.equal(normalizeBookmarkProblemId(null), null);
  });

  it('builds bookmarked ID set and reports saved state accurately', () => {
    const ids = buildBookmarkedProblemIdSet(sampleBookmarks);
    assert.equal(isProblemBookmarked(ids, 11), true);
    assert.equal(isProblemBookmarked(ids, '1'), true);
    assert.equal(isProblemBookmarked(ids, 5), false);
    assert.equal(isProblemBookmarked(null, 1), false);
    assert.equal(buildBookmarkedProblemIdSet([]).size, 0);
  });

  it('adds and removes bookmarks without mutating input list and keeps newest first', () => {
    const originalIds = sampleBookmarks.map((b) => b.problemId);

    const added = applyBookmarkToggle(sampleBookmarks, {
      problemId: 13,
      bookmarked: true,
      bookmark: { problemId: 13, title: 'Maximum Subarray Sum' }
    });
    assert.deepEqual(added.map((b) => b.problemId), [13, 11, 1]);
    assert.deepEqual(sampleBookmarks.map((b) => b.problemId), originalIds);

    // Re-adding existing bookmark deduplicates and moves to top.
    const readded = applyBookmarkToggle(sampleBookmarks, {
      problemId: 1,
      bookmarked: true,
      bookmark: sampleBookmarks[1]
    });
    assert.deepEqual(readded.map((b) => b.problemId), [1, 11]);

    // Removing updates state cleanly for catalog, detail, workspace, and bookmarks views.
    const removed = applyBookmarkToggle(added, { problemId: 11, bookmarked: false });
    assert.deepEqual(removed.map((b) => b.problemId), [13, 1]);
    assert.equal(isProblemBookmarked(buildBookmarkedProblemIdSet(removed), 11), false);
  });

  it('isolates bookmark state strictly per authenticated sessionKey', () => {
    const aliceState = {
      sessionKey: '1:1',
      status: 'success',
      bookmarks: sampleBookmarks,
      error: ''
    };

    assert.equal(resolveSessionBookmarkState(aliceState, '1:1').bookmarks.length, 2);
    // Switching to Bob or logging out immediately hides Alice's bookmarks.
    assert.deepEqual(resolveSessionBookmarkState(aliceState, '2:2').bookmarks, []);
    assert.equal(resolveSessionBookmarkState(aliceState, '2:2').status, 'idle');
    assert.deepEqual(resolveSessionBookmarkState(aliceState, null).bookmarks, []);
  });

  it('formats bookmark timestamps safely', () => {
    assert.equal(formatBookmarkDate(''), '');
    assert.equal(formatBookmarkDate('invalid-date'), '');
    assert.ok(formatBookmarkDate('2026-12-27T14:00:00').length > 0);
  });

  it('dispatches exact REST endpoints via authFetch', async () => {
    const calls = [];
    const authFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method });
      return endpoint.endsWith('/status') ? { problemId: 11, bookmarked: true } : [];
    };

    await getStudentBookmarks(authFetch);
    await addStudentBookmark(authFetch, 11);
    await removeStudentBookmark(authFetch, 11);
    const status = await getStudentBookmarkStatus(authFetch, 11);

    assert.deepEqual(calls, [
      { endpoint: '/api/student/bookmarks', method: 'GET' },
      { endpoint: '/api/student/bookmarks/11', method: 'POST' },
      { endpoint: '/api/student/bookmarks/11', method: 'DELETE' },
      { endpoint: '/api/student/bookmarks/11/status', method: 'GET' }
    ]);
    assert.deepEqual(status, { problemId: 11, bookmarked: true });
  });

  it('deduplicates bookmark fetches and recovers cleanly on error + retry', async () => {
    const cache = createRequestCache();
    let fetches = 0;

    await assert.rejects(
      () => cache.getOrFetch('1:1', 'bookmarks', async () => {
        fetches += 1;
        throw new Error('network error');
      }),
      /network error/
    );

    const [r1, r2] = await Promise.all([
      cache.getOrFetch('1:1', 'bookmarks', async () => {
        fetches += 1;
        return sampleBookmarks;
      }),
      cache.getOrFetch('1:1', 'bookmarks', async () => {
        fetches += 1;
        return [];
      })
    ]);

    assert.equal(fetches, 2); // 1 failed + 1 deduplicated retry
    assert.deepEqual(r1, sampleBookmarks);
    assert.deepEqual(r2, sampleBookmarks);

    // Invalidating after logout prevents stale cross-user reuse.
    cache.clearAll();
    const bobResult = await cache.getOrFetch('2:2', 'bookmarks', async () => {
      fetches += 1;
      return [];
    });
    assert.equal(fetches, 3);
    assert.deepEqual(bobResult, []);
  });
});
