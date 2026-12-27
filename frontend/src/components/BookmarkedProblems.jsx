import { useBookmarks } from '../hooks/useBookmarks';
import { DEFAULT_PROBLEM_TOPIC } from '../utils/problemTopics';
import { formatBookmarkDate } from '../utils/bookmarks';

function getDifficultyClass(difficulty) {
  return String(difficulty || '').toLowerCase();
}

function BookmarkedProblems({
  onNavigateProblem,
  onNavigateWorkspace,
  onNavigateProblems,
  onNavigateDashboard
}) {
  const {
    bookmarks,
    status,
    error,
    mutationError,
    isPending,
    loadBookmarks,
    removeBookmark,
    clearMutationError
  } = useBookmarks();

  const handleRemove = (problemId) => {
    removeBookmark(problemId).catch(() => {
      // Error surfaced via mutationError banner.
    });
  };

  return (
    <section className="problems-catalog-wrapper">
      <div className="problems-catalog-container">
        <header className="catalog-header">
          <div className="catalog-header-text">
            <span className="catalog-badge">SAVED PROBLEMS</span>
            <h1 className="catalog-title">Bookmarked Problems</h1>
            <p className="catalog-subtitle">
              Keep your favorite challenges and problems to revisit in one personal list.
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
            <button type="button" className="btn btn-ghost btn-sm" onClick={clearMutationError}>
              Dismiss
            </button>
          </div>
        )}

        {(status === 'idle' || status === 'loading') && bookmarks.length === 0 && (
          <div className="problems-state-card" role="status" aria-live="polite">
            <span className="problems-loading-spinner" aria-hidden="true" />
            <h2>Loading bookmarked problems…</h2>
            <p>Retrieving your saved challenges.</p>
          </div>
        )}

        {status === 'error' && (
          <div className="problems-state-card" role="alert">
            <span className="problems-state-icon" aria-hidden="true">!</span>
            <h2>We couldn’t load your bookmarks</h2>
            <p>{error}</p>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => loadBookmarks({ force: true }).catch(() => {})}
            >
              Try again
            </button>
          </div>
        )}

        {status === 'success' && bookmarks.length === 0 && (
          <div className="catalog-empty-state">
            <span className="empty-icon" aria-hidden="true">☆</span>
            <h2>No bookmarked problems yet</h2>
            <p>Save problems from the catalog or coding workspace to build your personal study list.</p>
            <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateProblems}>
              Explore Problems <span aria-hidden="true">→</span>
            </button>
          </div>
        )}

        {bookmarks.length > 0 && status !== 'error' && (
          <>
            <div className="catalog-results-heading" aria-live="polite">
              <span>
                {bookmarks.length} {bookmarks.length === 1 ? 'saved problem' : 'saved problems'}
              </span>
            </div>

            <div className="catalog-problems-list">
              {bookmarks.map((bookmark) => {
                const pending = isPending(bookmark.problemId);
                const savedDate = formatBookmarkDate(bookmark.bookmarkedAt);

                return (
                  <article key={bookmark.problemId} className="catalog-problem-card">
                    <button
                      type="button"
                      className="catalog-problem-main"
                      onClick={() => onNavigateProblem(bookmark.problemId)}
                    >
                      <div className="problem-card-left">
                        <span className="problem-number-badge">#{bookmark.problemId}</span>
                        <div className="problem-info">
                          <h2 className="problem-card-title">{bookmark.title}</h2>
                          <p className="problem-card-description">
                            {bookmark.description || 'No short description is available for this problem.'}
                          </p>
                          <div className="problem-card-tags">
                            <span className={`diff-pill ${getDifficultyClass(bookmark.difficulty)}`}>
                              {bookmark.difficulty}
                            </span>
                            <span className="topic-pill">
                              {bookmark.topic || DEFAULT_PROBLEM_TOPIC}
                            </span>
                            {savedDate && (
                              <span className="bookmark-saved-date">Saved {savedDate}</span>
                            )}
                          </div>
                        </div>
                      </div>
                    </button>
                    <div className="catalog-problem-actions">
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm bookmark-remove-btn"
                        onClick={() => handleRemove(bookmark.problemId)}
                        disabled={pending}
                        aria-label={`Remove bookmark for ${bookmark.title}`}
                      >
                        {pending ? 'Removing…' : 'Remove'}
                      </button>
                      <button
                        type="button"
                        className="btn btn-primary btn-sm catalog-solve-btn"
                        onClick={() => onNavigateWorkspace(bookmark.problemId)}
                        aria-label={`Solve ${bookmark.title}`}
                      >
                        Solve <span aria-hidden="true">→</span>
                      </button>
                      <button
                        type="button"
                        className="view-problem-cta catalog-details-btn"
                        onClick={() => onNavigateProblem(bookmark.problemId)}
                        aria-label={`View details for ${bookmark.title}`}
                      >
                        Details <span className="cta-arrow" aria-hidden="true">→</span>
                      </button>
                    </div>
                  </article>
                );
              })}
            </div>
          </>
        )}
      </div>
    </section>
  );
}

export default BookmarkedProblems;
