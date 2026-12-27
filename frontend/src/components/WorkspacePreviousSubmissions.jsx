import { useState } from 'react';
import { canLoadSubmissionIntoEditor } from '../utils/workspaceStorage';
import {
  formatMemoryUsage,
  formatVerdict,
  getPassProgress,
  getVerdictGuidance,
  getVerdictTone
} from '../utils/submissionDisplay';

function formatDateTime(value) {
  if (!value) return 'Date unavailable';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return 'Date unavailable';
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
}

/**
 * Compact previous-submissions viewer rendered inside the CodingWorkspace left panel.
 * Reuses submissionDisplay.js for verdict labels, tones, guidance, and memory formatting.
 */
function WorkspacePreviousSubmissions({
  submissions,
  isLoading = false,
  error = '',
  onRetry,
  selectedSubmissionId = null,
  submissionDetails = null,
  isLoadingDetails = false,
  detailsError = '',
  onOpenDetails,
  onRetryDetails,
  onCloseDetails,
  onLoadInEditor,
  activeProblemId = null,
  onNavigateSubmissionHistory
}) {
  const [copyStatus, setCopyStatus] = useState('');
  const [loadedInEditorId, setLoadedInEditorId] = useState(null);

  const handleBack = () => {
    setCopyStatus('');
    setLoadedInEditorId(null);
    onCloseDetails();
  };

  const handleLoadInEditor = () => {
    if (!canLoadSubmissionIntoEditor(submissionDetails, activeProblemId) || typeof onLoadInEditor !== 'function') {
      return;
    }
    const loaded = onLoadInEditor(submissionDetails);
    if (loaded !== false) {
      setLoadedInEditorId(submissionDetails.id ?? selectedSubmissionId);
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

  if (selectedSubmissionId != null) {
    const detailsStatus = String(submissionDetails?.status || '').toUpperCase();
    const detailsTone = getVerdictTone(detailsStatus);
    const detailsProgress = getPassProgress(
      submissionDetails?.passedTestCases,
      submissionDetails?.totalTestCases
    );
    const detailsGuidance = getVerdictGuidance(detailsStatus);

    return (
      <div className="workspace-prev-submissions" aria-label="Previous submission details">
        <div className="workspace-prev-detail-nav">
          <button type="button" className="btn btn-ghost btn-sm" onClick={handleBack}>
            ← Back to attempts
          </button>
          <span className="workspace-prev-id">Submission #{selectedSubmissionId}</span>
        </div>

        {isLoadingDetails && (
          <div className="workspace-prev-state" role="status" aria-live="polite">
            <span className="problems-loading-spinner workspace-run-spinner" aria-hidden="true" />
            <span>Loading source code…</span>
          </div>
        )}

        {!isLoadingDetails && detailsError && (
          <div className="workspace-prev-error" role="alert">
            <p>{detailsError}</p>
            {onRetryDetails && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => onRetryDetails(selectedSubmissionId)}
              >
                Try again
              </button>
            )}
          </div>
        )}

        {!isLoadingDetails && !detailsError && submissionDetails && (
          <div className="workspace-prev-detail">
            <div className="workspace-prev-detail-meta">
              <span className={`submission-verdict ${detailsTone}`}>
                {formatVerdict(detailsStatus)}
              </span>
              <span className="submission-language-tag">
                {submissionDetails.language || 'Unknown'}
              </span>
              <time dateTime={submissionDetails.submittedAt || undefined}>
                {formatDateTime(submissionDetails.submittedAt)}
              </time>
            </div>

            <div className="workspace-prev-detail-stats">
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
              <span>
                Time: {submissionDetails.executionTimeMs != null
                  ? `${submissionDetails.executionTimeMs} ms`
                  : 'N/A'}
              </span>
              <span>Memory: {formatMemoryUsage(submissionDetails.memoryKb)}</span>
            </div>

            {detailsGuidance && (
              <p className={`submission-guidance-note ${detailsTone}`} role="note">
                {detailsGuidance}
              </p>
            )}

            <div className="workspace-prev-source">
              <div className="workspace-prev-source-header">
                <span>Submitted code</span>
                <div className="workspace-prev-source-actions">
                  {typeof onLoadInEditor === 'function' && canLoadSubmissionIntoEditor(submissionDetails, activeProblemId) && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm workspace-load-editor-btn"
                      onClick={handleLoadInEditor}
                    >
                      {loadedInEditorId === (submissionDetails.id ?? selectedSubmissionId)
                        ? 'Loaded in Editor'
                        : 'Load in Editor'}
                    </button>
                  )}
                  <button type="button" className="btn btn-secondary btn-sm" onClick={handleCopyCode}>
                    {copyStatus === 'copied'
                      ? 'Copied!'
                      : copyStatus === 'error'
                        ? 'Copy failed'
                        : 'Copy code'}
                  </button>
                </div>
              </div>
              {copyStatus === 'error' && (
                <p className="submission-copy-feedback error" role="alert">
                  Unable to copy automatically. Select the code below to copy manually.
                </p>
              )}
              <pre><code>{submissionDetails.sourceCode}</code></pre>
            </div>
          </div>
        )}

        {typeof onNavigateSubmissionHistory === 'function' && (
          <div className="workspace-prev-footer">
            <button
              type="button"
              className="btn btn-ghost btn-sm workspace-prev-history-link"
              onClick={onNavigateSubmissionHistory}
            >
              View full Submission History →
            </button>
          </div>
        )}
      </div>
    );
  }

  return (
    <div className="workspace-prev-submissions" aria-label="Previous submissions for this problem">
      <div className="workspace-prev-header">
        <span>Attempts for this problem</span>
        {!isLoading && (
          <button type="button" className="btn btn-ghost btn-sm" onClick={onRetry}>
            Refresh
          </button>
        )}
      </div>

      {isLoading && submissions.length === 0 && (
        <div className="workspace-prev-state" role="status" aria-live="polite">
          <span className="problems-loading-spinner workspace-run-spinner" aria-hidden="true" />
          <span>Loading previous submissions…</span>
        </div>
      )}

      {!isLoading && error && (
        <div className="workspace-prev-error" role="alert">
          <p>{error}</p>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onRetry}>
            Try again
          </button>
        </div>
      )}

      {!isLoading && !error && submissions.length === 0 && (
        <div className="workspace-prev-empty">
          <p>No previous submissions for this problem yet.</p>
          <span>Submit your solution to save your first attempt here.</span>
        </div>
      )}

      {submissions.length > 0 && (
        <ol className="workspace-prev-list">
          {submissions.map((submission) => {
            const status = String(submission.status || '').toUpperCase();
            const tone = getVerdictTone(status);
            const progress = getPassProgress(submission.passedTestCases, submission.totalTestCases);

            return (
              <li key={submission.id}>
                <button
                  type="button"
                  className="workspace-prev-item"
                  onClick={() => {
                    setCopyStatus('');
                    setLoadedInEditorId(null);
                    onOpenDetails(submission.id);
                  }}
                >
                  <span className="workspace-prev-item-top">
                    <span className={`submission-verdict ${tone}`}>
                      {formatVerdict(status)}
                    </span>
                    <span className="submission-language-tag">
                      {submission.language || 'Unknown'}
                    </span>
                    <time dateTime={submission.submittedAt || undefined}>
                      {formatDateTime(submission.submittedAt)}
                    </time>
                  </span>
                  <span className="workspace-prev-item-meta">
                    <span className="submission-tests-cell">
                      <span>{progress.passed} / {progress.total} passed</span>
                      {progress.total > 0 && (
                        <span className="submission-pass-track" aria-hidden="true">
                          <span
                            className={`submission-pass-fill ${tone}`}
                            style={{ width: `${progress.percent}%` }}
                          />
                        </span>
                      )}
                    </span>
                    <span>
                      {submission.executionTimeMs != null ? `${submission.executionTimeMs} ms` : 'N/A'}
                    </span>
                    <span>{formatMemoryUsage(submission.memoryKb)}</span>
                    <span className="workspace-prev-open">View →</span>
                  </span>
                </button>
              </li>
            );
          })}
        </ol>
      )}

      {typeof onNavigateSubmissionHistory === 'function' && (
        <div className="workspace-prev-footer">
          <button
            type="button"
            className="btn btn-ghost btn-sm workspace-prev-history-link"
            onClick={onNavigateSubmissionHistory}
          >
            View full Submission History →
          </button>
        </div>
      )}
    </div>
  );
}

export default WorkspacePreviousSubmissions;
