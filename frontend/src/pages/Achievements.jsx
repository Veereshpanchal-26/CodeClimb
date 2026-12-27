import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { getStudentAchievements } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  ACHIEVEMENT_CATEGORIES,
  filterAchievementsByCategory,
  formatAchievementDate,
  getAchievementProgressText,
  getCategoryLabel,
  normalizeAchievementsResponse
} from '../utils/achievements';

function AchievementCard({ achievement }) {
  const earnedDate = formatAchievementDate(achievement.earnedAt);
  const progressText = getAchievementProgressText(achievement);

  return (
    <article
      className={`achievement-card ${achievement.earned ? 'is-earned' : 'is-locked'}`}
      aria-label={`${achievement.title} (${achievement.earned ? 'Earned' : 'Locked'})`}
    >
      <div className="achievement-card-top">
        <div className={`achievement-icon-wrap ${achievement.earned ? 'is-earned' : ''}`} aria-hidden="true">
          <span>{achievement.icon}</span>
        </div>
        <div className="achievement-card-meta">
          <span className="achievement-category-pill">{getCategoryLabel(achievement.category)}</span>
          <span className={`achievement-status-pill ${achievement.earned ? 'is-earned' : 'is-locked'}`}>
            {achievement.earned ? 'Earned' : 'Locked'}
          </span>
        </div>
      </div>

      <div className="achievement-card-body">
        <h3 className="achievement-card-title">{achievement.title}</h3>
        <p className="achievement-card-desc">{achievement.description}</p>
      </div>

      <div className="achievement-card-footer">
        <div className="achievement-progress-row">
          <span className="achievement-progress-label">{progressText}</span>
          <span className="achievement-progress-pct">{achievement.progressPercentage}%</span>
        </div>
        <div
          className="achievement-progress-track"
          role="progressbar"
          aria-label={`${achievement.title} progress`}
          aria-valuemin={0}
          aria-valuemax={achievement.target}
          aria-valuenow={achievement.currentProgress}
        >
          <div
            className={`achievement-progress-fill ${achievement.earned ? 'is-earned' : ''}`}
            style={{ width: `${achievement.progressPercentage}%` }}
          />
        </div>
        {achievement.earned && (
          <p className="achievement-earned-date">
            {earnedDate ? `Earned ${earnedDate}` : 'Earned'}
          </p>
        )}
      </div>
    </article>
  );
}

function Achievements({ onNavigateDashboard, onNavigateProblems }) {
  const { authFetch, sessionKey } = useAuth();
  const [selectedCategory, setSelectedCategory] = useState('ALL');
  const [state, setState] = useState({
    status: 'loading',
    data: normalizeAchievementsResponse(null),
    error: ''
  });
  const [isRefreshing, setIsRefreshing] = useState(false);
  const sessionKeyRef = useRef(sessionKey);

  useEffect(() => {
    sessionKeyRef.current = sessionKey;
  }, [sessionKey]);

  const loadAchievements = useCallback(async ({ force = false, refreshing = false } = {}) => {
    const reqSession = sessionKeyRef.current;
    if (!reqSession) {
      setState({
        status: 'error',
        data: normalizeAchievementsResponse(null),
        error: 'Please sign in as a student to view achievements.'
      });
      return;
    }

    if (refreshing) {
      setIsRefreshing(true);
    } else {
      setState((prev) => ({
        ...prev,
        status: 'loading',
        error: ''
      }));
    }

    try {
      const payload = await apiRequestCache.getOrFetch(
        reqSession,
        'student-achievements',
        () => getStudentAchievements(authFetch),
        { force }
      );
      if (sessionKeyRef.current === reqSession) {
        setState({
          status: 'success',
          data: normalizeAchievementsResponse(payload),
          error: ''
        });
      }
    } catch (err) {
      if (sessionKeyRef.current === reqSession) {
        setState((prev) => ({
          ...prev,
          status: 'error',
          error: err?.message || 'Unable to load achievements right now.'
        }));
      }
    } finally {
      if (sessionKeyRef.current === reqSession) {
        setIsRefreshing(false);
      }
    }
  }, [authFetch]);

  useEffect(() => {
    const reqSession = sessionKey;
    let cancelled = false;

    if (!reqSession) {
      return undefined;
    }

    apiRequestCache.getOrFetch(
      reqSession,
      'student-achievements',
      () => getStudentAchievements(authFetch),
      { force: false }
    ).then((payload) => {
      if (!cancelled && sessionKeyRef.current === reqSession) {
        setState({
          status: 'success',
          data: normalizeAchievementsResponse(payload),
          error: ''
        });
      }
    }).catch((err) => {
      if (!cancelled && sessionKeyRef.current === reqSession) {
        setState((prev) => ({
          ...prev,
          status: 'error',
          error: err?.message || 'Unable to load achievements right now.'
        }));
      }
    });

    return () => {
      cancelled = true;
    };
  }, [sessionKey, authFetch]);

  const filteredEarned = useMemo(
    () => filterAchievementsByCategory(state.data.earned, selectedCategory),
    [state.data.earned, selectedCategory]
  );

  const filteredLocked = useMemo(
    () => filterAchievementsByCategory(state.data.locked, selectedCategory),
    [state.data.locked, selectedCategory]
  );

  const { summary } = state.data;

  return (
    <section className="achievements-page" aria-label="Achievements and Badges">
      <div className="achievements-container">
        {/* Hero Summary */}
        <header className="achievements-hero">
          <div className="achievements-hero-copy">
            <span className="dashboard-section-eyebrow">STUDENT PROGRESS</span>
            <h1 className="achievements-title">Achievements &amp; Badges</h1>
            <p className="achievements-subtitle">
              Earn badges from unique Accepted solves, difficulty tiers, consecutive activity streaks,
              topic coverage, and DSA Learning Roadmap milestones.
            </p>
          </div>

          <div className="achievements-hero-actions">
            {onNavigateDashboard && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={onNavigateDashboard}
              >
                ← Dashboard
              </button>
            )}
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => loadAchievements({ force: true, refreshing: true })}
              disabled={state.status === 'loading' || isRefreshing}
            >
              {isRefreshing ? 'Refreshing…' : 'Refresh'}
            </button>
            {onNavigateProblems && (
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={onNavigateProblems}
              >
                Solve Problems
              </button>
            )}
          </div>
        </header>

        {/* Summary Metrics */}
        {state.status === 'success' && (
          <div className="achievements-summary-strip">
            <div className="achievements-stat-card">
              <span className="achievements-stat-label">Earned Badges</span>
              <span className="achievements-stat-value is-accent">{summary.earnedBadges}</span>
            </div>
            <div className="achievements-stat-card">
              <span className="achievements-stat-label">Available Badges</span>
              <span className="achievements-stat-value">{summary.totalBadges}</span>
            </div>
            <div className="achievements-stat-card">
              <span className="achievements-stat-label">Locked</span>
              <span className="achievements-stat-value">{summary.lockedBadges}</span>
            </div>
            <div className="achievements-stat-card achievements-stat-progress-card">
              <div className="achievements-stat-progress-head">
                <span className="achievements-stat-label">Completion</span>
                <span className="achievements-stat-pct">{summary.completionPercentage}%</span>
              </div>
              <div
                className="achievement-progress-track"
                role="progressbar"
                aria-label="Badge completion percentage"
                aria-valuemin={0}
                aria-valuemax={100}
                aria-valuenow={summary.completionPercentage}
              >
                <div
                  className="achievement-progress-fill is-earned"
                  style={{ width: `${summary.completionPercentage}%` }}
                />
              </div>
            </div>
          </div>
        )}

        {/* Category Filters */}
        <div className="achievements-filter-bar" role="group" aria-label="Filter badges by category">
          {['ALL', ...ACHIEVEMENT_CATEGORIES].map((cat) => (
            <button
              key={cat}
              type="button"
              className={`achievements-filter-chip ${selectedCategory === cat ? 'is-active' : ''}`}
              aria-pressed={selectedCategory === cat}
              onClick={() => setSelectedCategory(cat)}
            >
              {getCategoryLabel(cat)}
            </button>
          ))}
        </div>

        {/* Loading State */}
        {state.status === 'loading' && (
          <div className="achievements-state-card" role="status" aria-live="polite">
            <span className="loading-spinner" aria-hidden="true" />
            <p>Loading your achievements and progress…</p>
          </div>
        )}

        {/* Error State */}
        {state.status === 'error' && (
          <div className="achievements-state-card is-error" role="alert">
            <h3>Unable to load achievements</h3>
            <p>{state.error}</p>
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => loadAchievements({ force: true })}
            >
              Retry
            </button>
          </div>
        )}

        {/* Content */}
        {state.status === 'success' && (
          <>
            {/* Earned Section */}
            <section className="achievements-section" aria-labelledby="earned-badges-heading">
              <div className="achievements-section-header">
                <h2 id="earned-badges-heading" className="achievements-section-title">
                  Earned Badges
                </h2>
                <span className="achievements-section-count">{filteredEarned.length}</span>
              </div>

              {filteredEarned.length === 0 ? (
                <div className="achievements-empty-card">
                  <p>
                    {selectedCategory === 'ALL'
                      ? 'No badges earned yet. Solve your first problem or complete a roadmap step to unlock your first badge.'
                      : `No earned badges in ${getCategoryLabel(selectedCategory)} yet.`}
                  </p>
                  {onNavigateProblems && (
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={onNavigateProblems}
                    >
                      Explore Problems
                    </button>
                  )}
                </div>
              ) : (
                <div className="achievements-grid">
                  {filteredEarned.map((achievement) => (
                    <AchievementCard key={achievement.code} achievement={achievement} />
                  ))}
                </div>
              )}
            </section>

            {/* Locked Section */}
            <section className="achievements-section" aria-labelledby="locked-badges-heading">
              <div className="achievements-section-header">
                <h2 id="locked-badges-heading" className="achievements-section-title">
                  Locked Badges
                </h2>
                <span className="achievements-section-count">{filteredLocked.length}</span>
              </div>

              {filteredLocked.length === 0 ? (
                <div className="achievements-empty-card">
                  <p>
                    {selectedCategory === 'ALL'
                      ? 'Every available badge is unlocked. Incredible work!'
                      : `All badges in ${getCategoryLabel(selectedCategory)} are unlocked!`}
                  </p>
                </div>
              ) : (
                <div className="achievements-grid">
                  {filteredLocked.map((achievement) => (
                    <AchievementCard key={achievement.code} achievement={achievement} />
                  ))}
                </div>
              )}
            </section>

            <p className="achievements-footnote">
              Note: CodeClimb currently publishes 25 coding problems. The 50- and 100-problem milestones
              remain locked until additional problems are added to the catalog. Streak badges reflect your
              longest consecutive run of completed submissions.
            </p>
          </>
        )}
      </div>
    </section>
  );
}

export default Achievements;
