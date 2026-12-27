import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  completeRoadmapStep,
  getStudentRoadmap,
  resetRoadmapProgress,
  uncompleteRoadmapStep
} from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  findRecommendedStep,
  getDifficultyStageMeta,
  getRoadmapStatusMeta,
  getUnmetPrerequisites,
  normalizeRoadmapPayload
} from '../utils/roadmap';

const ROADMAP_RESOURCE_KEY = 'roadmap';

function formatStepOrder(order) {
  const num = Number(order);
  return Number.isFinite(num) && num > 0 ? String(num).padStart(2, '0') : '--';
}

function Roadmap({ onNavigateWorkspace, onNavigateProblems, onNavigateDashboard }) {
  const { authFetch, sessionKey } = useAuth();
  const [state, setState] = useState({
    sessionKey: null,
    status: 'loading',
    data: normalizeRoadmapPayload(null),
    error: ''
  });
  const [pendingStepId, setPendingStepId] = useState(null);
  const [isResetting, setIsResetting] = useState(false);
  const [mutationError, setMutationError] = useState('');
  const sessionKeyRef = useRef(sessionKey);
  useEffect(() => {
    sessionKeyRef.current = sessionKey;
  }, [sessionKey]);

  const current = state.sessionKey === sessionKey
    ? state
    : { sessionKey, status: 'loading', data: normalizeRoadmapPayload(null), error: '' };

  const loadRoadmap = useCallback(async ({ force = false } = {}) => {
    const requestSessionKey = sessionKeyRef.current;
    if (!requestSessionKey) return;

    setState((prev) => ({
      sessionKey: requestSessionKey,
      status: 'loading',
      data: prev.sessionKey === requestSessionKey ? prev.data : normalizeRoadmapPayload(null),
      error: ''
    }));

    try {
      const payload = await apiRequestCache.getOrFetch(
        requestSessionKey,
        ROADMAP_RESOURCE_KEY,
        () => getStudentRoadmap(authFetch),
        { force }
      );
      if (sessionKeyRef.current === requestSessionKey) {
        setState({
          sessionKey: requestSessionKey,
          status: 'success',
          data: normalizeRoadmapPayload(payload),
          error: ''
        });
      }
    } catch (error) {
      if (sessionKeyRef.current === requestSessionKey) {
        setState((prev) => ({
          sessionKey: requestSessionKey,
          status: 'error',
          data: prev.sessionKey === requestSessionKey ? prev.data : normalizeRoadmapPayload(null),
          error: error?.message || 'Unable to load your learning roadmap. Please try again.'
        }));
      }
    }
  }, [authFetch]);

  useEffect(() => {
    if (!sessionKey) return undefined;
    loadRoadmap();
    return undefined;
  }, [sessionKey, loadRoadmap]);

  const applyUpdatedRoadmap = useCallback((requestSessionKey, payload) => {
    apiRequestCache.invalidate(requestSessionKey, ROADMAP_RESOURCE_KEY);
    if (sessionKeyRef.current === requestSessionKey) {
      setState({
        sessionKey: requestSessionKey,
        status: 'success',
        data: normalizeRoadmapPayload(payload),
        error: ''
      });
    }
  }, []);

  const handleToggleComplete = async (step) => {
    if (!step || pendingStepId !== null || isResetting) return;
    const requestSessionKey = sessionKeyRef.current;
    if (!requestSessionKey) return;

    setPendingStepId(step.id);
    setMutationError('');
    try {
      const payload = step.completed
        ? await uncompleteRoadmapStep(authFetch, step.id)
        : await completeRoadmapStep(authFetch, step.id);
      applyUpdatedRoadmap(requestSessionKey, payload);
    } catch (error) {
      if (sessionKeyRef.current === requestSessionKey) {
        setMutationError(error?.message || 'Unable to update roadmap progress. Please try again.');
      }
    } finally {
      if (sessionKeyRef.current === requestSessionKey) {
        setPendingStepId(null);
      }
    }
  };

  const handleResetProgress = async () => {
    if (isResetting || pendingStepId !== null || current.data.summary.completedSteps === 0) return;
    const confirmed = window.confirm(
      'Reset all completed roadmap steps? Your problem submissions and bookmarks will not be affected.'
    );
    if (!confirmed) return;

    const requestSessionKey = sessionKeyRef.current;
    if (!requestSessionKey) return;

    setIsResetting(true);
    setMutationError('');
    try {
      const payload = await resetRoadmapProgress(authFetch);
      applyUpdatedRoadmap(requestSessionKey, payload);
    } catch (error) {
      if (sessionKeyRef.current === requestSessionKey) {
        setMutationError(error?.message || 'Unable to reset roadmap progress. Please try again.');
      }
    } finally {
      if (sessionKeyRef.current === requestSessionKey) {
        setIsResetting(false);
      }
    }
  };

  const { summary, stages } = current.data;
  const recommendedStep = useMemo(
    () => findRecommendedStep(stages, summary.nextRecommendedStepId),
    [stages, summary.nextRecommendedStepId]
  );

  return (
    <section className="problems-catalog-wrapper roadmap-wrapper">
      <div className="problems-catalog-container roadmap-container">
        <header className="catalog-header roadmap-header">
          <div className="catalog-header-text">
            <span className="catalog-badge">STRUCTURED PATH</span>
            <h1 className="catalog-title">DSA Learning Roadmap</h1>
            <p className="catalog-subtitle">
              Progress through all 12 core programming topics from foundations to advanced problem solving, linked directly to CodeClimb challenges.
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

        {current.status === 'loading' && stages.length === 0 && (
          <div className="problems-state-card" role="status" aria-live="polite">
            <span className="problems-loading-spinner" aria-hidden="true" />
            <h2>Loading your learning roadmap…</h2>
            <p>Fetching stages, prerequisites, and your live progress.</p>
          </div>
        )}

        {current.status === 'error' && (
          <div className="problems-state-card" role="alert">
            <span className="problems-state-icon" aria-hidden="true">!</span>
            <h2>We couldn’t load the roadmap</h2>
            <p>{current.error}</p>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => loadRoadmap({ force: true })}
            >
              Try again
            </button>
          </div>
        )}

        {current.status === 'success' && stages.length === 0 && (
          <div className="catalog-empty-state">
            <span className="empty-icon" aria-hidden="true">⌁</span>
            <h2>No roadmap steps published yet</h2>
            <p>The DSA learning roadmap is not available right now. Explore the problem catalog in the meantime.</p>
            <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateProblems}>
              Explore Problems <span aria-hidden="true">→</span>
            </button>
          </div>
        )}

        {stages.length > 0 && current.status !== 'error' && (
          <>
            <section className="roadmap-overview-card" aria-label="Roadmap progress summary">
              <div className="roadmap-overview-top">
                <div>
                  <span className="roadmap-overview-eyebrow">YOUR PROGRESS</span>
                  <h2 className="roadmap-overview-pct">
                    {summary.completionPercentage}% <span>Complete</span>
                  </h2>
                </div>
                <div className="roadmap-overview-stats">
                  <div className="roadmap-stat">
                    <strong>{summary.completedSteps}</strong>
                    <span>Completed</span>
                  </div>
                  <div className="roadmap-stat">
                    <strong>{summary.inProgressSteps}</strong>
                    <span>In Progress</span>
                  </div>
                  <div className="roadmap-stat">
                    <strong>{summary.remainingSteps}</strong>
                    <span>Remaining</span>
                  </div>
                  <div className="roadmap-stat">
                    <strong>{summary.lockedSteps}</strong>
                    <span>Locked</span>
                  </div>
                </div>
                {summary.completedSteps > 0 && (
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm bookmark-remove-btn"
                    onClick={handleResetProgress}
                    disabled={isResetting || pendingStepId !== null}
                  >
                    {isResetting ? 'Resetting…' : 'Reset progress'}
                  </button>
                )}
              </div>

              <div
                className="roadmap-progress-track"
                role="progressbar"
                aria-valuenow={Math.round(summary.completionPercentage)}
                aria-valuemin={0}
                aria-valuemax={100}
                aria-label="Overall roadmap completion"
              >
                <div
                  className="roadmap-progress-fill"
                  style={{ width: `${summary.completionPercentage}%` }}
                />
              </div>

              {recommendedStep && (
                <div className="roadmap-next-banner">
                  <div>
                    <span className="roadmap-next-label">UP NEXT</span>
                    <strong>
                      {recommendedStep.topic} — {recommendedStep.title}
                    </strong>
                  </div>
                  {Array.isArray(recommendedStep.relatedProblems) && recommendedStep.relatedProblems.length > 0 && (
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      onClick={() => onNavigateWorkspace(recommendedStep.relatedProblems[0].id)}
                    >
                      Practice Now →
                    </button>
                  )}
                </div>
              )}
            </section>

            <div className="roadmap-stages-list">
              {stages.map((stage) => (
                <section key={stage.stageOrder} className="roadmap-stage-section">
                  <div className="roadmap-stage-header">
                    <h2>{stage.title}</h2>
                    <span className="roadmap-stage-pill">
                      {stage.completedCount} / {stage.totalCount} completed
                    </span>
                  </div>

                  <div className="roadmap-steps-grid">
                    {stage.steps.map((step) => {
                      const statusMeta = getRoadmapStatusMeta(step.status);
                      const levelMeta = getDifficultyStageMeta(step.difficultyStage);
                      const unmetPrereqs = getUnmetPrerequisites(step);
                      const isLocked = step.status === 'LOCKED';
                      const isBusy = pendingStepId === step.id || isResetting;

                      return (
                        <article
                          key={step.id}
                          className={`roadmap-step-card is-${statusMeta.tone}`}
                        >
                          <div className="roadmap-step-top">
                            <div className="roadmap-step-identity">
                              <span className="problem-number-badge">
                                {formatStepOrder(step.stepOrder)}
                              </span>
                              <div className="roadmap-step-headings">
                                <h3>{step.title}</h3>
                                <div className="roadmap-step-pills">
                                  <span className="topic-pill">{step.topic}</span>
                                  <span className={`diff-pill ${levelMeta.tone}`}>{levelMeta.label}</span>
                                  <span className={`roadmap-status-pill is-${statusMeta.tone}`}>
                                    {statusMeta.label}
                                  </span>
                                </div>
                              </div>
                            </div>

                            <div className="roadmap-step-action">
                              {step.completed ? (
                                <button
                                  type="button"
                                  className="btn btn-secondary btn-sm roadmap-complete-btn is-done"
                                  onClick={() => handleToggleComplete(step)}
                                  disabled={isBusy}
                                >
                                  {pendingStepId === step.id ? 'Updating…' : '✓ Completed · Undo'}
                                </button>
                              ) : (
                                <button
                                  type="button"
                                  className="btn btn-primary btn-sm roadmap-complete-btn"
                                  onClick={() => handleToggleComplete(step)}
                                  disabled={isLocked || isBusy}
                                  title={
                                    isLocked
                                      ? `Complete prerequisite(s) first: ${unmetPrereqs.map((p) => p.topic).join(', ')}`
                                      : `Mark ${step.topic} complete`
                                  }
                                >
                                  {pendingStepId === step.id
                                    ? 'Saving…'
                                    : (isLocked ? 'Locked' : 'Mark Complete')}
                                </button>
                              )}
                            </div>
                          </div>

                          <p className="roadmap-step-description">{step.description}</p>

                          {Array.isArray(step.prerequisites) && step.prerequisites.length > 0 && (
                            <div className="roadmap-prereq-row">
                              <span className="roadmap-row-label">Prerequisites:</span>
                              <div className="roadmap-chip-list">
                                {step.prerequisites.map((prereq) => (
                                  <span
                                    key={prereq.id}
                                    className={`roadmap-prereq-chip${prereq.completed ? ' is-met' : ''}`}
                                  >
                                    {prereq.completed ? '✓' : '○'} {prereq.topic}
                                  </span>
                                ))}
                              </div>
                            </div>
                          )}

                          <div className="roadmap-problems-row">
                            <span className="roadmap-row-label">
                              Problems ({step.solvedProblemCount} / {step.totalProblemCount} solved):
                            </span>
                            {Array.isArray(step.relatedProblems) && step.relatedProblems.length > 0 ? (
                              <div className="roadmap-chip-list">
                                {step.relatedProblems.map((problem) => (
                                  <button
                                    key={problem.id}
                                    type="button"
                                    className={`roadmap-problem-chip${problem.solved ? ' is-solved' : ''}`}
                                    onClick={() => onNavigateWorkspace(problem.id)}
                                  >
                                    <span className="roadmap-problem-id">#{problem.id}</span>
                                    <span>{problem.title}</span>
                                    {problem.solved && <span aria-label="Solved">✓</span>}
                                  </button>
                                ))}
                              </div>
                            ) : (
                              <span className="roadmap-no-problems">No problems published for this topic yet.</span>
                            )}
                          </div>
                        </article>
                      );
                    })}
                  </div>
                </section>
              ))}
            </div>
          </>
        )}
      </div>
    </section>
  );
}

export default Roadmap;
