import { useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useBookmarks } from '../hooks/useBookmarks';
import { getSubmissionHistory } from '../services/api';
import BookmarkButton from './BookmarkButton';
import CodingWorkspace from './CodingWorkspace';
import {
  DEFAULT_PROBLEM_TOPIC,
  PROBLEM_DIFFICULTIES,
  PROBLEM_SORT_OPTIONS,
  PROBLEM_STATUSES,
  PROBLEM_TOPICS,
  buildCatalogQueryString,
  buildProblemStatusMap,
  countSolvedProblems,
  filterProblems,
  parseCatalogQueryParams,
  sortProblems
} from '../utils/problemTopics';
import { apiRequestCache } from '../utils/requestCache';
import { resolveWorkspaceProblemList } from '../utils/workspaceStorage';

const PROBLEMS_PAGE_SIZE = 10;

const STATUS_CONFIG = {
  SOLVED: { label: '✓ Solved', className: 'status-solved' },
  ATTEMPTED: { label: 'Attempted', className: 'status-attempted' },
  NEW: { label: 'New', className: 'status-new' }
};

const STATUS_FILTER_LABELS = {
  ALL: 'All statuses',
  SOLVED: 'Solved',
  ATTEMPTED: 'Attempted',
  NEW: 'New'
};

function getInitialCatalogFilters(problemId) {
  if (problemId || typeof window === 'undefined') {
    return parseCatalogQueryParams('');
  }
  return parseCatalogQueryParams(window.location.search);
}

function getDifficultyClass(difficulty) {
  return String(difficulty || '').toLowerCase();
}

function getProblemDescription(problem) {
  return problem.description || 'No short description is available for this problem.';
}

function isCatalogPath(pathname) {
  return pathname === '/problems' || pathname === '/problems/';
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
  onNavigateBookmarks,
  onNavigateDetails,
  onNavigateDashboard,
  onNavigateSubmissionHistory
}) {
  const { authFetch, sessionKey } = useAuth();
  const {
    bookmarkCount,
    isStudentSession,
    mutationError: bookmarkMutationError,
    clearMutationError: clearBookmarkMutationError
  } = useBookmarks();
  const [initialFilters] = useState(() => getInitialCatalogFilters(problemId));
  const [listResult, setListResult] = useState({ key: null, status: 'loading', data: [], error: '' });
  const [submissionsResult, setSubmissionsResult] = useState({ key: null, status: 'loading', data: [], error: '' });
  const [detailResult, setDetailResult] = useState({ key: null, status: 'loading', data: null, error: '' });
  const [searchQuery, setSearchQuery] = useState(initialFilters.searchQuery);
  const [difficultyFilter, setDifficultyFilter] = useState(initialFilters.difficulty);
  const [topicFilter, setTopicFilter] = useState(initialFilters.topic);
  const [statusFilter, setStatusFilter] = useState(initialFilters.status);
  const [sortBy, setSortBy] = useState(initialFilters.sort);
  const [currentPage, setCurrentPage] = useState(initialFilters.page);
  const [listRetry, setListRetry] = useState(0);
  const [submissionsRetry, setSubmissionsRetry] = useState(0);
  const [detailRetry, setDetailRetry] = useState(0);
  const forceSubmissionsRef = useRef(false);
  const forceDetailRef = useRef(false);
  const detailRequestKey = `${problemId}:${detailRetry}`;
  const submissionsRequestKey = `${sessionKey ?? 'anon'}:${listRetry}:${submissionsRetry}`;
  const listStatus = listResult.key === listRetry ? listResult.status : 'loading';
  const listError = listResult.error;
  const problems = listResult.data;
  const submissionsStatus = submissionsResult.key === submissionsRequestKey
    ? submissionsResult.status
    : 'loading';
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

    let active = true;
    const force = forceSubmissionsRef.current;
    forceSubmissionsRef.current = false;

    apiRequestCache.getOrFetch(
      sessionKey,
      'submissions',
      () => getSubmissionHistory(authFetch),
      { force }
    )
      .then((data) => {
        if (!active) return;
        if (!Array.isArray(data)) {
          throw new Error('The submissions service returned an unexpected response.');
        }
        setSubmissionsResult({ key: submissionsRequestKey, status: 'success', data, error: '' });
      })
      .catch((error) => {
        if (!active) return;
        setSubmissionsResult({
          key: submissionsRequestKey,
          status: 'error',
          data: [],
          error: error.message || 'Unable to load submission history.'
        });
      });

    return () => {
      active = false;
    };
  }, [authFetch, sessionKey, problemId, submissionsRequestKey]);

  useEffect(() => {
    if (!problemId || isWorkspace) return undefined;

    let active = true;
    const force = forceDetailRef.current;
    forceDetailRef.current = false;
    const resourceKey = `problem:${encodeURIComponent(problemId)}`;

    apiRequestCache.getOrFetch(
      sessionKey,
      resourceKey,
      () => authFetch(`/api/problems/${encodeURIComponent(problemId)}`, { method: 'GET' }),
      { force }
    )
      .then((data) => {
        if (!active) return;
        if (!data || typeof data !== 'object' || !('id' in data)) {
          throw new Error('The problem service returned an unexpected response.');
        }
        setDetailResult({ key: detailRequestKey, status: 'success', data, error: '' });
      })
      .catch((error) => {
        if (!active) return;
        setDetailResult({
          key: detailRequestKey,
          status: 'error',
          data: null,
          error: error.message || 'Unable to load this problem. Please try again.'
        });
      });

    return () => {
      active = false;
    };
  }, [authFetch, sessionKey, problemId, isWorkspace, detailRequestKey]);

  // Restore catalog filter state on browser back/forward navigation.
  useEffect(() => {
    const handlePopState = () => {
      if (!isCatalogPath(window.location.pathname)) return;
      const parsed = parseCatalogQueryParams(window.location.search);
      setSearchQuery(parsed.searchQuery);
      setDifficultyFilter(parsed.difficulty);
      setTopicFilter(parsed.topic);
      setStatusFilter(parsed.status);
      setSortBy(parsed.sort);
      setCurrentPage(parsed.page);
    };

    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  const problemStatusMap = useMemo(() => {
    if (submissionsStatus !== 'success') {
      return null;
    }
    return buildProblemStatusMap(submissions);
  }, [submissionsStatus, submissions]);

  const progressSummary = useMemo(
    () => countSolvedProblems(problems, problemStatusMap),
    [problems, problemStatusMap]
  );

  const filteredProblems = useMemo(() => {
    const filtered = filterProblems(problems, {
      searchQuery,
      difficulty: difficultyFilter,
      topic: topicFilter,
      status: statusFilter,
      statusMap: problemStatusMap
    });
    return sortProblems(filtered, sortBy, problemStatusMap);
  }, [problems, searchQuery, difficultyFilter, topicFilter, statusFilter, sortBy, problemStatusMap]);

  const totalPages = Math.max(1, Math.ceil(filteredProblems.length / PROBLEMS_PAGE_SIZE));
  const safePage = Math.min(currentPage, totalPages);
  const pageStartIndex = (safePage - 1) * PROBLEMS_PAGE_SIZE;
  const paginatedProblems = useMemo(
    () => filteredProblems.slice(pageStartIndex, pageStartIndex + PROBLEMS_PAGE_SIZE),
    [filteredProblems, pageStartIndex]
  );

  // Persist active catalog filters and page in URL query params without reloading or polluting history.
  useEffect(() => {
    if (problemId || typeof window === 'undefined' || !isCatalogPath(window.location.pathname)) {
      return;
    }

    const nextPage = listStatus === 'success' ? safePage : currentPage;
    const nextSearch = buildCatalogQueryString({
      searchQuery,
      difficulty: difficultyFilter,
      topic: topicFilter,
      status: statusFilter,
      sort: sortBy,
      page: nextPage
    });

    if (nextSearch !== window.location.search) {
      const nextUrl = `${window.location.pathname}${nextSearch}`;
      window.history.replaceState(window.history.state, '', nextUrl);
    }
  }, [problemId, searchQuery, difficultyFilter, topicFilter, statusFilter, sortBy, currentPage, safePage, listStatus]);

  const hasActiveFilters = Boolean(
    searchQuery.trim()
    || difficultyFilter !== 'ALL'
    || topicFilter !== 'ALL'
    || statusFilter !== 'ALL'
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

  const handleTopicChange = (event) => {
    setTopicFilter(event.target.value);
    setCurrentPage(1);
  };

  const handleStatusChange = (event) => {
    setStatusFilter(event.target.value);
    setCurrentPage(1);
  };

  const handleSortChange = (event) => {
    setSortBy(event.target.value);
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
    setTopicFilter('ALL');
    setStatusFilter('ALL');
    setCurrentPage(1);
  };

  const workspaceProblemList = useMemo(
    () => resolveWorkspaceProblemList(problems, filteredProblems, problemId, listStatus === 'success'),
    [problems, filteredProblems, problemId, listStatus]
  );

  if (isWorkspace && problemId) {
    return (
      <CodingWorkspace
        problemId={problemId}
        initialProblems={workspaceProblemList}
        onNavigateDetails={onNavigateDetails}
        onNavigateWorkspace={onNavigateWorkspace}
        onNavigateProblems={onNavigateProblems}
        onNavigateDashboard={onNavigateDashboard}
        onNavigateSubmissionHistory={onNavigateSubmissionHistory}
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
              onRetry={() => {
                forceDetailRef.current = true;
                setDetailRetry((attempt) => attempt + 1);
              }}
              onNavigateDashboard={null}
            />
          )}

          {detailStatus === 'success' && detail && (
            <>
              <header className="problem-detail-header">
                <div className="problem-detail-header-top">
                  <div className="problem-meta-row">
                    <span className={`diff-pill ${getDifficultyClass(detail.difficulty)}`}>
                      {detail.difficulty}
                    </span>
                    <span className="topic-pill">
                      {detail.topic || DEFAULT_PROBLEM_TOPIC}
                    </span>
                    {detail.createdAt && (
                      <span className="category-pill">
                        Added {new Date(detail.createdAt).toLocaleDateString()}
                      </span>
                    )}
                  </div>
                  <BookmarkButton
                    problemId={detail.id}
                    problemTitle={detail.title}
                    showLabel
                  />
                </div>
                <h1 className="problem-detail-title">{detail.title}</h1>
                {bookmarkMutationError && (
                  <div className="catalog-progress-notice bookmark-error-banner" role="alert">
                    <span>{bookmarkMutationError}</span>
                    <button type="button" className="btn btn-ghost btn-sm" onClick={clearBookmarkMutationError}>
                      Dismiss
                    </button>
                  </div>
                )}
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
          <div className="catalog-header-actions">
            {isStudentSession && typeof onNavigateBookmarks === 'function' && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={onNavigateBookmarks}
              >
                Saved ({bookmarkCount})
              </button>
            )}
            <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateDashboard}>
              Student Dashboard
            </button>
          </div>
        </header>

        {bookmarkMutationError && (
          <div className="catalog-progress-notice bookmark-error-banner" role="alert">
            <span>{bookmarkMutationError}</span>
            <button type="button" className="btn btn-ghost btn-sm" onClick={clearBookmarkMutationError}>
              Dismiss
            </button>
          </div>
        )}

        <div className="catalog-filter-bar">
          <div className="catalog-search-wrapper">
            <span className="search-icon" aria-hidden="true">⌕</span>
            <input
              type="search"
              className="catalog-search-input"
              placeholder="Search by title, #ID, topic, or description…"
              value={searchQuery}
              onChange={handleSearchChange}
              aria-label="Search problems by title, ID, topic, or description"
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
          <div className="catalog-filter-controls">
            <div className="catalog-diff-filters" aria-label="Filter problems by difficulty">
              {PROBLEM_DIFFICULTIES.map((difficulty) => (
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
            <select
              className="catalog-topic-select"
              value={topicFilter}
              onChange={handleTopicChange}
              aria-label="Filter problems by topic"
            >
              <option value="ALL">All topics</option>
              {PROBLEM_TOPICS.map((topic) => (
                <option key={topic} value={topic}>{topic}</option>
              ))}
            </select>
            <select
              className="catalog-topic-select catalog-status-select"
              value={statusFilter}
              onChange={handleStatusChange}
              aria-label="Filter problems by solved status"
            >
              {PROBLEM_STATUSES.map((status) => (
                <option key={status} value={status}>{STATUS_FILTER_LABELS[status]}</option>
              ))}
            </select>
            <select
              className="catalog-topic-select catalog-sort-select"
              value={sortBy}
              onChange={handleSortChange}
              aria-label="Sort problems"
            >
              {PROBLEM_SORT_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>{option.label}</option>
              ))}
            </select>
            {hasActiveFilters && (
              <button type="button" className="btn btn-ghost btn-sm catalog-clear-filters" onClick={clearFilters}>
                Clear filters
              </button>
            )}
          </div>
        </div>

        {listStatus === 'success' && submissionsStatus === 'error' && (
          <div className="catalog-progress-notice" role="status" aria-live="polite">
            <span>
              {statusFilter !== 'ALL'
                ? 'Solved status could not be loaded, so status filtering is temporarily paused. The problem catalog is still available.'
                : 'Couldn’t load your solved progress. The problem catalog is still available.'}
            </span>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => {
                forceSubmissionsRef.current = true;
                setSubmissionsRetry((attempt) => attempt + 1);
              }}
            >
              Retry
            </button>
          </div>
        )}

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
            <p>Try adjusting your search, difficulty, topic, or status filters, or clear them to view all problems.</p>
            <button type="button" className="btn btn-secondary btn-sm" onClick={clearFilters}>
              Clear filters
            </button>
          </div>
        )}

        {listStatus === 'success' && problems.length > 0 && (filteredProblems.length > 0 || progressSummary.solved !== null) && (
          <div className="catalog-results-heading" aria-live="polite">
            <span>
              {filteredProblems.length === 0
                ? '0 problems match'
                : totalPages > 1
                  ? `Showing ${pageStartIndex + 1}–${pageStartIndex + paginatedProblems.length} of ${filteredProblems.length} problems`
                  : `${filteredProblems.length} ${filteredProblems.length === 1 ? 'problem' : 'problems'}`}
            </span>
            {progressSummary.solved !== null && progressSummary.total > 0 && (
              <div
                className="catalog-progress-summary"
                aria-label={`${progressSummary.solved} of ${progressSummary.total} problems solved`}
              >
                <span className="catalog-progress-text">
                  {progressSummary.solved} / {progressSummary.total} Solved
                </span>
                <span className="catalog-progress-track" aria-hidden="true">
                  <span
                    className="catalog-progress-fill"
                    style={{
                      width: `${Math.round((progressSummary.solved / progressSummary.total) * 100)}%`
                    }}
                  />
                </span>
              </div>
            )}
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
                <article key={problem.id} className="catalog-problem-card">
                  <button
                    type="button"
                    className="catalog-problem-main"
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
                          <span className="topic-pill">
                            {problem.topic || DEFAULT_PROBLEM_TOPIC}
                          </span>
                          {statusConfig && (
                            <span className={`status-pill ${statusConfig.className}`}>
                              {statusConfig.label}
                            </span>
                          )}
                        </div>
                      </div>
                    </div>
                  </button>
                  <div className="catalog-problem-actions">
                    <BookmarkButton
                      problemId={problem.id}
                      problemTitle={problem.title}
                    />
                    <button
                      type="button"
                      className="btn btn-primary btn-sm catalog-solve-btn"
                      onClick={() => onNavigateWorkspace(problem.id)}
                      aria-label={`Solve ${problem.title}`}
                    >
                      Solve <span aria-hidden="true">→</span>
                    </button>
                    <button
                      type="button"
                      className="view-problem-cta catalog-details-btn"
                      onClick={() => onNavigateProblem(problem.id)}
                      aria-label={`View details for ${problem.title}`}
                    >
                      Details <span className="cta-arrow" aria-hidden="true">→</span>
                    </button>
                  </div>
                </article>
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
