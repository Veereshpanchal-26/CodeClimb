import { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { getStudentLeaderboard } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  formatRankLabel,
  getRankAccentTone,
  normalizeLeaderboardResponse
} from '../utils/leaderboard';

const PAGE_SIZE = 20;

function Leaderboard({ onNavigateProblems, onNavigateDashboard }) {
  const { authFetch, sessionKey } = useAuth();
  const [page, setPage] = useState(0);
  const [refreshCount, setRefreshCount] = useState(0);
  const [state, setState] = useState({
    key: null,
    status: 'loading',
    data: normalizeLeaderboardResponse(null),
    error: ''
  });
  const requestKey = `${sessionKey ?? 'anon'}:${page}:${refreshCount}`;
  const sessionKeyRef = useRef(sessionKey);
  const prevRefreshRef = useRef(refreshCount);

  useEffect(() => {
    sessionKeyRef.current = sessionKey;
  }, [sessionKey]);

  const loadLeaderboard = useCallback(async ({ force = false } = {}) => {
    const reqSession = sessionKeyRef.current;
    if (!reqSession) return;

    const resourceKey = `leaderboard:${page}:${PAGE_SIZE}`;
    setState((prev) => ({
      key: requestKey,
      status: 'loading',
      data: prev.key?.startsWith(`${reqSession}:`) ? prev.data : normalizeLeaderboardResponse(null),
      error: ''
    }));

    try {
      const payload = await apiRequestCache.getOrFetch(
        reqSession,
        resourceKey,
        () => getStudentLeaderboard(authFetch, { page, size: PAGE_SIZE }),
        { force }
      );
      if (sessionKeyRef.current === reqSession) {
        setState({
          key: requestKey,
          status: 'success',
          data: normalizeLeaderboardResponse(payload),
          error: ''
        });
      }
    } catch (error) {
      if (sessionKeyRef.current === reqSession) {
        setState({
          key: requestKey,
          status: 'error',
          data: normalizeLeaderboardResponse(null),
          error: error?.message || 'Unable to load the student leaderboard. Please try again.'
        });
      }
    }
  }, [authFetch, page, requestKey]);

  useEffect(() => {
    if (!sessionKey) return undefined;
    const isRefresh = prevRefreshRef.current !== refreshCount;
    prevRefreshRef.current = refreshCount;
    loadLeaderboard({ force: isRefresh });
    return undefined;
  }, [sessionKey, refreshCount, loadLeaderboard]);

  const currentStatus = state.key === requestKey ? state.status : 'loading';
  const data = state.data;

  const handlePageChange = (nextPage) => {
    if (nextPage < 0 || (data.totalPages > 0 && nextPage >= data.totalPages)) return;
    setPage(nextPage);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <section className="problems-catalog-wrapper leaderboard-wrapper">
      <div className="problems-catalog-container leaderboard-container">
        <header className="catalog-header">
          <div className="catalog-header-text">
            <span className="catalog-badge">STUDENT RANKINGS</span>
            <h1 className="catalog-title">Student Leaderboard</h1>
            <p className="catalog-subtitle">
              Ranked by distinct accepted problems. Ties break by Hard, Medium, and Easy solved counts, then earliest achievement time.
            </p>
          </div>
          <div className="bookmarks-header-actions">
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => setRefreshCount((c) => c + 1)}
              disabled={currentStatus === 'loading'}
            >
              ↻ Refresh
            </button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateDashboard}>
              Dashboard
            </button>
          </div>
        </header>

        {currentStatus === 'loading' && data.entries.length === 0 && (
          <div className="problems-state-card" role="status" aria-live="polite">
            <span className="problems-loading-spinner" aria-hidden="true" />
            <h2>Loading student rankings…</h2>
            <p>Aggregating distinct accepted solutions across students.</p>
          </div>
        )}

        {currentStatus === 'error' && (
          <div className="problems-state-card" role="alert">
            <span className="problems-state-icon" aria-hidden="true">!</span>
            <h2>We couldn’t load the leaderboard</h2>
            <p>{state.error}</p>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => loadLeaderboard({ force: true })}
            >
              Try again
            </button>
          </div>
        )}

        {currentStatus === 'success' && data.totalStudents === 0 && (
          <div className="catalog-empty-state">
            <span className="empty-icon" aria-hidden="true">⌂</span>
            <h2>No student rankings yet</h2>
            <p>Start solving challenges with accepted submissions to appear on the leaderboard.</p>
            <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateProblems}>
              Explore Problems <span aria-hidden="true">→</span>
            </button>
          </div>
        )}

        {data.totalStudents > 0 && currentStatus !== 'error' && (
          <>
            {data.currentStudent && (
              <section className="leaderboard-my-rank-card" aria-label="Your current rank">
                <div className="leaderboard-my-rank-left">
                  <span className="roadmap-overview-eyebrow">YOUR RANK</span>
                  <div className="leaderboard-my-rank-headline">
                    <strong>{formatRankLabel(data.currentStudent.rank)}</strong>
                    <span>of {data.totalStudents} {data.totalStudents === 1 ? 'student' : 'students'}</span>
                  </div>
                </div>
                <div className="leaderboard-my-rank-stats">
                  <div className="leaderboard-diff-summary">
                    <strong>{data.currentStudent.totalSolved}</strong>
                    <span>Solved</span>
                  </div>
                  <span className="diff-pill easy">Easy: {data.currentStudent.easySolved}</span>
                  <span className="diff-pill medium">Medium: {data.currentStudent.mediumSolved}</span>
                  <span className="diff-pill hard">Hard: {data.currentStudent.hardSolved}</span>
                </div>
              </section>
            )}

            {data.topThree.length > 0 && (
              <section className="leaderboard-podium" aria-label="Top three students">
                {data.topThree.map((entry) => {
                  const tone = getRankAccentTone(entry.rank);
                  return (
                    <article
                      key={`podium-${entry.rank}-${entry.displayName}`}
                      className={`leaderboard-podium-card is-${tone}${entry.currentUser ? ' is-current-user' : ''}`}
                    >
                      <div className="leaderboard-podium-top">
                        <span className={`leaderboard-rank-badge is-${tone}`}>
                          {formatRankLabel(entry.rank)}
                        </span>
                        {entry.currentUser && <span className="leaderboard-you-pill">You</span>}
                      </div>
                      <div className="leaderboard-avatar" aria-hidden="true">
                        {entry.initials}
                      </div>
                      <h2 className="leaderboard-podium-name">{entry.displayName}</h2>
                      <div className="leaderboard-podium-solved">
                        <strong>{entry.totalSolved}</strong> solved
                      </div>
                      <div className="leaderboard-podium-breakdown">
                        <span>E: {entry.easySolved}</span>
                        <span>M: {entry.mediumSolved}</span>
                        <span>H: {entry.hardSolved}</span>
                      </div>
                    </article>
                  );
                })}
              </section>
            )}

            <section className="leaderboard-table-card" aria-label="Student rankings table">
              <div className="leaderboard-table-header">
                <span>Rank</span>
                <span>Student</span>
                <span className="leaderboard-col-num">Solved</span>
                <span className="leaderboard-col-diff">Easy</span>
                <span className="leaderboard-col-diff">Medium</span>
                <span className="leaderboard-col-diff">Hard</span>
              </div>

              <div className="leaderboard-table-body">
                {data.entries.map((entry) => {
                  const tone = getRankAccentTone(entry.rank);
                  return (
                    <div
                      key={`row-${entry.rank}-${entry.displayName}`}
                      className={`leaderboard-row${entry.currentUser ? ' is-current-user' : ''}`}
                    >
                      <div className="leaderboard-cell-rank">
                        <span className={`leaderboard-rank-badge is-${tone}`}>
                          {formatRankLabel(entry.rank)}
                        </span>
                      </div>
                      <div className="leaderboard-cell-student">
                        <span className="leaderboard-avatar is-sm" aria-hidden="true">
                          {entry.initials}
                        </span>
                        <span className="leaderboard-student-name">{entry.displayName}</span>
                        {entry.currentUser && <span className="leaderboard-you-pill">You</span>}
                      </div>
                      <div className="leaderboard-col-num leaderboard-solved-total">
                        {entry.totalSolved}
                      </div>
                      <div className="leaderboard-col-diff diff-text-easy">{entry.easySolved}</div>
                      <div className="leaderboard-col-diff diff-text-medium">{entry.mediumSolved}</div>
                      <div className="leaderboard-col-diff diff-text-hard">{entry.hardSolved}</div>
                    </div>
                  );
                })}
              </div>
            </section>

            {data.totalPages > 1 && (
              <nav className="pagination-bar" aria-label="Leaderboard pagination">
                <span className="pagination-summary">
                  Page {data.page + 1} of {data.totalPages} · {data.totalStudents} students
                </span>
                <div className="pagination-controls">
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => handlePageChange(data.page - 1)}
                    disabled={!data.hasPrevious}
                    aria-label="Previous page"
                  >
                    ← Previous
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    onClick={() => handlePageChange(data.page + 1)}
                    disabled={!data.hasNext}
                    aria-label="Next page"
                  >
                    Next →
                  </button>
                </div>
              </nav>
            )}
          </>
        )}
      </div>
    </section>
  );
}

export default Leaderboard;
