import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { getSubmissionDetails, getSubmissionHistory } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  PRIMARY_VERDICT_OPTIONS,
  VERDICT_LABELS,
  formatMemoryUsage,
  formatVerdict,
  getPassProgress,
  getSubmissionProblemBadges,
  getVerdictGuidance,
  getVerdictTone
} from '../utils/submissionDisplay';

const SUBMISSIONS_PAGE_SIZE = 10;
const PRIMARY_VERDICT_SET = new Set(PRIMARY_VERDICT_OPTIONS);

function formatDateTime(value) {
  if (!value) return 'Date unavailable';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return 'Date unavailable';
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
}

function SubmissionHistory({ onNavigateWorkspace }) {
  const { authFetch, sessionKey } = useAuth();
  const [submissions, setSubmissions] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [historyError, setHistoryError] = useState('');
  const [selectedSubmissionId, setSelectedSubmissionId] = useState(null);
  const [submissionDetails, setSubmissionDetails] = useState(null);
  const [isLoadingDetails, setIsLoadingDetails] = useState(false);
  const [detailsError, setDetailsError] = useState('');
  const [copyStatus, setCopyStatus] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [verdictFilter, setVerdictFilter] = useState('ALL');
  const [languageFilter, setLanguageFilter] = useState('ALL');
  const [sortOrder, setSortOrder] = useState('newest');
  const [currentPage, setCurrentPage] = useState(1);
  const historyRequestId = useRef(0);
  const detailsRequestId = useRef(0);
  const lastTriggerRef = useRef(null);

  const availableLanguages = useMemo(() => {
    const byLower = new Map();
    for (const submission of submissions) {
      const raw = typeof submission?.language === 'string' ? submission.language.trim() : '';
      if (!raw) continue;
      const key = raw.toLowerCase();
      if (!byLower.has(key)) {
        byLower.set(key, raw);
      }
    }
    return Array.from(byLower.values()).sort((a, b) => a.localeCompare(b));
  }, [submissions]);

  const filteredSubmissions = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    const filtered = submissions.filter((submission) => {
      const title = String(submission.problemTitle || `Problem #${submission.problemId ?? ''}`).toLowerCase();
      const problemIdText = String(submission.problemId ?? '').toLowerCase();
      const matchesSearch = !query
        || title.includes(query)
        || problemIdText.includes(query)
        || `#${problemIdText}`.includes(query);

      const normalizedStatus = String(submission.status || '').trim().toUpperCase();
      const matchesVerdict = verdictFilter === 'ALL'
        || (verdictFilter === 'OTHER'
          ? !PRIMARY_VERDICT_SET.has(normalizedStatus)
          : normalizedStatus === verdictFilter);

      const normalizedLang = String(submission.language || '').trim().toLowerCase();
      const matchesLanguage = languageFilter === 'ALL'
        || normalizedLang === languageFilter.toLowerCase();

      return matchesSearch && matchesVerdict && matchesLanguage;
    });

    return [...filtered].sort((a, b) => {
      const timeA = a.submittedAt ? new Date(a.submittedAt).getTime() : 0;
      const timeB = b.submittedAt ? new Date(b.submittedAt).getTime() : 0;
      const validTimeA = Number.isNaN(timeA) ? 0 : timeA;
      const validTimeB = Number.isNaN(timeB) ? 0 : timeB;
      if (validTimeA !== validTimeB) {
        return sortOrder === 'oldest' ? validTimeA - validTimeB : validTimeB - validTimeA;
      }
      const idA = Number(a.id) || 0;
      const idB = Number(b.id) || 0;
      return sortOrder === 'oldest' ? idA - idB : idB - idA;
    });
  }, [submissions, searchQuery, verdictFilter, languageFilter, sortOrder]);

  const totalPages = Math.max(1, Math.ceil(filteredSubmissions.length / SUBMISSIONS_PAGE_SIZE));
  const safePage = Math.min(currentPage, totalPages);
  const pageStartIndex = (safePage - 1) * SUBMISSIONS_PAGE_SIZE;
  const paginatedSubmissions = useMemo(
    () => filteredSubmissions.slice(pageStartIndex, pageStartIndex + SUBMISSIONS_PAGE_SIZE),
    [filteredSubmissions, pageStartIndex]
  );
  const hasActiveFilters = Boolean(searchQuery.trim())
    || verdictFilter !== 'ALL'
    || languageFilter !== 'ALL';

  const clearFilters = () => {
    setSearchQuery('');
    setVerdictFilter('ALL');
    setLanguageFilter('ALL');
    setCurrentPage(1);
  };

  const requestSubmissions = useCallback(async ({ force = false } = {}) => {
    const response = await apiRequestCache.getOrFetch(
      sessionKey,
      'submissions',
      () => getSubmissionHistory(authFetch),
      { force }
    );
    if (!Array.isArray(response)) {
      throw new Error('The submission history service returned an unexpected response.');
    }
    return response;
  }, [authFetch, sessionKey]);

  useEffect(() => {
    let active = true;
    const requestId = historyRequestId.current + 1;
    historyRequestId.current = requestId;

    requestSubmissions()
      .then((response) => {
        if (active && historyRequestId.current === requestId) {
          setHistoryError('');
          setSubmissions(response);
        }
      })
      .catch((error) => {
        if (active && historyRequestId.current === requestId) {
          setHistoryError(error.message || 'Unable to load your submission history. Please try again.');
        }
      })
      .finally(() => {
        if (active && historyRequestId.current === requestId) {
          setIsLoading(false);
        }
      });

    return () => {
      active = false;
      historyRequestId.current += 1;
    };
  }, [requestSubmissions]);

  const fetchSubmissions = useCallback(() => {
    const requestId = historyRequestId.current + 1;
    historyRequestId.current = requestId;
    setIsLoading(true);
    setHistoryError('');
    requestSubmissions({ force: true })
      .then((response) => {
        if (historyRequestId.current === requestId) {
          setHistoryError('');
          setSubmissions(response);
        }
      })
      .catch((error) => {
        if (historyRequestId.current === requestId) {
          setHistoryError(error.message || 'Unable to load your submission history. Please try again.');
        }
      })
      .finally(() => {
        if (historyRequestId.current === requestId) {
          setIsLoading(false);
        }
      });
  }, [requestSubmissions]);

  const closeDetails = useCallback(() => {
    detailsRequestId.current += 1;
    setSelectedSubmissionId(null);
    setSubmissionDetails(null);
    setDetailsError('');
    setCopyStatus('');
    setIsLoadingDetails(false);
    const trigger = lastTriggerRef.current;
    lastTriggerRef.current = null;
    if (trigger && typeof trigger.focus === 'function') {
      requestAnimationFrame(() => trigger.focus());
    }
  }, []);

  useEffect(() => {
    if (selectedSubmissionId == null) return undefined;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') closeDetails();
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [selectedSubmissionId, closeDetails]);

  const openDetails = async (submissionId, triggerElement = null) => {
    const requestId = detailsRequestId.current + 1;
    detailsRequestId.current = requestId;
    lastTriggerRef.current = triggerElement;
    setSelectedSubmissionId(submissionId);
    setSubmissionDetails(null);
    setDetailsError('');
    setCopyStatus('');
    setIsLoadingDetails(true);

    try {
      const response = await getSubmissionDetails(authFetch, submissionId);
      if (!response || typeof response !== 'object' || typeof response.sourceCode !== 'string') {
        throw new Error('The submission details service returned an unexpected response.');
      }
      if (detailsRequestId.current === requestId) {
        setSubmissionDetails(response);
      }
    } catch (error) {
      if (detailsRequestId.current === requestId) {
        setDetailsError(error.message || 'Unable to load this submission. Please try again.');
      }
    } finally {
      if (detailsRequestId.current === requestId) {
        setIsLoadingDetails(false);
      }
    }
  };

  const handleCopyCode = async () => {
    const source = submissionDetails?.sourceCode;
    if (typeof source !== 'string') return;
    try {
      if (typeof navigator === 'undefined' || !navigator.clipboard?.writeText) {
        throw new Error('Clipboard API unavailable');
      }
      await navigator.clipboard.writeText(source);
      setCopyStatus('copied');
    } catch {
      setCopyStatus('error');
    }
  };

  const handleOpenProblem = (problemId) => {
    if (!problemId || typeof onNavigateWorkspace !== 'function') return;
    closeDetails();
    onNavigateWorkspace(problemId);
  };

  return (
    <section className="dashboard-card submission-history-card" aria-labelledby="submission-history-title">
      <div className="dashboard-section-header submission-history-header">
        <div>
          <span className="dashboard-section-eyebrow">YOUR WORK</span>
          <h3 className="dashboard-section-title" id="submission-history-title">Submission History</h3>
          <p className="dashboard-section-desc">
            Review your recent verdicts and open a submission to inspect its source code.
          </p>
        </div>
        <button
          type="button"
          className="btn btn-secondary btn-sm submission-history-refresh"
          onClick={fetchSubmissions}
          disabled={isLoading}
        >
          {isLoading ? 'Refreshing…' : 'Refresh'}
        </button>
      </div>

      {historyError && (
        <div className="submission-history-message error" role="alert">
          <span>{historyError}</span>
          <button type="button" className="btn btn-ghost btn-sm" onClick={fetchSubmissions} disabled={isLoading}>
            Try again
          </button>
        </div>
      )}

      {isLoading && submissions.length === 0 && (
        <div className="submission-history-message" role="status" aria-live="polite">
          <span className="dashboard-spinner" aria-hidden="true" />
          Loading your submissions…
        </div>
      )}

      {!isLoading && !historyError && submissions.length === 0 && (
        <div className="submission-history-empty">
          <span className="submission-history-empty-icon" aria-hidden="true">⌁</span>
          <h4>No submissions yet</h4>
          <p>Submit a solution from a problem workspace and it will appear here.</p>
        </div>
      )}

      {submissions.length > 0 && (
        <div className="submission-history-controls" aria-label="Filter and sort submissions">
          <input
            type="search"
            className="submission-filter-input"
            placeholder="Search problem or #ID…"
            value={searchQuery}
            onChange={(event) => {
              setSearchQuery(event.target.value);
              setCurrentPage(1);
            }}
            aria-label="Search submissions by problem title or ID"
          />
          <select
            className="submission-filter-select"
            value={verdictFilter}
            onChange={(event) => {
              setVerdictFilter(event.target.value);
              setCurrentPage(1);
            }}
            aria-label="Filter submissions by verdict"
          >
            <option value="ALL">All verdicts</option>
            {PRIMARY_VERDICT_OPTIONS.map((status) => (
              <option key={status} value={status}>{VERDICT_LABELS[status]}</option>
            ))}
            <option value="OTHER">Other errors / statuses</option>
          </select>
          <select
            className="submission-filter-select"
            value={languageFilter}
            onChange={(event) => {
              setLanguageFilter(event.target.value);
              setCurrentPage(1);
            }}
            aria-label="Filter submissions by language"
          >
            <option value="ALL">All languages</option>
            {availableLanguages.map((lang) => (
              <option key={lang} value={lang}>{lang}</option>
            ))}
          </select>
          <select
            className="submission-filter-select"
            value={sortOrder}
            onChange={(event) => {
              setSortOrder(event.target.value);
              setCurrentPage(1);
            }}
            aria-label="Sort submissions"
          >
            <option value="newest">Newest first</option>
            <option value="oldest">Oldest first</option>
          </select>
          {hasActiveFilters && (
            <button type="button" className="btn btn-ghost btn-sm" onClick={clearFilters}>
              Clear filters
            </button>
          )}
        </div>
      )}

      {submissions.length > 0 && filteredSubmissions.length === 0 && (
        <div className="submission-history-empty">
          <span className="submission-history-empty-icon" aria-hidden="true">⌕</span>
          <h4>No submissions match these filters</h4>
          <p>Try adjusting your search, verdict, or language filters.</p>
          <button type="button" className="btn btn-secondary btn-sm" onClick={clearFilters}>
            Clear filters
          </button>
        </div>
      )}

      {filteredSubmissions.length > 0 && (
        <>
          {totalPages === 1 && (
            <p className="submission-history-count" aria-live="polite">
              {filteredSubmissions.length} {filteredSubmissions.length === 1 ? 'submission' : 'submissions'}
            </p>
          )}
          <ol
            className="submission-history-list"
            aria-label={sortOrder === 'oldest' ? 'Submissions, oldest first' : 'Submissions, newest first'}
          >
            {paginatedSubmissions.map((submission) => {
              const status = String(submission.status || '').toUpperCase();
              const title = submission.problemTitle || `Problem #${submission.problemId ?? '—'}`;
              const progress = getPassProgress(submission.passedTestCases, submission.totalTestCases);
              const tone = getVerdictTone(status);
              const badges = getSubmissionProblemBadges(submission);
              return (
                <li key={submission.id}>
                  <button
                    type="button"
                    className="submission-history-item"
                    onClick={(event) => openDetails(submission.id, event.currentTarget)}
                    aria-label={`View ${title}, ${formatVerdict(status)} submission details`}
                  >
                    <span className="submission-history-item-top">
                      <span className="submission-history-problem">
                        <span className="submission-history-title-line">
                          <strong>{title}</strong>
                          {(badges.difficultyLabel || badges.topicLabel) && (
                            <span className="submission-context-badges">
                              {badges.difficultyLabel && (
                                <span className={`diff-pill submission-context-pill ${badges.difficultyTone}`}>
                                  {badges.difficultyLabel}
                                </span>
                              )}
                              {badges.topicLabel && (
                                <span className="submission-context-topic">
                                  {badges.topicLabel}
                                </span>
                              )}
                            </span>
                          )}
                        </span>
                        <span>Problem #{submission.problemId ?? '—'} · {submission.language || 'Language unavailable'}</span>
                      </span>
                      <span className={`submission-verdict ${tone}`}>
                        {formatVerdict(status)}
                      </span>
                    </span>
                    <span className="submission-history-item-meta">
                      <span className="submission-tests-cell">
                        <span>Tests: {progress.passed} / {progress.total}</span>
                        {progress.total > 0 && (
                          <span className="submission-pass-track" aria-hidden="true">
                            <span
                              className={`submission-pass-fill ${tone}`}
                              style={{ width: `${progress.percent}%` }}
                            />
                          </span>
                        )}
                      </span>
                      <span>Execution: {submission.executionTimeMs != null
                        ? `${submission.executionTimeMs} ms`
                        : 'N/A'}</span>
                      <span>Memory: {formatMemoryUsage(submission.memoryKb)}</span>
                      <time dateTime={submission.submittedAt || undefined}>
                        {formatDateTime(submission.submittedAt)}
                      </time>
                      <span className="submission-history-open-label">View details →</span>
                    </span>
                  </button>
                </li>
              );
            })}
          </ol>

          {totalPages > 1 && (
            <nav className="pagination-bar" aria-label="Submission history pagination">
              <span className="pagination-summary">
                Showing {pageStartIndex + 1}–{pageStartIndex + paginatedSubmissions.length} of {filteredSubmissions.length}
              </span>
              <div className="pagination-controls">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => setCurrentPage(Math.max(1, safePage - 1))}
                  disabled={safePage <= 1}
                  aria-label="Previous submissions page"
                >
                  ← Previous
                </button>
                <span className="pagination-page-indicator" aria-current="page">
                  Page {safePage} of {totalPages}
                </span>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => setCurrentPage(Math.min(totalPages, safePage + 1))}
                  disabled={safePage >= totalPages}
                  aria-label="Next submissions page"
                >
                  Next →
                </button>
              </div>
            </nav>
          )}
        </>
      )}

      {selectedSubmissionId != null && (
        <div
          className="submission-details-backdrop"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) closeDetails();
          }}
        >
          <section
            className="submission-details-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="submission-details-title"
          >
            <div className="submission-details-header">
              <div>
                <span className="dashboard-section-eyebrow">SUBMISSION #{selectedSubmissionId}</span>
                <h3 id="submission-details-title">
                  {submissionDetails?.problemTitle || 'Submission details'}
                </h3>
              </div>
              <button
                type="button"
                className="btn btn-ghost btn-sm submission-details-close"
                onClick={closeDetails}
                aria-label="Close submission details"
              >
                Close
              </button>
            </div>

            {isLoadingDetails && (
              <div className="submission-history-message" role="status">
                <span className="dashboard-spinner" aria-hidden="true" />
                Loading submission details…
              </div>
            )}
            {detailsError && <p className="submission-history-message error" role="alert">{detailsError}</p>}
            {submissionDetails && (() => {
              const detailsStatus = String(submissionDetails.status || '').toUpperCase();
              const detailsTone = getVerdictTone(detailsStatus);
              const detailsProgress = getPassProgress(
                submissionDetails.passedTestCases,
                submissionDetails.totalTestCases
              );
              const detailsGuidance = getVerdictGuidance(detailsStatus);
              const detailsBadges = getSubmissionProblemBadges(submissionDetails);

              return (
                <>
                  <div className="submission-details-summary">
                    <span className={`submission-verdict ${detailsTone}`}>
                      {formatVerdict(detailsStatus)}
                    </span>
                    {detailsBadges.difficultyLabel && (
                      <span className={`diff-pill submission-context-pill ${detailsBadges.difficultyTone}`}>
                        {detailsBadges.difficultyLabel}
                      </span>
                    )}
                    {detailsBadges.topicLabel && (
                      <span className="submission-context-topic">
                        {detailsBadges.topicLabel}
                      </span>
                    )}
                    <span className="submission-language-tag">
                      {submissionDetails.language || 'Language unavailable'}
                    </span>
                    <span className="submission-tests-cell">
                      <span>Tests: {detailsProgress.passed} / {detailsProgress.total}</span>
                      {detailsProgress.total > 0 && (
                        <span className="submission-pass-track" aria-hidden="true">
                          <span
                            className={`submission-pass-fill ${detailsTone}`}
                            style={{ width: `${detailsProgress.percent}%` }}
                          />
                        </span>
                      )}
                    </span>
                    <span>Execution: {submissionDetails.executionTimeMs != null
                      ? `${submissionDetails.executionTimeMs} ms`
                      : 'N/A'}</span>
                    <span>Memory: {formatMemoryUsage(submissionDetails.memoryKb)}</span>
                    <time dateTime={submissionDetails.submittedAt || undefined}>
                      {formatDateTime(submissionDetails.submittedAt)}
                    </time>
                  </div>

                  {detailsGuidance && (
                    <p className={`submission-guidance-note ${detailsTone}`} role="note">
                      {detailsGuidance}
                    </p>
                  )}

                  <div className="submission-details-source">
                    <div className="submission-details-source-header">
                      <h4>Submitted source code</h4>
                      <div className="submission-details-actions">
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={handleCopyCode}
                        >
                          {copyStatus === 'copied'
                            ? 'Copied!'
                            : copyStatus === 'error'
                              ? 'Copy failed'
                              : 'Copy code'}
                        </button>
                        {submissionDetails.problemId && typeof onNavigateWorkspace === 'function' && (
                          <button
                            type="button"
                            className="btn btn-primary btn-sm"
                            onClick={() => handleOpenProblem(submissionDetails.problemId)}
                          >
                            {detailsStatus === 'ACCEPTED' ? 'Open problem →' : 'Solve again →'}
                          </button>
                        )}
                      </div>
                    </div>
                    {copyStatus === 'error' && (
                      <p className="submission-copy-feedback error" role="alert">
                        Unable to copy automatically. Select the code below and copy manually.
                      </p>
                    )}
                    {copyStatus === 'copied' && (
                      <p className="submission-copy-feedback success" role="status">
                        Source code copied to clipboard.
                      </p>
                    )}
                    <pre><code>{submissionDetails.sourceCode}</code></pre>
                  </div>
                </>
              );
            })()}
          </section>
        </div>
      )}
    </section>
  );
}

export default SubmissionHistory;
