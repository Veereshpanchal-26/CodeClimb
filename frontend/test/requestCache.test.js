import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { createRequestCache } from '../src/utils/requestCache.js';

function createDeferred() {
  let resolve;
  let reject;
  const promise = new Promise((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

describe('Session-Scoped Request Cache & Deduplication', () => {
  it('deduplicates concurrent in-flight requests for the same session and resource', async () => {
    const cache = createRequestCache();
    const deferred = createDeferred();
    let calls = 0;

    const fetcher = () => {
      calls += 1;
      return deferred.promise;
    };

    const p1 = cache.getOrFetch('1:1', 'submissions', fetcher);
    const p2 = cache.getOrFetch('1:1', 'submissions', fetcher);
    assert.equal(calls, 1);

    deferred.resolve([{ id: 42 }]);
    const [r1, r2] = await Promise.all([p1, p2]);
    assert.deepEqual(r1, [{ id: 42 }]);
    assert.deepEqual(r2, [{ id: 42 }]);
  });

  it('reuses cached data across subsequent calls without refetching', async () => {
    const cache = createRequestCache();
    let calls = 0;

    const first = await cache.getOrFetch('1:1', 'problem:11', async () => {
      calls += 1;
      return { id: 11, title: 'Two Sum' };
    });
    const second = await cache.getOrFetch('1:1', 'problem:11', async () => {
      calls += 1;
      return { id: 11, title: 'Should not run' };
    });

    assert.equal(calls, 1);
    assert.deepEqual(first, { id: 11, title: 'Two Sum' });
    assert.deepEqual(second, { id: 11, title: 'Two Sum' });
  });

  it('bypasses cache and refreshes when force is true or after invalidate', async () => {
    const cache = createRequestCache();
    let calls = 0;

    const initial = await cache.getOrFetch('1:1', 'submissions', async () => {
      calls += 1;
      return [{ id: calls }];
    });
    assert.deepEqual(initial, [{ id: 1 }]);

    cache.invalidate('1:1', 'submissions');
    const afterInvalidate = await cache.getOrFetch('1:1', 'submissions', async () => {
      calls += 1;
      return [{ id: calls }];
    });
    assert.deepEqual(afterInvalidate, [{ id: 2 }]);

    const forced = await cache.getOrFetch('1:1', 'submissions', async () => {
      calls += 1;
      return [{ id: calls }];
    }, { force: true });
    assert.deepEqual(forced, [{ id: 3 }]);
    assert.equal(calls, 3);
  });

  it('does not cache errors so subsequent retries execute cleanly', async () => {
    const cache = createRequestCache();
    let calls = 0;

    await assert.rejects(
      () => cache.getOrFetch('1:1', 'submissions', async () => {
        calls += 1;
        throw new Error('temporary failure');
      }),
      /temporary failure/
    );

    const recovered = await cache.getOrFetch('1:1', 'submissions', async () => {
      calls += 1;
      return [{ id: 7 }];
    });
    assert.equal(calls, 2);
    assert.deepEqual(recovered, [{ id: 7 }]);
  });

  it('prevents stale in-flight requests from overwriting invalidated cache entries', async () => {
    const cache = createRequestCache();
    const stale = createDeferred();
    const fresh = createDeferred();

    const pStale = cache.getOrFetch('1:1', 'submissions', () => stale.promise);
    cache.invalidate('1:1', 'submissions');
    const pFresh = cache.getOrFetch('1:1', 'submissions', () => fresh.promise);

    fresh.resolve([{ id: 2, status: 'ACCEPTED' }]);
    await pFresh;

    stale.resolve([{ id: 1, status: 'WRONG_ANSWER' }]);
    await pStale;

    const cached = await cache.getOrFetch('1:1', 'submissions', async () => {
      throw new Error('cache should return fresh value');
    });
    assert.deepEqual(cached, [{ id: 2, status: 'ACCEPTED' }]);
  });

  it('isolates cache entries across sessions and clears everything on logout', async () => {
    const cache = createRequestCache();
    const oldSessionDeferred = createDeferred();

    const studentA = await cache.getOrFetch('1:1', 'submissions', async () => [{ id: 'A' }]);
    const studentB = await cache.getOrFetch('2:1', 'submissions', async () => [{ id: 'B' }]);
    assert.deepEqual(studentA, [{ id: 'A' }]);
    assert.deepEqual(studentB, [{ id: 'B' }]);

    const inFlightBeforeLogout = cache.getOrFetch('1:1', 'problem:5', () => oldSessionDeferred.promise);
    cache.clearAll();
    oldSessionDeferred.resolve({ id: 5, secret: 'stale' });
    await inFlightBeforeLogout;

    let callsAfterLogout = 0;
    const afterLogout = await cache.getOrFetch('1:2', 'problem:5', async () => {
      callsAfterLogout += 1;
      return { id: 5, fresh: true };
    });
    assert.equal(callsAfterLogout, 1);
    assert.deepEqual(afterLogout, { id: 5, fresh: true });
  });

  it('bypasses cache when sessionKey is missing', async () => {
    const cache = createRequestCache();
    let calls = 0;

    await cache.getOrFetch(null, 'submissions', async () => ++calls);
    await cache.getOrFetch(null, 'submissions', async () => ++calls);
    assert.equal(calls, 2);
  });
});
