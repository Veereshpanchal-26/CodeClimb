import {
  formatAcceptanceRate,
  getSolveProgressPercent,
  getStrengthMeta,
  getTopicAnalyticsViewState,
  getWeakTopics,
  normalizeTopicStats
} from '../utils/topicAnalytics';

/**
 * Displays topic-wise coding performance across all 12 canonical CodeClimb topics.
 *
 * Variants:
 * - "compact": Clean overview card for the Student Dashboard.
 * - "detailed": Expanded breakdown with verdict counts and acceptance bars for the Profile page.
 */
function TopicPerformanceSection({
  stats,
  isLoading = false,
  error = null,
  onRetry,
  onExploreProblems,
  variant = 'compact'
}) {
  const topicItems = normalizeTopicStats(stats);
  const weakTopics = getWeakTopics(topicItems, stats?.weakTopics);
  const viewState = getTopicAnalyticsViewState({ isLoading, error, topicItems });
  const isDetailed = variant === 'detailed';
  const hasStatsArray = Array.isArray(stats?.topicStats);

  return (
    <section
      className={isDetailed
        ? 'profile-page-card topic-analytics-card is-detailed'
        : 'dashboard-card topic-analytics-card is-compact'}
      aria-labelledby={`topic-analytics-heading-${variant}`}
    >
      <div className="topic-analytics-header">
        <div>
          <span className={isDetailed ? 'profile-eyebrow' : 'dashboard-section-eyebrow'}>
            TOPIC ANALYTICS
          </span>
          <h2
            id={`topic-analytics-heading-${variant}`}
            className={isDetailed ? 'profile-card-title' : 'dashboard-section-title'}
          >
            Topic-Wise Performance
          </h2>
          <p className="topic-analytics-subtitle">
            {isDetailed
              ? 'Track solved progress, submission verdicts, and acceptance rate across all 12 programming topics.'
              : 'Monitor mastery across all 12 topics and focus on areas that need practice.'}
          </p>
        </div>

        {viewState === 'error' && onRetry && (
          <button type="button" className="btn btn-secondary btn-sm" onClick={onRetry}>
            Retry
          </button>
        )}
      </div>

      {viewState === 'loading' && (
        <div className="topic-analytics-state" role="status" aria-live="polite">
          <span className="dashboard-spinner" aria-hidden="true" />
          <span>Analyzing topic-wise performance…</span>
        </div>
      )}

      {viewState === 'error' && (
        <div className="profile-inline-alert error" role="alert">
          {error}
        </div>
      )}

      {(viewState === 'ready' || viewState === 'empty') && (
        <>
          {!hasStatsArray && (
            <div className="topic-analytics-notice" role="status">
              Topic analytics data was not returned by the server. Showing all 12 topics as Not Started.
            </div>
          )}

          {weakTopics.length > 0 && (
            <div className="topic-weak-callout" role="region" aria-label="Topics needing practice">
              <div className="topic-weak-callout-header">
                <span className="topic-weak-indicator" aria-hidden="true">!</span>
                <strong>
                  Focus {weakTopics.length === 1 ? 'Topic' : 'Topics'} ({weakTopics.length})
                </strong>
                <span className="topic-weak-callout-text">
                  3+ completed submissions, needs practice:
                </span>
              </div>
              <div className="topic-weak-chips">
                {weakTopics.map((name) => (
                  <span key={name} className="topic-weak-chip">
                    {name}
                  </span>
                ))}
              </div>
            </div>
          )}

          {viewState === 'empty' && (
            <div className="topic-analytics-empty-banner">
              <p>
                No topic attempts recorded yet. Start solving problems to unlock acceptance rates and strength ratings.
              </p>
              {onExploreProblems && (
                <button type="button" className="btn btn-secondary btn-sm" onClick={onExploreProblems}>
                  Browse Problems →
                </button>
              )}
            </div>
          )}

          <div className={`topic-analytics-grid ${isDetailed ? 'is-detailed' : 'is-compact'}`}>
            {topicItems.map((item) => {
              const meta = getStrengthMeta(item.strengthLevel, item.weak);
              const solvePercent = getSolveProgressPercent(item.distinctSolvedProblems, item.totalProblems);
              const acceptanceLabel = formatAcceptanceRate(item);
              const completedCount = item.acceptedSubmissions
                + item.wrongAnswerSubmissions
                + item.otherErrorSubmissions;
              const acceptanceWidth = completedCount > 0 ? Math.round(item.acceptanceRate) : 0;

              return (
                <article
                  key={item.topic}
                  className={`topic-stat-card tone-${meta.tone}${item.weak ? ' is-weak' : ''}`}
                  data-topic={item.topic}
                  data-strength={item.strengthLevel}
                >
                  <div className="topic-stat-top">
                    <h3 className="topic-stat-name">{item.topic}</h3>
                    <span className={`topic-strength-badge tone-${meta.tone}`}>
                      {meta.label}
                    </span>
                  </div>

                  <div className="topic-stat-metrics">
                    <div className="topic-metric">
                      <span className="topic-metric-label">Solved</span>
                      <span className="topic-metric-value">
                        {item.distinctSolvedProblems}
                        <span className="topic-metric-sub"> / {item.totalProblems}</span>
                      </span>
                    </div>
                    <div className="topic-metric">
                      <span className="topic-metric-label">Attempted</span>
                      <span className="topic-metric-value">{item.distinctAttemptedProblems}</span>
                    </div>
                    <div className="topic-metric">
                      <span className="topic-metric-label">Acceptance</span>
                      <span className="topic-metric-value">{acceptanceLabel}</span>
                    </div>
                  </div>

                  <div className="topic-progress-group">
                    <div className="topic-progress-meta">
                      <span>Solved progress</span>
                      <span>{solvePercent}%</span>
                    </div>
                    <div
                      className="topic-progress-track"
                      role="progressbar"
                      aria-label={`${item.topic} solved progress`}
                      aria-valuemin={0}
                      aria-valuemax={100}
                      aria-valuenow={solvePercent}
                    >
                      <div
                        className={`topic-progress-fill tone-${meta.tone}`}
                        style={{ width: `${solvePercent}%` }}
                      />
                    </div>
                  </div>

                  {isDetailed && (
                    <>
                      <div className="topic-progress-group">
                        <div className="topic-progress-meta">
                          <span>Acceptance rate</span>
                          <span>{acceptanceLabel}</span>
                        </div>
                        <div
                          className="topic-progress-track"
                          role="progressbar"
                          aria-label={`${item.topic} acceptance rate`}
                          aria-valuemin={0}
                          aria-valuemax={100}
                          aria-valuenow={acceptanceWidth}
                        >
                          <div
                            className={`topic-progress-fill acceptance-fill tone-${meta.tone}`}
                            style={{ width: `${acceptanceWidth}%` }}
                          />
                        </div>
                      </div>

                      <div className="topic-verdict-row">
                        <span className="topic-verdict-pill accepted">
                          {item.acceptedSubmissions} Accepted
                        </span>
                        <span className="topic-verdict-pill wa">
                          {item.wrongAnswerSubmissions} WA
                        </span>
                        <span className="topic-verdict-pill other">
                          {item.otherErrorSubmissions} Errors
                        </span>
                        <span className="topic-verdict-total">
                          {item.totalSubmissions} total
                        </span>
                      </div>
                    </>
                  )}
                </article>
              );
            })}
          </div>
        </>
      )}
    </section>
  );
}

export default TopicPerformanceSection;
