/**
 * Pure utility helpers for student problem bookmarks.
 * Shared across BookmarkContext, Problems catalog, CodingWorkspace, and BookmarkedProblems.
 */

export function normalizeBookmarkProblemId(problemId) {
  const numericId = Number(problemId);
  return Number.isInteger(numericId) && numericId > 0 ? numericId : null;
}

export function buildBookmarkedProblemIdSet(bookmarks) {
  const set = new Set();
  if (!Array.isArray(bookmarks)) {
    return set;
  }
  for (const item of bookmarks) {
    const id = normalizeBookmarkProblemId(item?.problemId);
    if (id !== null) {
      set.add(id);
    }
  }
  return set;
}

export function isProblemBookmarked(bookmarkedIds, problemId) {
  const id = normalizeBookmarkProblemId(problemId);
  if (id === null || !(bookmarkedIds instanceof Set)) {
    return false;
  }
  return bookmarkedIds.has(id);
}

/**
 * Returns a new bookmark list with the requested add/remove applied without mutating input.
 * Newly added bookmarks appear at the top (matching backend newest-first ordering).
 */
export function applyBookmarkToggle(bookmarks, { problemId, bookmarked, bookmark = null } = {}) {
  const list = Array.isArray(bookmarks) ? bookmarks : [];
  const id = normalizeBookmarkProblemId(problemId ?? bookmark?.problemId);
  if (id === null) {
    return list;
  }

  const withoutTarget = list.filter((item) => normalizeBookmarkProblemId(item?.problemId) !== id);
  if (!bookmarked) {
    return withoutTarget;
  }

  const entry = bookmark && typeof bookmark === 'object' ? bookmark : { problemId: id };
  return [entry, ...withoutTarget];
}

export function formatBookmarkDate(value) {
  if (!value) return '';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return '';
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(date);
}

/**
 * Lightweight state-check helper ensuring cached bookmark state never leaks across sessions.
 */
export function resolveSessionBookmarkState(state, activeSessionKey) {
  if (!activeSessionKey || !state || state.sessionKey !== activeSessionKey) {
    return {
      sessionKey: activeSessionKey || null,
      status: activeSessionKey ? 'idle' : 'idle',
      bookmarks: [],
      error: ''
    };
  }
  return state;
}
