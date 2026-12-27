import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  getMyContestSubmissions,
  getStudentContestById,
  getStudentContestLeaderboard,
  getStudentContests,
  registerStudentContest,
  unregisterStudentContest
} from '../services/api';
import {
  filterContestsByStatus,
  formatContestDateTime,
  formatCountdown,
  formatDuration,
  getContestStatusMeta,
  getScoringModeLabel
} from '../utils/contests';
import { formatMemoryUsage, formatVerdict } from '../utils/submissionDisplay';

const FILTER_TABS = [
  { id: 'ALL', label: 'All' },
  { id: 'ONGOING', label: 'Ongoing' },
  { id: 'UPCOMING', label: 'Upcoming' },
  { id: 'COMPLETED', label: 'Completed' }
];

function ContestLeaderboardTable({ leaderboard }) {
  if (!leaderboard || !Array.isArray(leaderboard.entries) || leaderboard.entries.length === 0) {
    return (
      <div className="contests-empty-card">
        <p>No participants recorded on this contest leaderboard yet.</p>
      </div>
    );
  }

  return (
    <div className="contest-table-wrap">
      <table className="contest-table">
        <thead>
          <tr>
            <th>Rank</th>
            <th>Participant</th>
            <th>Score</th>
            <th>Solved</th>
            <th>Penalty</th>
            <th>Submissions</th>
          </tr>
        </thead>
        <tbody>
          {leaderboard.entries.map((entry) => (
            <tr key={`${entry.rank}-${entry.username}`} className={entry.currentUser ? 'is-me' : ''}>
              <td><strong>#{entry.rank}</strong></td>
              <td>
                <div className="contest-user-cell">
                  <span className="contest-user-name">
                    {entry.fullName || entry.username}
                    {entry.currentUser && <span className="contest-you-pill">You</span>}
                  </span>
                  <span className="contest-user-handle">@{entry.username}</span>
                </div>
              </td>
              <td><strong className="contest-score-num">{entry.score}</strong></td>
              <td>{entry.solvedCount} / {entry.totalProblems}</td>
              <td>{entry.penaltyMinutes}m</td>
              <td>{entry.submissionsCount}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function ContestDetailView({
  contestId,
  authFetch,
  nowMs,
  onBack,
  onEnterProblem
}) {
  const [detailState, setDetailState] = useState({ status: 'loading', contest: null, error: '' });
  const [activeTab, setActiveTab] = useState('problems');
  const [leaderboardState, setLeaderboardState] = useState({ status: 'idle', data: null, error: '' });
  const [subsState, setSubsState] = useState({ status: 'idle', data: [], error: '' });
  const [actionBusy, setActionBusy] = useState(false);
  const [actionError, setActionError] = useState('');

  const refreshDetail = useCallback(async () => {
    try {
      const data = await getStudentContestById(authFetch, contestId);
      setDetailState({ status: 'success', contest: data, error: '' });
    } catch (err) {
      setDetailState({
        status: 'error',
        contest: null,
        error: err?.message || 'Unable to load contest details.'
      });
    }
  }, [authFetch, contestId]);

  useEffect(() => {
    let cancelled = false;
    getStudentContestById(authFetch, contestId)
      .then((data) => {
        if (!cancelled) {
          setDetailState({ status: 'success', contest: data, error: '' });
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setDetailState({
            status: 'error',
            contest: null,
            error: err?.message || 'Unable to load contest details.'
          });
        }
      });
    return () => {
      cancelled = true;
    };
  }, [authFetch, contestId]);

  useEffect(() => {
    let cancelled = false;
    if (activeTab === 'leaderboard') {
      getStudentContestLeaderboard(authFetch, contestId)
        .then((data) => {
          if (!cancelled) setLeaderboardState({ status: 'success', data, error: '' });
        })
        .catch((err) => {
          if (!cancelled) {
            setLeaderboardState({ status: 'error', data: null, error: err?.message || 'Unable to load leaderboard.' });
          }
        });
    } else if (activeTab === 'submissions') {
      getMyContestSubmissions(authFetch, contestId)
        .then((data) => {
          if (!cancelled) setSubsState({ status: 'success', data: Array.isArray(data) ? data : [], error: '' });
        })
        .catch((err) => {
          if (!cancelled) {
            setSubsState({ status: 'error', data: [], error: err?.message || 'Unable to load your submissions.' });
          }
        });
    }
    return () => {
      cancelled = true;
    };
  }, [activeTab, authFetch, contestId]);

  const handleRegisterToggle = async (register) => {
    setActionBusy(true);
    setActionError('');
    try {
      const updated = register
        ? await registerStudentContest(authFetch, contestId)
        : await unregisterStudentContest(authFetch, contestId);
      setDetailState({ status: 'success', contest: updated, error: '' });
    } catch (err) {
      setActionError(err?.message || 'Could not update registration.');
    } finally {
      setActionBusy(false);
    }
  };

  if (detailState.status === 'loading') {
    return (
      <div className="contests-state-card" role="status">
        <span className="loading-spinner" aria-hidden="true" />
        <p>Loading contest details…</p>
      </div>
    );
  }

  if (detailState.status === 'error' || !detailState.contest) {
    return (
      <div className="contests-state-card is-error" role="alert">
        <h2>Contest not available</h2>
        <p>{detailState.error}</p>
        <button type="button" className="btn btn-primary btn-sm" onClick={onBack}>
          ← Back to Contests
        </button>
      </div>
    );
  }

  const contest = detailState.contest;
  const meta = getContestStatusMeta(contest.status);
  const firstProblemId = contest.problems?.[0]?.problemId;

  return (
    <div className="contest-detail">
      <div className="contest-detail-top">
        <button type="button" className="btn btn-ghost btn-sm" onClick={onBack}>
          ← All Contests
        </button>
        <button type="button" className="btn btn-secondary btn-sm" onClick={refreshDetail}>
          ↻ Refresh
        </button>
      </div>

      <header className="contest-detail-hero">
        <div className="contest-detail-copy">
          <div className="contest-badge-row">
            <span className={`contest-status-badge tone-${meta.tone}`}>{meta.label}</span>
            {contest.registered && <span className="contest-reg-pill">Registered</span>}
            <span className="contest-scoring-pill">{getScoringModeLabel(contest.scoringMode)}</span>
          </div>
          <h1 className="contests-title">{contest.title}</h1>
          <p className="contests-subtitle">{contest.description}</p>
        </div>

        <div className="contest-detail-cta">
          {contest.status === 'UPCOMING' && (
            <div className="contest-countdown-box">
              <span className="contest-countdown-label">Starts in</span>
              <span className="contest-countdown-value">{formatCountdown(contest.startTime, nowMs)}</span>
            </div>
          )}
          {contest.status === 'ONGOING' && (
            <div className="contest-countdown-box is-live">
              <span className="contest-countdown-label">Ends in</span>
              <span className="contest-countdown-value">{formatCountdown(contest.endTime, nowMs)}</span>
            </div>
          )}
          {contest.status === 'UPCOMING' && !contest.registered && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => handleRegisterToggle(true)}
              disabled={actionBusy}
            >
              {actionBusy ? 'Registering…' : 'Register Now'}
            </button>
          )}
          {contest.status === 'UPCOMING' && contest.registered && (
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => handleRegisterToggle(false)}
              disabled={actionBusy}
            >
              {actionBusy ? 'Updating…' : 'Unregister'}
            </button>
          )}
          {contest.status === 'ONGOING' && contest.registered && firstProblemId && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => onEnterProblem(contest.id, firstProblemId)}
            >
              Enter Contest →
            </button>
          )}
        </div>
      </header>

      {actionError && (
        <div className="contest-inline-error" role="alert">{actionError}</div>
      )}

      <div className="contest-meta-grid">
        <div className="contest-meta-card">
          <span className="contest-meta-label">Start Time</span>
          <span className="contest-meta-value">{formatContestDateTime(contest.startTime)}</span>
        </div>
        <div className="contest-meta-card">
          <span className="contest-meta-label">End Time</span>
          <span className="contest-meta-value">{formatContestDateTime(contest.endTime)}</span>
        </div>
        <div className="contest-meta-card">
          <span className="contest-meta-label">Duration</span>
          <span className="contest-meta-value">{formatDuration(contest.durationMinutes)}</span>
        </div>
        <div className="contest-meta-card">
          <span className="contest-meta-label">Registrations</span>
          <span className="contest-meta-value">{contest.registrationCount} students</span>
        </div>
        <div className="contest-meta-card">
          <span className="contest-meta-label">Problems</span>
          <span className="contest-meta-value">{contest.problemCount}</span>
        </div>
        {contest.registered && (
          <div className="contest-meta-card">
            <span className="contest-meta-label">Your Standing</span>
            <span className="contest-meta-value">
              {contest.userScore !== null && contest.userScore !== undefined
                ? `${contest.userScore} pts${contest.userRank ? ` (#${contest.userRank})` : ''}`
                : 'No submissions yet'}
            </span>
          </div>
        )}
      </div>

      {contest.rules && (
        <section className="contest-rules-card">
          <h2>Contest Rules</h2>
          <p>{contest.rules}</p>
        </section>
      )}

      <div className="contest-tabs" role="tablist" aria-label="Contest views">
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'problems'}
          className={`contest-tab-btn ${activeTab === 'problems' ? 'is-active' : ''}`}
          onClick={() => setActiveTab('problems')}
        >
          Problems ({contest.problemCount})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'leaderboard'}
          className={`contest-tab-btn ${activeTab === 'leaderboard' ? 'is-active' : ''}`}
          onClick={() => setActiveTab('leaderboard')}
        >
          Leaderboard
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'submissions'}
          className={`contest-tab-btn ${activeTab === 'submissions' ? 'is-active' : ''}`}
          onClick={() => setActiveTab('submissions')}
        >
          My Submissions
        </button>
      </div>

      {activeTab === 'problems' && (
        contest.problemsVisible ? (
          <div className="contest-table-wrap">
            <table className="contest-table">
              <thead>
                <tr>
                  <th>#</th>
                  <th>Problem</th>
                  <th>Difficulty</th>
                  <th>Topic</th>
                  <th>Points</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {(contest.problems || []).map((p) => (
                  <tr key={p.problemId}>
                    <td>{p.sortOrder}</td>
                    <td><strong>{p.title}</strong></td>
                    <td>
                      <span className={`diff-pill ${(p.difficulty || '').toLowerCase()}`}>
                        {p.difficulty}
                      </span>
                    </td>
                    <td>{p.topic}</td>
                    <td>{p.points}</td>
                    <td>
                      {p.solved
                        ? <span className="contest-solved-pill">Solved (+{p.pointsEarned})</span>
                        : p.attempts > 0
                          ? <span className="contest-attempted-pill">{p.attempts} attempt{p.attempts === 1 ? '' : 's'}</span>
                          : <span className="contest-muted-text">Unsolved</span>}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-primary btn-sm"
                        onClick={() => onEnterProblem(contest.id, p.problemId)}
                      >
                        {contest.canSubmit ? 'Solve →' : 'View'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="contests-empty-card">
            <p>
              {contest.status === 'UPCOMING'
                ? 'Problem statements are hidden until the contest begins. Register above to participate automatically when the timer hits zero.'
                : contest.status === 'CANCELLED'
                  ? 'This contest was cancelled by an administrator.'
                  : 'Register before a contest starts to unlock problem statements during the live window.'}
            </p>
          </div>
        )
      )}

      {activeTab === 'leaderboard' && (
        leaderboardState.status === 'error'
          ? <div className="contest-inline-error" role="alert">{leaderboardState.error}</div>
          : <ContestLeaderboardTable leaderboard={leaderboardState.data} />
      )}

      {activeTab === 'submissions' && (
        subsState.status === 'error' ? (
          <div className="contest-inline-error" role="alert">{subsState.error}</div>
        ) : subsState.data.length === 0 ? (
          <div className="contests-empty-card">
            <p>You have not submitted any solutions for this contest yet.</p>
          </div>
        ) : (
          <div className="contest-table-wrap">
            <table className="contest-table">
              <thead>
                <tr>
                  <th>Problem</th>
                  <th>Verdict</th>
                  <th>Points</th>
                  <th>Language</th>
                  <th>Tests</th>
                  <th>Time / Memory</th>
                  <th>Submitted</th>
                </tr>
              </thead>
              <tbody>
                {subsState.data.map((s) => (
                  <tr key={s.id}>
                    <td><strong>{s.problemTitle}</strong></td>
                    <td>
                      <span className={`diff-pill ${s.verdict === 'ACCEPTED' ? 'easy' : s.verdict === 'WRONG_ANSWER' ? 'hard' : 'medium'}`}>
                        {formatVerdict(s.verdict)}
                      </span>
                    </td>
                    <td>{s.pointsAwarded}</td>
                    <td>{s.language || '—'}</td>
                    <td>{s.passedTestCases ?? 0} / {s.totalTestCases ?? 0}</td>
                    <td>{s.executionTimeMs ?? 0}ms / {formatMemoryUsage(s.memoryKb)}</td>
                    <td>{formatContestDateTime(s.submittedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      )}
    </div>
  );
}

function Contests({
  contestId = null,
  onNavigateContest,
  onNavigateContests,
  onNavigateProblem,
  onNavigateDashboard
}) {
  const { authFetch } = useAuth();
  const [filter, setFilter] = useState('ALL');
  const [listState, setListState] = useState({ status: 'loading', contests: [], error: '' });
  const [busyId, setBusyId] = useState(null);
  const [actionError, setActionError] = useState('');
  const [nowMs, setNowMs] = useState(() => Date.now());
  const serverOffsetRef = useRef(0);

  const loadContests = useCallback(async () => {
    try {
      const data = await getStudentContests(authFetch);
      const list = Array.isArray(data) ? data : [];
      if (list[0]?.serverTime) {
        const sMs = new Date(list[0].serverTime).getTime();
        if (Number.isFinite(sMs)) {
          serverOffsetRef.current = sMs - Date.now();
        }
      }
      setListState({ status: 'success', contests: list, error: '' });
    } catch (err) {
      setListState({
        status: 'error',
        contests: [],
        error: err?.message || 'Unable to load coding contests.'
      });
    }
  }, [authFetch]);

  useEffect(() => {
    if (contestId) return undefined;
    let cancelled = false;
    getStudentContests(authFetch)
      .then((data) => {
        if (cancelled) return;
        const list = Array.isArray(data) ? data : [];
        if (list[0]?.serverTime) {
          const sMs = new Date(list[0].serverTime).getTime();
          if (Number.isFinite(sMs)) {
            serverOffsetRef.current = sMs - Date.now();
          }
        }
        setListState({ status: 'success', contests: list, error: '' });
      })
      .catch((err) => {
        if (cancelled) return;
        setListState({
          status: 'error',
          contests: [],
          error: err?.message || 'Unable to load coding contests.'
        });
      });
    return () => {
      cancelled = true;
    };
  }, [authFetch, contestId]);

  useEffect(() => {
    const timer = setInterval(() => setNowMs(Date.now() + serverOffsetRef.current), 1000);
    return () => clearInterval(timer);
  }, []);

  const handleQuickRegister = async (contest) => {
    setBusyId(contest.id);
    setActionError('');
    try {
      if (contest.registered) {
        await unregisterStudentContest(authFetch, contest.id);
      } else {
        await registerStudentContest(authFetch, contest.id);
      }
      await loadContests();
    } catch (err) {
      setActionError(err?.message || 'Unable to update registration.');
    } finally {
      setBusyId(null);
    }
  };

  const filteredContests = useMemo(
    () => filterContestsByStatus(listState.contests, filter),
    [listState.contests, filter]
  );

  return (
    <section className="contests-page" aria-label="Coding Contests">
      <div className="contests-container">
        {contestId ? (
          <ContestDetailView
            contestId={contestId}
            authFetch={authFetch}
            nowMs={nowMs}
            onBack={onNavigateContests}
            onEnterProblem={onNavigateProblem}
          />
        ) : (
          <>
            <header className="contests-hero">
              <div>
                <span className="dashboard-section-eyebrow">TIMED COMPETITIONS</span>
                <h1 className="contests-title">Coding Contests</h1>
                <p className="contests-subtitle">
                  Register for upcoming rounds, compete on curated problem sets with live server-verified timers, and climb the final leaderboard.
                </p>
              </div>
              <div className="contests-hero-actions">
                <button type="button" className="btn btn-secondary btn-sm" onClick={loadContests}>
                  ↻ Refresh
                </button>
                {onNavigateDashboard && (
                  <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateDashboard}>
                    Dashboard
                  </button>
                )}
              </div>
            </header>

            <div className="achievements-filter-bar" role="group" aria-label="Filter contests by status">
              {FILTER_TABS.map((tab) => (
                <button
                  key={tab.id}
                  type="button"
                  className={`achievements-filter-chip ${filter === tab.id ? 'is-active' : ''}`}
                  aria-pressed={filter === tab.id}
                  onClick={() => setFilter(tab.id)}
                >
                  {tab.label}
                </button>
              ))}
            </div>

            {actionError && (
              <div className="contest-inline-error" role="alert">{actionError}</div>
            )}

            {listState.status === 'loading' && (
              <div className="contests-state-card" role="status">
                <span className="loading-spinner" aria-hidden="true" />
                <p>Loading coding contests…</p>
              </div>
            )}

            {listState.status === 'error' && (
              <div className="contests-state-card is-error" role="alert">
                <h2>Unable to load contests</h2>
                <p>{listState.error}</p>
                <button type="button" className="btn btn-primary btn-sm" onClick={loadContests}>
                  Retry
                </button>
              </div>
            )}

            {listState.status === 'success' && filteredContests.length === 0 && (
              <div className="contests-empty-card">
                <p>
                  {filter === 'ALL'
                    ? 'No coding contests have been published yet. Check back soon!'
                    : `No ${filter.toLowerCase()} contests right now.`}
                </p>
              </div>
            )}

            {listState.status === 'success' && filteredContests.length > 0 && (
              <div className="contests-grid">
                {filteredContests.map((contest) => {
                  const meta = getContestStatusMeta(contest.status);
                  return (
                    <article key={contest.id} className={`contest-card status-${meta.tone}`}>
                      <div className="contest-card-top">
                        <div className="contest-badge-row">
                          <span className={`contest-status-badge tone-${meta.tone}`}>{meta.label}</span>
                          {contest.registered && <span className="contest-reg-pill">Registered</span>}
                        </div>
                        <span className="contest-duration-pill">{formatDuration(contest.durationMinutes)}</span>
                      </div>

                      <div className="contest-card-body">
                        <h2 className="contest-card-title">{contest.title}</h2>
                        <p className="contest-card-desc">{contest.description}</p>
                      </div>

                      <dl className="contest-card-meta">
                        <div>
                          <dt>Starts</dt>
                          <dd>{formatContestDateTime(contest.startTime)}</dd>
                        </div>
                        <div>
                          <dt>Ends</dt>
                          <dd>{formatContestDateTime(contest.endTime)}</dd>
                        </div>
                        <div>
                          <dt>Format</dt>
                          <dd>{contest.problemCount} problem{contest.problemCount === 1 ? '' : 's'} · {contest.registrationCount} registered</dd>
                        </div>
                      </dl>

                      {contest.status === 'UPCOMING' && (
                        <div className="contest-card-timer">
                          Starts in <strong>{formatCountdown(contest.startTime, nowMs)}</strong>
                        </div>
                      )}
                      {contest.status === 'ONGOING' && (
                        <div className="contest-card-timer is-live">
                          Ends in <strong>{formatCountdown(contest.endTime, nowMs)}</strong>
                        </div>
                      )}

                      <div className="contest-card-actions">
                        <button
                          type="button"
                          className="btn btn-secondary btn-sm"
                          onClick={() => onNavigateContest(contest.id)}
                        >
                          {contest.status === 'COMPLETED' ? 'View Results' : 'Details'}
                        </button>

                        {contest.status === 'UPCOMING' && (
                          <button
                            type="button"
                            className={`btn ${contest.registered ? 'btn-ghost' : 'btn-primary'} btn-sm`}
                            onClick={() => handleQuickRegister(contest)}
                            disabled={busyId === contest.id}
                          >
                            {busyId === contest.id
                              ? 'Saving…'
                              : contest.registered ? 'Unregister' : 'Register'}
                          </button>
                        )}

                        {contest.status === 'ONGOING' && contest.registered && (
                          <button
                            type="button"
                            className="btn btn-primary btn-sm"
                            onClick={() => onNavigateContest(contest.id)}
                          >
                            Enter Contest →
                          </button>
                        )}
                      </div>
                    </article>
                  );
                })}
              </div>
            )}
          </>
        )}
      </div>
    </section>
  );
}

export default Contests;
