import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { deleteStudentNote, getStudentNotes } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import { DEFAULT_PROBLEM_TOPIC } from '../utils/problemTopics';
import { filterNotes, formatNoteTimestamp, removeNoteFromList } from '../utils/notes';

const NOTES_RESOURCE_KEY = 'notes';

function Notes({ onNavigateProblem, onNavigateWorkspace, onNavigateProblems, onNavigateDashboard }) {
  const { authFetch, sessionKey } = useAuth();
  const [state, setState] = useState({
    sessionKey: null,
    status: 'loading',
    notes: [],
    error: ''
  });
  const [searchQuery, setSearchQuery] = useState('');
  const [deletingId, setDeletingId] = useState(null);
  const [mutationError, setMutationError] = useState('');
  const sessionKeyRef = useRef(sessionKey);

  useEffect(() => {
    sessionKeyRef.current = sessionKey;
  }, [sessionKey]);

  const current = state.sessionKey === sessionKey
    ? state
    : { sessionKey, status: 'loading', notes: [], error: '' };

  const loadNotes = useCallback(async ({ force = false } = {}) => {
    const reqSession = sessionKeyRef.current;
    if (!reqSession) return;

    setState((prev) => ({
      sessionKey: reqSession,
      status: 'loading',
      notes: prev.sessionKey === reqSession ? prev.notes : [],
      error: ''
    }));

    try {
      const payload = await apiRequestCache.getOrFetch(
        reqSession,
        NOTES_RESOURCE_KEY,
        () => getStudentNotes(authFetch),
        { force }
      );
      if (!Array.isArray(payload)) {
        throw new Error('The notes service returned an unexpected response.');
      }
      if (sessionKeyRef.current === reqSession) {
        setState({ sessionKey: reqSession, status: 'success', notes: payload, error: '' });
      }
    } catch (error) {
      if (sessionKeyRef.current === reqSession) {
        setState((prev) => ({
          sessionKey: reqSession,
          status: 'error',
          notes: prev.sessionKey === reqSession ? prev.notes : [],
          error: error?.message || 'Unable to load your personal notes.'
        }));
      }
    }
  }, [authFetch]);

  useEffect(() => {
    if (!sessionKey) return undefined;
    loadNotes();
    return undefined;
  }, [sessionKey, loadNotes]);

  const filteredNotes = useMemo(
    () => filterNotes(current.notes, searchQuery),
    [current.notes, searchQuery]
  );

  const handleDelete = async (problemId, problemTitle) => {
    if (deletingId !== null || !sessionKey) return;
    const confirmed = window.confirm(`Delete your private note for "${problemTitle}"?`);
    if (!confirmed) return;

    const reqSession = sessionKeyRef.current;
    setDeletingId(problemId);
    setMutationError('');

    try {
      await deleteStudentNote(authFetch, problemId);
      apiRequestCache.invalidate(reqSession, NOTES_RESOURCE_KEY);
      apiRequestCache.invalidate(reqSession, `note:${encodeURIComponent(problemId)}`);
      if (sessionKeyRef.current === reqSession) {
        setState((prev) => ({
          sessionKey: reqSession,
          status: 'success',
          notes: removeNoteFromList(prev.notes, problemId),
          error: ''
        }));
      }
    } catch (error) {
      if (sessionKeyRef.current === reqSession) {
        setMutationError(error?.message || 'Unable to delete note. Please try again.');
      }
    } finally {
      if (sessionKeyRef.current === reqSession) {
        setDeletingId(null);
      }
    }
  };

  return (
    <section className="problems-catalog-wrapper">
      <div className="problems-catalog-container">
        <header className="catalog-header">
          <div className="catalog-header-text">
            <span className="catalog-badge">PRIVATE STUDY NOTES</span>
            <h1 className="catalog-title">Personal Notes</h1>
            <p className="catalog-subtitle">
              Your private space for problem-solving approaches, edge cases, complexity insights, and revision reminders.
            </p>
          </div>
          <div className="bookmarks-header-actions">
            <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateProblems}>
              Explore Problems
            </button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateDashboard}>
              Dashboard
            </button>
          </div>
        </header>

        {mutationError && (
          <div className="catalog-progress-notice bookmark-error-banner" role="alert">
            <span>{mutationError}</span>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setMutationError('')}>
              Dismiss
            </button>
          </div>
        )}

        {current.notes.length > 0 && (
          <div className="catalog-filter-bar">
            <div className="catalog-search-wrapper">
              <span className="search-icon" aria-hidden="true">⌕</span>
              <input
                type="search"
                className="catalog-search-input"
                placeholder="Search notes by problem title, #ID, topic, or note text…"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                aria-label="Search personal notes"
              />
              {searchQuery && (
                <button
                  type="button"
                  className="search-clear-btn"
                  onClick={() => setSearchQuery('')}
                  aria-label="Clear search"
                >
                  ×
                </button>
              )}
            </div>
          </div>
        )}

        {current.status === 'loading' && current.notes.length === 0 && (
          <div className="problems-state-card" role="status" aria-live="polite">
            <span className="problems-loading-spinner" aria-hidden="true" />
            <h2>Loading your personal notes…</h2>
            <p>Retrieving your private study notes.</p>
          </div>
        )}

        {current.status === 'error' && (
          <div className="problems-state-card" role="alert">
            <span className="problems-state-icon" aria-hidden="true">!</span>
            <h2>We couldn’t load your notes</h2>
            <p>{current.error}</p>
            <button type="button" className="btn btn-primary btn-sm" onClick={() => loadNotes({ force: true })}>
              Try again
            </button>
          </div>
        )}

        {current.status === 'success' && current.notes.length === 0 && (
          <div className="catalog-empty-state">
            <span className="empty-icon" aria-hidden="true">✎</span>
            <h2>No personal notes yet</h2>
            <p>Open any problem workspace and switch to the Notes tab to save private study notes.</p>
            <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateProblems}>
              Explore Problems <span aria-hidden="true">→</span>
            </button>
          </div>
        )}

        {current.status === 'success' && current.notes.length > 0 && filteredNotes.length === 0 && (
          <div className="catalog-empty-state">
            <span className="empty-icon" aria-hidden="true">⌕</span>
            <h2>No notes match your search</h2>
            <p>Try another keyword or clear your search filter.</p>
            <button type="button" className="btn btn-secondary btn-sm" onClick={() => setSearchQuery('')}>
              Clear search
            </button>
          </div>
        )}

        {filteredNotes.length > 0 && current.status !== 'error' && (
          <div className="notes-list">
            {filteredNotes.map((note) => (
              <article key={note.problemId} className="note-card">
                <div className="note-card-header">
                  <div className="note-card-title-group">
                    <span className="problem-number-badge">#{note.problemId}</span>
                    <div>
                      <h2 className="note-card-title">{note.problemTitle}</h2>
                      <div className="problem-card-tags">
                        <span className={`diff-pill ${String(note.difficulty || '').toLowerCase()}`}>
                          {note.difficulty}
                        </span>
                        <span className="topic-pill">{note.topic || DEFAULT_PROBLEM_TOPIC}</span>
                        {note.updatedAt && (
                          <span className="bookmark-saved-date">
                            Updated {formatNoteTimestamp(note.updatedAt)}
                          </span>
                        )}
                      </div>
                    </div>
                  </div>
                  <div className="catalog-problem-actions">
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm bookmark-remove-btn"
                      onClick={() => handleDelete(note.problemId, note.problemTitle)}
                      disabled={deletingId === note.problemId}
                    >
                      {deletingId === note.problemId ? 'Deleting…' : 'Delete'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-primary btn-sm catalog-solve-btn"
                      onClick={() => onNavigateWorkspace(note.problemId)}
                    >
                      Open Workspace →
                    </button>
                    <button
                      type="button"
                      className="view-problem-cta catalog-details-btn"
                      onClick={() => onNavigateProblem(note.problemId)}
                    >
                      Details →
                    </button>
                  </div>
                </div>
                <pre className="note-card-content">{note.content}</pre>
              </article>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

export default Notes;
