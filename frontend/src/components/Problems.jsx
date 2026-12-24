import { useEffect, useMemo, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import CodingWorkspace from './CodingWorkspace';

const DIFFICULTIES = ['ALL', 'EASY', 'MEDIUM', 'HARD'];
const PROBLEMS_PAGE_SIZE = 10;

const STATUS_CONFIG = {
  SOLVED: { label: '✓ Solved', className: 'status-solved' },
  ATTEMPTED: { label: 'Attempted', className: 'status-attempted' },
  NEW: { label: 'New', className: 'status-new' }
};

function getDifficultyClass(difficulty) {
  return String(difficulty || '').toLowerCase();
}

function getProblemDescription(problem) {
  return problem.description || 'No short description is available for this problem.';
}

function RequestError({ error, onRetry, onNavigateDashboard }) {
  return (
    <div className="problems-state-card" role="alert">
      <span className="problems-state-icon" aria-hidden="true">!</span>
      <h2>We couldn’t load the problems</h2>
      <p>{error}</p>
      {onRetry && (
        <button type="button" className="btn btn-primary btn-sm" onClick={onRetry}>
          Try again
        </button>
      )}
      {onNavigateDashboard && (
        <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateDashboard}>
          Back to dashboard
        </button>
      )}
    </div>
  );
}

function Problems({
  problemId,
  isWorkspace,
  onNavigateProblem,
  onNavigateWorkspace,
  onNavigateProblems,
  onNavigateDetails,
  onNavigateDashboard
}) {
  const { authFetch } = useAuth();
  const [listResult, setListResult] = useState({ key: null, status: 'loading', data: [], error: '' });
  const [submissionsResult, setSubmissionsResult] = useState({ key: null, status: 'loading', data: [], error: '' });
  const [detailResult, setDetailResult] = useState({ key: null, status: 'loading', data: null, error: '' });
  const [searchQuery, setSearchQuery] = useState('');
  const [difficultyFilter, setDifficultyFilter] = useState('ALL');
  const [currentPage, setCurrentPage] = useState(1);
  const [listRetry, setListRetry] = useState(0);
  const [detailRetry, setDetailRetry] = useState(0);
  const detailRequestKey = `${problemId}:${detailRetry}`;
  const listStatus = listResult.key === listRetry ? listResult.status : 'loading';
  const listError = listResult.error;
  const problems = listResult.data;
  const submissionsStatus = submissionsResult.key === listRetry ? submissionsResult.status : 'loading';
  const submissions = submissionsResult.data;
  const detailStatus = detailResult.key === detailRequestKey ? detailResult.status : 'loading';
  const detailError = detailResult.error;
  const detail = detailResult.data;

  useEffect(() => {
    if (problemId) return undefined;

    const controller = new AbortController();

    authFetch('/api/problems', { method: 'GET', signal: controller.signal })
      .then((data) => {
        if (!Array.isArray(data)) {
          throw new Error('The problems service returned an unexpected response.');
        }
        setListResult({ key: listRetry, status: 'success', data, error: '' });
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        setListResult({
          key: listRetry,
          status: 'error',
          data: [],
          error: error.message || 'Unable to load problems. Please try again.'
        });
      });

    return () => controller.abort();
  }, [authFetch, problemId, listRetry]);

  useEffect(() => {
    if (problemId) return undefined;

    const controller = new AbortController();

    authFetch('/api/submissions', { method: 'GET', signal: controller.signal })
      .then((data) => {
        if (!Array.isArray(data)) {
          throw new Error('The submissions service returned an unexpected response.');
        }
        setSubmissionsResult({ key: listRetry, status: 'success', data, error: '' });
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        setSubmissionsResult({
          key: listRetry,
          status: 'error',
          data: [],
          error: error.message || 'Unable to load submission history.'
        });
      });

    return () => controller.abort();
  }, [authFetch, problemId, listRetry]);

  useEffect(() => {
    if (!problemId || isWorkspace) return undefined;

    const controller = new AbortController();

    authFetch(`/api/problems/${encodeURIComponent(problemId)}`, {
      method: 'GET',
      signal: controller.signal
    })
      .then((data) => {
        if (!data || typeof data !== 'object' || !('id' in data)) {
          throw new Error('The problem service returned an unexpected response.');
        }
        setDetailResult({ key: detailRequestKey, status: 'success', data, error: '' });
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        setDetailResult({
          key: detailRequestKey,
          status: 'error',
          data: null,
          error: error.message || 'Unable to load this problem. Please try again.'
        });
      });

    return () => controller.abort();
  }, [authFetch, problemId, isWorkspace, detailRequestKey]);

  const problemStatusMap = useMemo(() => {
    if (submissionsStatus !== 'success' || !Array.isArray(submissions)) {
      return null;
    }

    const map = new Map();
    for (const submission of submissions) {
      if (!submission || submission.problemId == null) continue;
      const numericId = Number(submission.problemId);
      if (!Number.isInteger(numericId) || numericId <= 0) continue;

      const rawStatus = String(submission.status || '').trim().toUpperCase();
      const isAccepted = rawStatus === 'ACCEPTED';
      const current = map.get(numericId);

      if (isAccepted) {
        map.set(numericId, 'SOLVED');
      } else if (current !== 'SOLVED') {
        map.set(numericId, 'ATTEMPTED');
      }
    }
    return map;
  }, [submissionsStatus, submissions]);

  const filteredProblems = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return problems.filter((problem) => {
      const matchesTitle = String(problem.title || '').toLowerCase().includes(query);
      const matchesDifficulty = difficultyFilter === 'ALL'
        || String(problem.difficulty || '').toUpperCase() === difficultyFilter;
      return matchesTitle && matchesDifficulty;
    });
  }, [problems, searchQuery, difficultyFilter]);

  const totalPages = Math.max(1, Math.ceil(filteredProblems.length / PROBLEMS_PAGE_SIZE));
  const safePage = Math.min(currentPage, totalPages);
  const pageStartIndex = (safePage - 1) * PROBLEMS_PAGE_SIZE;
  const paginatedProblems = useMemo(
    () => filteredProblems.slice(pageStartIndex, pageStartIndex + PROBLEMS_PAGE_SIZE),
    [filteredProblems, pageStartIndex]
  );

  const handleSearchChange = (event) => {
    setSearchQuery(event.target.value);
    setCurrentPage(1);
  };

  const handleClearSearch = () => {
    setSearchQuery('');
    setCurrentPage(1);
  };

  const handleDifficultyChange = (difficulty) => {
    setDifficultyFilter(difficulty);
    setCurrentPage(1);
  };

  const handlePageChange = (nextPage) => {
    const clamped = Math.max(1, Math.min(totalPages, nextPage));
    setCurrentPage(clamped);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const clearFilters = () => {
    setSearchQuery('');
    setDifficultyFilter('ALL');
    setCurrentPage(1);
  };

  if (isWorkspace && problemId) {
    return (
      <CodingWorkspace
        problemId={problemId}
        initialProblems={listStatus === 'success' ? problems : null}
        onNavigateDetails={onNavigateDetails}
        onNavigateWorkspace={onNavigateWorkspace}
        onNavigateProblems={onNavigateProblems}
        onNavigateDashboard={onNavigateDashboard}
      />
    );
  }

  if (problemId) {
    return (
      <section className="problem-detail-wrapper">
        <div className="problem-detail-container">
          <div className="detail-top-nav">
            <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateProblems}>
              ← Back to Problems
            </button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateDashboard}>
              Student Dashboard
            </button>
          </div>

          {detailStatus === 'loading' && (
            <div className="problems-state-card" role="status" aria-live="polite">
              <span className="problems-loading-spinner" aria-hidden="true" />
              <h2>Loading problem details…</h2>
              <p>Retrieving the complete problem statement.</p>
            </div>
          )}

          {detailStatus === 'error' && (
            <RequestError
              error={detailError}
              onRetry={() => setDetailRetry((attempt) => attempt + 1)}
              onNavigateDashboard={null}
            />
          )}

          {detailStatus === 'success' && detail && (
            <>
              <header className="problem-detail-header">
                <div className="problem-meta-row">
                  <span className={`diff-pill ${getDifficultyClass(detail.difficulty)}`}>
                    {detail.difficulty}
                  </span>
                  {detail.createdAt && (
                    <span className="category-pill">
                      Added {new Date(detail.createdAt).toLocaleDateString()}
                    </span>
                  )}
                </div>
                <h1 className="problem-detail-title">{detail.title}</h1>
              </header>

              <article className="problem-detail-card">
                <section className="problem-content-section">
                  <h2 className="detail-card-heading">Problem Description</h2>
                  <div className="problem-detail-copy">{detail.description}</div>
                </section>

                <div className="problem-spec-grid">
                  <section className="problem-content-section">
                    <h2 className="detail-card-heading">Input</h2>
                    <div className="problem-detail-copy">{detail.inputDescription}</div>
                  </section>
                  <section className="problem-content-section">
                    <h2 className="detail-card-heading">Output</h2>
                    <div className="problem-detail-copy">{detail.outputDescription}</div>
                  </section>
                </div>

                <div className="problem-spec-grid">
                  <section className="problem-content-section">
                    <h2 className="detail-card-heading">Sample Input</h2>
                    <pre className="problem-data-block">{detail.sampleInput}</pre>
                  </section>
                  <section className="problem-content-section">
                    <h2 className="detail-card-heading">Sample Output</h2>
                    <pre className="problem-data-block">{detail.sampleOutput}</pre>
                  </section>
                </div>

                <section className="problem-content-section">
                  <h2 className="detail-card-heading">Constraints</h2>
                  <pre className="problem-detail-copy problem-constraints">{detail.constraints}</pre>
                </section>
              </article>
              <div className="enter-workspace-banner">
                <div className="enter-workspace-info">
                  <h2>Ready to solve this problem?</h2>
                  <p>Open your coding workspace, choose a language, and start writing your solution.</p>
                </div>
                <button
                  type="button"
                  className="btn btn-primary enter-workspace-btn"
                  onClick={() => onNavigateWorkspace(detail.id)}
                >
                  Start Solving <span aria-hidden="true">→</span>
                </button>
              </div>
            </>
          )}
        </div>
      </section>
    );
  }

  return (
    <section className="problems-catalog-wrapper">
      <div className="problems-catalog-container">
        <header className="catalog-header">
          <div className="catalog-header-text">
            <span className="catalog-badge">CODECLIMB CHALLENGES</span>
            <h1 className="catalog-title">Explore Problems</h1>
            <p className="catalog-subtitle">
              Browse real programming challenges, review the complete requirements, and build your problem-solving skills.
            </p>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateDashboard}>
            Student Dashboard
          </button>
        </header>

        <div className="catalog-filter-bar">
          <div className="catalog-search-wrapper">
            <span className="search-icon" aria-hidden="true">⌕</span>
            <input
              type="search"
              className="catalog-search-input"
              placeholder="Search by problem title…"
              value={searchQuery}
              onChange={handleSearchChange}
              aria-label="Search problems by title"
            />
            {searchQuery && (
              <button
                type="button"
                className="search-clear-btn"
                onClick={handleClearSearch}
                aria-label="Clear search"
              >
                ×
              </button>
            )}
          </div>
          <div className="catalog-diff-filters" aria-label="Filter problems by difficulty">
            {DIFFICULTIES.map((difficulty) => (
              <button
                key={difficulty}
                type="button"
                className={`diff-filter-btn ${difficultyFilter === difficulty ? 'active' : ''}`}
                aria-pressed={difficultyFilter === difficulty}
                onClick={() => handleDifficultyChange(difficulty)}
              >
                {difficulty === 'ALL' ? 'All difficulties' : difficulty[0] + difficulty.slice(1).toLowerCase()}
              </button>
            ))}
          </div>
          {(searchQuery || difficultyFilter !== 'ALL') && (
            <button type="button" className="btn btn-ghost btn-sm catalog-clear-filters" onClick={clearFilters}>
              Clear filters
            </button>
          )}
        </div>

        {listStatus === 'loading' && (
          <div className="problems-state-card" role="status" aria-live="polite">
            <span className="problems-loading-spinner" aria-hidden="true" />
            <h2>Loading problems…</h2>
            <p>Connecting to the CodeClimb problems service.</p>
          </div>
        )}

        {listStatus === 'error' && (
          <RequestError
            error={listError}
            onRetry={() => setListRetry((attempt) => attempt + 1)}
            onNavigateDashboard={onNavigateDashboard}
          />
        )}

        {listStatus === 'success' && problems.length === 0 && (
          <div className="problems-state-card">
            <span className="problems-state-icon" aria-hidden="true">⌁</span>
            <h2>No problems published yet</h2>
            <p>There are no challenges available right now. Please check back later.</p>
          </div>
        )}

        {listStatus === 'success' && problems.length > 0 && filteredProblems.length === 0 && (
          <div className="catalog-empty-state">
            <span className="empty-icon" aria-hidden="true">⌕</span>
            <h2>No problems match these filters</h2>
            <p>Try a different title or difficulty, or clear your filters.</p>
            <button type="button" className="btn btn-secondary btn-sm" onClick={clearFilters}>
              Clear filters
            </button>
          </div>
        )}

        {listStatus === 'success' && filteredProblems.length > 0 && (
          <div className="catalog-results-heading" aria-live="polite">
            <span>
              {totalPages > 1
                ? `Showing ${pageStartIndex + 1}–${pageStartIndex + paginatedProblems.length} of ${filteredProblems.length} problems`
                : `${filteredProblems.length} ${filteredProblems.length === 1 ? 'problem' : 'problems'}`}
            </span>
          </div>
        )}

        {listStatus === 'success' && filteredProblems.length > 0 && (
          <div className="catalog-problems-list">
            {paginatedProblems.map((problem) => {
              const problemStatus = problemStatusMap
                ? (problemStatusMap.get(Number(problem.id)) || 'NEW')
                : null;
              const statusConfig = problemStatus ? STATUS_CONFIG[problemStatus] : null;

              return (
                <button
                  key={problem.id}
                  type="button"
                  className="catalog-problem-card"
                  onClick={() => onNavigateProblem(problem.id)}
                >
                  <div className="problem-card-left">
                    <span className="problem-number-badge">#{problem.id}</span>
                    <div className="problem-info">
                      <h2 className="problem-card-title">{problem.title}</h2>
                      <p className="problem-card-description">
                        {getProblemDescription(problem)}
                      </p>
                      <div className="problem-card-tags">
                        <span className={`diff-pill ${getDifficultyClass(problem.difficulty)}`}>
                          {problem.difficulty}
                        </span>
                        {statusConfig && (
                          <span className={`status-pill ${statusConfig.className}`}>
                            {statusConfig.label}
                          </span>
                        )}
                      </div>
                    </div>
                  </div>
                  <span className="view-problem-cta">
                    View problem <span className="cta-arrow" aria-hidden="true">→</span>
                  </span>
                </button>
              );
            })}
          </div>
        )}

        {listStatus === 'success' && totalPages > 1 && (
          <nav className="pagination-bar" aria-label="Problems pagination">
            <span className="pagination-summary">
              Showing {pageStartIndex + 1}–{pageStartIndex + paginatedProblems.length} of {filteredProblems.length}
            </span>
            <div className="pagination-controls">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => handlePageChange(safePage - 1)}
                disabled={safePage <= 1}
                aria-label="Previous page"
              >
                ← Previous
              </button>
              <span className="pagination-page-indicator" aria-current="page">
                Page {safePage} of {totalPages}
              </span>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => handlePageChange(safePage + 1)}
                disabled={safePage >= totalPages}
                aria-label="Next page"
              >
                Next →
              </button>
            </div>
          </nav>
        )}
      </div>
    </section>
  );
}

export default Problems;
