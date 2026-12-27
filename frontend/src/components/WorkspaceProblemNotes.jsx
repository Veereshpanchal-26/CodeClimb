import { useCallback, useEffect, useRef, useState } from 'react';
import {
  deleteStudentNote,
  getStudentNote,
  saveStudentNote
} from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  MAX_NOTE_LENGTH,
  formatNoteTimestamp,
  validateNoteContent
} from '../utils/notes';

function WorkspaceProblemNotes({ authFetch, sessionKey, problemId }) {
  const resourceKey = `note:${encodeURIComponent(problemId)}`;
  const requestKey = `${sessionKey ?? 'anon'}:${problemId}`;

  const [state, setState] = useState({
    key: null,
    status: 'loading',
    savedContent: '',
    draft: '',
    updatedAt: null,
    error: ''
  });
  const [isSaving, setIsSaving] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);
  const [feedback, setFeedback] = useState({ tone: '', message: '' });
  const requestKeyRef = useRef(requestKey);

  useEffect(() => {
    requestKeyRef.current = requestKey;
  }, [requestKey]);

  const loadNote = useCallback(async ({ force = false } = {}) => {
    if (!sessionKey) return;
    const activeKey = requestKeyRef.current;

    setState((prev) => ({
      key: activeKey,
      status: 'loading',
      savedContent: prev.key === activeKey ? prev.savedContent : '',
      draft: prev.key === activeKey ? prev.draft : '',
      updatedAt: prev.key === activeKey ? prev.updatedAt : null,
      error: ''
    }));
    setFeedback({ tone: '', message: '' });

    try {
      const note = await apiRequestCache.getOrFetch(
        sessionKey,
        resourceKey,
        () => getStudentNote(authFetch, problemId),
        { force }
      );
      if (requestKeyRef.current === activeKey) {
        const content = typeof note?.content === 'string' ? note.content : '';
        setState({
          key: activeKey,
          status: 'ready',
          savedContent: content,
          draft: content,
          updatedAt: note?.updatedAt || null,
          error: ''
        });
      }
    } catch (error) {
      if (requestKeyRef.current === activeKey) {
        setState({
          key: activeKey,
          status: 'error',
          savedContent: '',
          draft: '',
          updatedAt: null,
          error: error?.message || 'Unable to load your note. Please try again.'
        });
      }
    }
  }, [authFetch, sessionKey, problemId, resourceKey]);

  useEffect(() => {
    if (!sessionKey) return undefined;
    loadNote();
    return undefined;
  }, [sessionKey, problemId, loadNote]);

  const current = state.key === requestKey
    ? state
    : { status: 'loading', savedContent: '', draft: '', updatedAt: null, error: '' };
  const isDirty = current.draft !== current.savedContent;
  const hasSavedNote = current.savedContent.length > 0;

  const handleSave = async () => {
    if (isSaving || isDeleting || !sessionKey) return;
    const check = validateNoteContent(current.draft);
    if (!check.valid) {
      setFeedback({ tone: 'error', message: check.error });
      return;
    }

    const activeKey = requestKeyRef.current;
    setIsSaving(true);
    setFeedback({ tone: '', message: '' });

    try {
      const saved = await saveStudentNote(authFetch, problemId, current.draft);
      apiRequestCache.invalidate(sessionKey, resourceKey);
      apiRequestCache.invalidate(sessionKey, 'notes');
      if (requestKeyRef.current === activeKey) {
        const nextContent = typeof saved?.content === 'string' ? saved.content : current.draft;
        setState({
          key: activeKey,
          status: 'ready',
          savedContent: nextContent,
          draft: nextContent,
          updatedAt: saved?.updatedAt || null,
          error: ''
        });
        setFeedback({ tone: 'success', message: 'Note saved privately.' });
      }
    } catch (error) {
      if (requestKeyRef.current === activeKey) {
        setFeedback({ tone: 'error', message: error?.message || 'Unable to save note.' });
      }
    } finally {
      if (requestKeyRef.current === activeKey) {
        setIsSaving(false);
      }
    }
  };

  const handleDelete = async () => {
    if (isSaving || isDeleting || !sessionKey || !hasSavedNote) return;
    const confirmed = window.confirm('Delete your private note for this problem?');
    if (!confirmed) return;

    const activeKey = requestKeyRef.current;
    setIsDeleting(true);
    setFeedback({ tone: '', message: '' });

    try {
      await deleteStudentNote(authFetch, problemId);
      apiRequestCache.invalidate(sessionKey, resourceKey);
      apiRequestCache.invalidate(sessionKey, 'notes');
      if (requestKeyRef.current === activeKey) {
        setState({
          key: activeKey,
          status: 'ready',
          savedContent: '',
          draft: '',
          updatedAt: null,
          error: ''
        });
        setFeedback({ tone: 'success', message: 'Note deleted.' });
      }
    } catch (error) {
      if (requestKeyRef.current === activeKey) {
        setFeedback({ tone: 'error', message: error?.message || 'Unable to delete note.' });
      }
    } finally {
      if (requestKeyRef.current === activeKey) {
        setIsDeleting(false);
      }
    }
  };

  if (current.status === 'loading') {
    return (
      <div className="workspace-notes-state" role="status" aria-live="polite">
        <span className="problems-loading-spinner" aria-hidden="true" />
        <span>Loading your private note…</span>
      </div>
    );
  }

  if (current.status === 'error') {
    return (
      <div className="workspace-notes-state is-error" role="alert">
        <p>{current.error}</p>
        <button type="button" className="btn btn-secondary btn-sm" onClick={() => loadNote({ force: true })}>
          ↻ Retry
        </button>
      </div>
    );
  }

  const formattedUpdated = formatNoteTimestamp(current.updatedAt);

  return (
    <div className="workspace-notes-panel">
      <div className="workspace-notes-header">
        <span className="workspace-notes-badge">Private</span>
        {formattedUpdated && (
          <span className="workspace-notes-updated">Updated {formattedUpdated}</span>
        )}
      </div>

      <textarea
        className="workspace-notes-textarea"
        aria-label={`Personal notes for problem ${problemId}`}
        placeholder="Record key concepts, approaches, edge cases, complexity notes, mistakes learned, or revision reminders…"
        value={current.draft}
        maxLength={MAX_NOTE_LENGTH}
        onChange={(event) => {
          const next = event.target.value;
          setState((prev) => ({ ...prev, draft: next }));
          if (feedback.message) setFeedback({ tone: '', message: '' });
        }}
        disabled={isSaving || isDeleting}
      />

      <div className="workspace-notes-meta">
        <span className="workspace-notes-count">
          {current.draft.length.toLocaleString()} / {MAX_NOTE_LENGTH.toLocaleString()}
        </span>
        {isDirty && <span className="workspace-notes-dirty">Unsaved changes</span>}
      </div>

      {feedback.message && (
        <div
          className={`workspace-notes-feedback${feedback.tone === 'error' ? ' is-error' : ' is-success'}`}
          role={feedback.tone === 'error' ? 'alert' : 'status'}
        >
          {feedback.message}
        </div>
      )}

      <div className="workspace-notes-actions">
        <button
          type="button"
          className="btn btn-primary btn-sm"
          onClick={handleSave}
          disabled={isSaving || isDeleting || !isDirty}
        >
          {isSaving ? 'Saving…' : 'Save Note'}
        </button>
        {hasSavedNote && (
          <button
            type="button"
            className="btn btn-ghost btn-sm bookmark-remove-btn"
            onClick={handleDelete}
            disabled={isSaving || isDeleting}
          >
            {isDeleting ? 'Deleting…' : 'Delete Note'}
          </button>
        )}
      </div>
    </div>
  );
}

export default WorkspaceProblemNotes;
