import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from './AuthContext';
import { BookmarkContext } from '../hooks/useBookmarks';
import {
  addStudentBookmark,
  getStudentBookmarks,
  removeStudentBookmark
} from '../services/api';
import {
  applyBookmarkToggle,
  buildBookmarkedProblemIdSet,
  normalizeBookmarkProblemId,
  resolveSessionBookmarkState
} from '../utils/bookmarks';
import { apiRequestCache } from '../utils/requestCache';

const BOOKMARKS_RESOURCE_KEY = 'bookmarks';

export function BookmarkProvider({ children }) {
  const { authFetch, isAuthenticated, isAdmin, sessionKey } = useAuth();
  const isStudentSession = Boolean(isAuthenticated && !isAdmin && sessionKey);
  const activeSessionKey = isStudentSession ? sessionKey : null;

  const [state, setState] = useState({
    sessionKey: null,
    status: 'idle',
    bookmarks: [],
    error: ''
  });
  const [pendingState, setPendingState] = useState({ sessionKey: null, ids: [] });
  const [mutationErrorState, setMutationErrorState] = useState({ sessionKey: null, message: '' });
  const sessionKeyRef = useRef(activeSessionKey);
  useEffect(() => {
    sessionKeyRef.current = activeSessionKey;
  }, [activeSessionKey]);

  const current = resolveSessionBookmarkState(state, activeSessionKey);
  const pendingIds = useMemo(
    () => (pendingState.sessionKey === activeSessionKey ? new Set(pendingState.ids) : new Set()),
    [pendingState, activeSessionKey]
  );
  const mutationError = mutationErrorState.sessionKey === activeSessionKey
    ? mutationErrorState.message
    : '';

  const loadBookmarks = useCallback(async ({ force = false } = {}) => {
    const requestSessionKey = sessionKeyRef.current;
    if (!requestSessionKey) {
      return [];
    }

    setState((prev) => {
      const base = resolveSessionBookmarkState(prev, requestSessionKey);
      return {
        sessionKey: requestSessionKey,
        status: 'loading',
        bookmarks: force ? base.bookmarks : [],
        error: ''
      };
    });

    try {
      const data = await apiRequestCache.getOrFetch(
        requestSessionKey,
        BOOKMARKS_RESOURCE_KEY,
        () => getStudentBookmarks(authFetch),
        { force }
      );
      if (!Array.isArray(data)) {
        throw new Error('The bookmarks service returned an unexpected response.');
      }
      if (sessionKeyRef.current === requestSessionKey) {
        setState({
          sessionKey: requestSessionKey,
          status: 'success',
          bookmarks: data,
          error: ''
        });
      }
      return data;
    } catch (error) {
      if (sessionKeyRef.current === requestSessionKey) {
        setState((prev) => {
          const base = resolveSessionBookmarkState(prev, requestSessionKey);
          return {
            sessionKey: requestSessionKey,
            status: 'error',
            bookmarks: base.bookmarks,
            error: error?.message || 'Unable to load bookmarked problems. Please try again.'
          };
        });
      }
      throw error;
    }
  }, [authFetch]);

  useEffect(() => {
    if (!activeSessionKey) {
      return undefined;
    }
    loadBookmarks().catch(() => {
      // Error state is stored in context for UI display and Retry controls.
    });
    return undefined;
  }, [activeSessionKey, loadBookmarks]);

  const setPending = useCallback((targetSessionKey, problemId, isPending) => {
    setPendingState((prev) => {
      const currentIds = prev.sessionKey === targetSessionKey ? prev.ids : [];
      const nextIds = isPending
        ? (currentIds.includes(problemId) ? currentIds : [...currentIds, problemId])
        : currentIds.filter((id) => id !== problemId);
      return { sessionKey: targetSessionKey, ids: nextIds };
    });
  }, []);

  const clearMutationError = useCallback(() => {
    setMutationErrorState({ sessionKey: sessionKeyRef.current, message: '' });
  }, []);

  const bookmarkedIds = useMemo(
    () => buildBookmarkedProblemIdSet(current.bookmarks),
    [current.bookmarks]
  );

  const toggleBookmark = useCallback(async (problemId) => {
    const requestSessionKey = sessionKeyRef.current;
    const numericId = normalizeBookmarkProblemId(problemId);
    if (!requestSessionKey || numericId === null) {
      return false;
    }

    const currentlyBookmarked = bookmarkedIds.has(numericId);
    setPending(requestSessionKey, numericId, true);
    setMutationErrorState({ sessionKey: requestSessionKey, message: '' });

    try {
      if (currentlyBookmarked) {
        await removeStudentBookmark(authFetch, numericId);
        if (sessionKeyRef.current === requestSessionKey) {
          apiRequestCache.invalidate(requestSessionKey, BOOKMARKS_RESOURCE_KEY);
          setState((prev) => {
            const base = resolveSessionBookmarkState(prev, requestSessionKey);
            return {
              sessionKey: requestSessionKey,
              status: 'success',
              bookmarks: applyBookmarkToggle(base.bookmarks, { problemId: numericId, bookmarked: false }),
              error: ''
            };
          });
        }
        return false;
      }

      const created = await addStudentBookmark(authFetch, numericId);
      if (sessionKeyRef.current === requestSessionKey) {
        apiRequestCache.invalidate(requestSessionKey, BOOKMARKS_RESOURCE_KEY);
        setState((prev) => {
          const base = resolveSessionBookmarkState(prev, requestSessionKey);
          return {
            sessionKey: requestSessionKey,
            status: 'success',
            bookmarks: applyBookmarkToggle(base.bookmarks, {
              problemId: numericId,
              bookmarked: true,
              bookmark: created
            }),
            error: ''
          };
        });
      }
      return true;
    } catch (error) {
      if (sessionKeyRef.current === requestSessionKey) {
        setMutationErrorState({
          sessionKey: requestSessionKey,
          message: error?.message || 'Unable to update bookmark. Please try again.'
        });
      }
      throw error;
    } finally {
      if (sessionKeyRef.current === requestSessionKey) {
        setPending(requestSessionKey, numericId, false);
      }
    }
  }, [authFetch, bookmarkedIds, setPending]);

  const removeBookmark = useCallback(async (problemId) => {
    const requestSessionKey = sessionKeyRef.current;
    const numericId = normalizeBookmarkProblemId(problemId);
    if (!requestSessionKey || numericId === null) {
      return;
    }

    setPending(requestSessionKey, numericId, true);
    setMutationErrorState({ sessionKey: requestSessionKey, message: '' });

    try {
      await removeStudentBookmark(authFetch, numericId);
      if (sessionKeyRef.current === requestSessionKey) {
        apiRequestCache.invalidate(requestSessionKey, BOOKMARKS_RESOURCE_KEY);
        setState((prev) => {
          const base = resolveSessionBookmarkState(prev, requestSessionKey);
          return {
            sessionKey: requestSessionKey,
            status: 'success',
            bookmarks: applyBookmarkToggle(base.bookmarks, { problemId: numericId, bookmarked: false }),
            error: ''
          };
        });
      }
    } catch (error) {
      if (sessionKeyRef.current === requestSessionKey) {
        setMutationErrorState({
          sessionKey: requestSessionKey,
          message: error?.message || 'Unable to remove bookmark. Please try again.'
        });
      }
      throw error;
    } finally {
      if (sessionKeyRef.current === requestSessionKey) {
        setPending(requestSessionKey, numericId, false);
      }
    }
  }, [authFetch, setPending]);

  const isBookmarked = useCallback(
    (problemId) => {
      const numericId = normalizeBookmarkProblemId(problemId);
      return numericId !== null && bookmarkedIds.has(numericId);
    },
    [bookmarkedIds]
  );

  const isPending = useCallback(
    (problemId) => {
      const numericId = normalizeBookmarkProblemId(problemId);
      return numericId !== null && pendingIds.has(numericId);
    },
    [pendingIds]
  );

  const value = useMemo(() => ({
    bookmarks: current.bookmarks,
    bookmarkedIds,
    bookmarkCount: current.bookmarks.length,
    status: current.status,
    error: current.error,
    mutationError,
    isStudentSession,
    isBookmarked,
    isPending,
    loadBookmarks,
    toggleBookmark,
    removeBookmark,
    clearMutationError
  }), [
    current.bookmarks,
    current.status,
    current.error,
    bookmarkedIds,
    mutationError,
    isStudentSession,
    isBookmarked,
    isPending,
    loadBookmarks,
    toggleBookmark,
    removeBookmark,
    clearMutationError
  ]);

  return (
    <BookmarkContext.Provider value={value}>
      {children}
    </BookmarkContext.Provider>
  );
}
