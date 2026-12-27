/**
 * Lightweight, session-scoped in-memory request deduplication and response cache.
 *
 * Design guarantees:
 * - Zero external dependencies and zero persistent storage (memory only).
 * - Strictly scoped by sessionKey (e.g. `${userId}:${sessionEpoch}`) — never uses raw JWTs.
 * - Concurrent callers for the same (sessionKey, resourceKey) share one in-flight promise.
 * - Failed requests are never cached, preserving retry behavior.
 * - Invalidation / clearAll bumps generation counters so stale in-flight requests cannot
 *   re-populate the cache after a mutation (e.g. POST /api/submissions) or session change.
 */

export function createRequestCache() {
  const entries = new Map();
  let epoch = 0;

  function makeKey(sessionKey, resourceKey) {
    return `${sessionKey}\0${resourceKey}`;
  }

  function getOrCreateEntry(sessionKey, resourceKey) {
    const key = makeKey(sessionKey, resourceKey);
    let entry = entries.get(key);
    if (!entry) {
      entry = { hasValue: false, value: undefined, inFlight: null, generation: 0 };
      entries.set(key, entry);
    }
    return { key, entry };
  }

  function getOrFetch(sessionKey, resourceKey, fetcher, options = {}) {
    if (typeof fetcher !== 'function') {
      throw new TypeError('Request cache fetcher must be a function.');
    }

    // Without an active session key, bypass caching entirely.
    if (!sessionKey) {
      return Promise.resolve().then(fetcher);
    }

    const force = Boolean(options?.force);
    const { key, entry } = getOrCreateEntry(sessionKey, resourceKey);

    if (!force && entry.hasValue) {
      return Promise.resolve(entry.value);
    }

    if (!force && entry.inFlight) {
      return entry.inFlight;
    }

    const requestEpoch = epoch;
    const requestGeneration = entry.generation + 1;
    entry.generation = requestGeneration;

    let rawPromise;
    try {
      rawPromise = Promise.resolve(fetcher());
    } catch (syncError) {
      rawPromise = Promise.reject(syncError);
    }

    const promise = rawPromise
      .then((value) => {
        const current = entries.get(key);
        if (epoch === requestEpoch && current === entry && current.generation === requestGeneration) {
          current.hasValue = true;
          current.value = value;
          current.inFlight = null;
        }
        return value;
      })
      .catch((error) => {
        const current = entries.get(key);
        if (epoch === requestEpoch && current === entry && current.generation === requestGeneration) {
          current.inFlight = null;
        }
        throw error;
      });

    entry.inFlight = promise;
    return promise;
  }

  function invalidate(sessionKey, resourceKey) {
    if (!sessionKey) return;
    const key = makeKey(sessionKey, resourceKey);
    const entry = entries.get(key);
    if (!entry) return;
    entry.generation += 1;
    entry.hasValue = false;
    entry.value = undefined;
    entry.inFlight = null;
  }

  function clearAll() {
    epoch += 1;
    entries.clear();
  }

  return {
    getOrFetch,
    invalidate,
    clearAll
  };
}

export const apiRequestCache = createRequestCache();
