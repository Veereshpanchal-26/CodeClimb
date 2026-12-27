import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { getStudentAchievementsSummary } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  ACHIEVEMENT_CATEGORIES,
  getCategoryLabel,
  normalizeAchievementsSummary
} from '../utils/achievements';

function AchievementSummaryCard({ authFetch, sessionKey, refreshSignal = 0, onViewAchievements }) {
  const [state, setState] = useState({
    status: 'loading',
    summary: normalizeAchievementsSummary(null),
    error: ''
  });
  const sessionKeyRef = useRef(sessionKey);
  const prevRefreshRef = useRef(refreshSignal);

  useEffect(() => {
    sessionKeyRef.current = sessionKey;
  }, [sessionKey]);

  const loadSummary = useCallback(async ({ force = false } = {}) => {
    const reqSession = sessionKeyRef.current;
    if (!reqSession) return;

    setState((prev) => ({
      ...prev,
      status: 'loading',
      error: ''
    }));

    try {
      const payload = await apiRequestCache.getOrFetch(
        reqSession,
        'achievements-summary',
        () => getStudentAchievementsSummary(authFetch),
        { force }
      );
      if (sessionKeyRef.current === reqSession) {
        setState({
          status: 'success',
          summary: normalizeAchievementsSummary(payload),
          error: ''
        });
      }
    } catch (err) {
      if (sessionKeyRef.current === reqSession) {
        setState((prev) => ({
          ...prev,
          status: 'error',
          error: err?.message || 'Unable to load achievement summary.'
        }));
      }
    }
  }, [authFetch]);

  useEffect(() => {
    const force = prevRefreshRef.current !== refreshSignal;
    prevRefreshRef.current = refreshSignal;
    loadSummary({ force });
  }, [sessionKey, refreshSignal, loadSummary]);

  const categoryBreakdown = useMemo(() => (
    ACHIEVEMENT_CATEGORIES.map((category) => ({
      category,
      label: getCategoryLabel(category),
      count: state.summary.earnedByCategory?.[category] ?? 0
    }))
  ), [state.summary.earnedByCategory]);

  return (
    <section className="dashboard-card achievement-summary-card" aria-label="Achievements Summary">
      <div className="achievement-summary-header">
        <div className="dashboard-section-header" style={{ marginBottom: 0 }}>
          <span className="dashboard-section-eyebrow">ACHIEVEMENTS</span>
          <h3 className="dashboard-section-title">Badges &amp; Milestones</h3>
          <p className="dashboard-section-desc">
            Track badges earned from real solves, streaks, topics, and roadmap milestones.
          </p>
        </div>

        <div className="achievement-summary-actions">
          {state.status === 'error' && (
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => loadSummary({ force: true })}
            >
              Retry
            </button>
          )}
          {onViewAchievements && (
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={onViewAchievements}
            >
              View Badges →
            </button>
          )}
        </div>
      </div>

      {state.status === 'error' ? (
        <div className="achievement-summary-error" role="alert">
          {state.error}
        </div>
      ) : (
        <div className="achievement-summary-body">
          <div className="achievement-summary-metrics">
            <div className="achievement-summary-count">
              <span className="achievement-summary-earned">
                {state.status === 'loading' ? '…' : state.summary.earnedBadges}
              </span>
              <span className="achievement-summary-total">
                / {state.status === 'loading' ? '…' : state.summary.totalBadges} earned
              </span>
            </div>
            <span className="achievement-summary-percent">
              {state.status === 'loading' ? 'Loading…' : `${state.summary.completionPercentage}% complete`}
            </span>
          </div>

          <div
            className="achievement-progress-track"
            role="progressbar"
            aria-label="Overall achievements progress"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={state.status === 'loading' ? 0 : state.summary.completionPercentage}
          >
            <div
              className="achievement-progress-fill"
              style={{ width: `${state.status === 'loading' ? 0 : state.summary.completionPercentage}%` }}
            />
          </div>

          <div className="achievement-category-mini-row">
            {categoryBreakdown.map((item) => (
              <span
                key={item.category}
                className={`achievement-category-mini-chip ${item.count > 0 ? 'has-earned' : ''}`}
              >
                {item.label}: <strong>{state.status === 'loading' ? '–' : item.count}</strong>
              </span>
            ))}
          </div>
        </div>
      )}
    </section>
  );
}

export default AchievementSummaryCard;
