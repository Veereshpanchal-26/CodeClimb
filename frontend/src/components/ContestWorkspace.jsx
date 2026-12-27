import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import CodingWorkspace from './CodingWorkspace';
import { getStudentContestById, submitContestSolution } from '../services/api';
import { formatCountdown, getContestStatusMeta } from '../utils/contests';

function ContestWorkspace({
  contestId,
  problemId,
  onNavigateContest,
  onNavigateContests,
  onNavigateProblem,
  onNavigateDashboard
}) {
  const { authFetch } = useAuth();
  const [contestState, setContestState] = useState({
    status: 'loading',
    contest: null,
    error: ''
  });
  const [nowMs, setNowMs] = useState(() => Date.now());
  const [lastPointsAwarded, setLastPointsAwarded] = useState(null);
  const serverOffsetRef = useRef(0);

  const loadContest = useCallback(async () => {
    try {
      const data = await getStudentContestById(authFetch, contestId);
      if (data?.serverTime) {
        const serverMs = new Date(data.serverTime).getTime();
        if (Number.isFinite(serverMs)) {
          serverOffsetRef.current = serverMs - Date.now();
        }
      }
      setContestState({ status: 'success', contest: data, error: '' });
    } catch (err) {
      setContestState({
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
        if (cancelled) return;
        if (data?.serverTime) {
          const serverMs = new Date(data.serverTime).getTime();
          if (Number.isFinite(serverMs)) {
            serverOffsetRef.current = serverMs - Date.now();
          }
        }
        setContestState({ status: 'success', contest: data, error: '' });
      })
      .catch((err) => {
        if (cancelled) return;
        setContestState({
          status: 'error',
          contest: null,
          error: err?.message || 'Unable to load contest details.'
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

  const contest = contestState.contest;
  const statusMeta = getContestStatusMeta(contest?.status);

  const contestProblemList = useMemo(() => {
    if (!contest?.problems) return null;
    return contest.problems.map((p) => ({
      id: p.problemId,
      title: p.title,
      difficulty: p.difficulty,
      topic: p.topic
    }));
  }, [contest]);

  const handleContestSubmit = useCallback(async ({ problemId: pid, language, sourceCode }) => {
    setLastPointsAwarded(null);
    const result = await submitContestSolution(authFetch, contestId, {
      problemId: pid,
      language,
      sourceCode
    });
    setLastPointsAwarded({
      problemId: pid,
      points: result?.pointsAwarded ?? 0,
      verdict: result?.submission?.status || ''
    });
    // Refresh contest problem solved statuses & score/rank
    loadContest();
    return result?.submission;
  }, [authFetch, contestId, loadContest]);

  if (contestState.status === 'loading') {
    return (
      <section className="contests-page">
        <div className="contests-state-card" role="status">
          <span className="loading-spinner" aria-hidden="true" />
          <p>Loading contest workspace…</p>
        </div>
      </section>
    );
  }

  if (contestState.status === 'error' || !contest) {
    return (
      <section className="contests-page">
        <div className="contests-state-card is-error" role="alert">
          <h2>Contest unavailable</h2>
          <p>{contestState.error}</p>
          <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateContests}>
            ← Back to Contests
          </button>
        </div>
      </section>
    );
  }

  if (!contest.problemsVisible) {
    return (
      <section className="contests-page">
        <div className="contests-state-card" role="alert">
          <h2>Contest problems are locked</h2>
          <p>
            {contest.status === 'UPCOMING'
              ? 'Problems unlock automatically when the contest begins for registered participants.'
              : 'Only registered students can access problems during an active contest.'}
          </p>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => onNavigateContest(contestId)}>
            ← Return to Contest
          </button>
        </div>
      </section>
    );
  }

  return (
    <div className="contest-workspace-shell">
      <div className="contest-workspace-banner">
        <div className="contest-workspace-banner-left">
          <button
            type="button"
            className="btn btn-ghost btn-sm"
            onClick={() => onNavigateContest(contestId)}
          >
            ← Contest
          </button>
          <span className={`contest-status-badge tone-${statusMeta.tone}`}>{statusMeta.label}</span>
          <strong className="contest-workspace-title">{contest.title}</strong>
        </div>

        <div className="contest-workspace-problems" role="navigation" aria-label="Contest problems">
          {(contest.problems || []).map((p) => {
            const active = String(p.problemId) === String(problemId);
            return (
              <button
                key={p.problemId}
                type="button"
                className={`contest-problem-pill ${active ? 'is-active' : ''} ${p.solved ? 'is-solved' : ''}`}
                onClick={() => onNavigateProblem(contestId, p.problemId)}
                title={`${p.title} (${p.points} pts)`}
              >
                <span>#{p.sortOrder}</span>
                <span>{p.points}pt</span>
                {p.solved && <span aria-label="Solved">✓</span>}
              </button>
            );
          })}
        </div>

        <div className="contest-workspace-banner-right">
          {contest.status === 'ONGOING' && (
            <span className="contest-timer-pill" aria-live="off">
              ⏱ {formatCountdown(contest.endTime, nowMs)}
            </span>
          )}
          {contest.userScore !== null && contest.userScore !== undefined && (
            <span className="contest-score-pill">
              Score: {contest.userScore}
              {contest.userRank ? ` (#${contest.userRank})` : ''}
            </span>
          )}
        </div>
      </div>

      {lastPointsAwarded && (
        <div className={`contest-submit-toast ${lastPointsAwarded.verdict === 'ACCEPTED' ? 'is-ac' : 'is-wa'}`} role="status">
          Contest submission recorded: <strong>{lastPointsAwarded.verdict}</strong>
          {lastPointsAwarded.verdict === 'ACCEPTED' && ` (+${lastPointsAwarded.points} pts)`}
        </div>
      )}

      {!contest.canSubmit && (
        <div className="contest-readonly-notice" role="note">
          This contest is <strong>{statusMeta.label}</strong> — submissions are closed on the server.
          You can still review the problem and run code against sample cases.
        </div>
      )}

      <CodingWorkspace
        problemId={problemId}
        initialProblems={contestProblemList}
        onNavigateDetails={() => onNavigateContest(contestId)}
        onNavigateWorkspace={(nextId) => onNavigateProblem(contestId, nextId)}
        onNavigateProblems={() => onNavigateContest(contestId)}
        onNavigateDashboard={onNavigateDashboard}
        onNavigateSubmissionHistory={() => onNavigateContest(contestId)}
        onSubmitOverride={contest.canSubmit ? handleContestSubmit : null}
      />
    </div>
  );
}

export default ContestWorkspace;
