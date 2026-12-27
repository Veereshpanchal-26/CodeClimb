import { useBookmarks } from '../hooks/useBookmarks';

function BookmarkIcon({ filled }) {
  return (
    <svg
      className="bookmark-icon"
      width="15"
      height="15"
      viewBox="0 0 24 24"
      fill={filled ? 'currentColor' : 'none'}
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z" />
    </svg>
  );
}

/**
 * Reusable bookmark/unbookmark button synchronized through BookmarkContext.
 * Hidden automatically for non-student sessions.
 */
function BookmarkButton({ problemId, problemTitle = '', showLabel = false, className = '' }) {
  const { isStudentSession, isBookmarked, isPending, toggleBookmark } = useBookmarks();

  if (!isStudentSession) {
    return null;
  }

  const saved = isBookmarked(problemId);
  const pending = isPending(problemId);
  const labelTarget = problemTitle ? ` ${problemTitle}` : ` problem #${problemId}`;
  const ariaLabel = saved
    ? `Remove bookmark for${labelTarget}`
    : `Bookmark${labelTarget}`;

  const handleClick = (event) => {
    event.stopPropagation();
    if (pending) return;
    toggleBookmark(problemId).catch(() => {
      // Mutation error is surfaced via BookmarkContext.
    });
  };

  return (
    <button
      type="button"
      className={`bookmark-btn${saved ? ' is-bookmarked' : ''}${showLabel ? ' has-label' : ''}${className ? ` ${className}` : ''}`}
      onClick={handleClick}
      disabled={pending}
      aria-pressed={saved}
      aria-label={ariaLabel}
      title={pending ? 'Updating bookmark…' : (saved ? 'Saved — click to remove' : 'Save problem for later')}
    >
      <BookmarkIcon filled={saved} />
      {showLabel && (
        <span className="bookmark-btn-label">
          {pending ? 'Saving…' : (saved ? 'Saved' : 'Save')}
        </span>
      )}
    </button>
  );
}

export default BookmarkButton;
