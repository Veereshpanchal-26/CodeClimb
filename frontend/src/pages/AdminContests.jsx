import { useCallback, useEffect, useMemo, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import {
  cancelAdminContest,
  createAdminContest,
  getAdminContestById,
  getAdminContestLeaderboard,
  getAdminContestRegistrations,
  getAdminContests,
  getAdminProblems,
  publishAdminContest,
  updateAdminContest
} from '../services/api';
import {
  computeDurationMinutes,
  formatContestDateTime,
  formatDuration,
  getContestStatusMeta,
  getScoringModeLabel,
  localInputToUtcIso,
  utcIsoToLocalInput,
  validateContestForm
} from '../utils/contests';

function createDefaultForm() {
  const start = new Date(Date.now() + 2 * 3600 * 1000);
  start.setMinutes(0, 0, 0);
  const end = new Date(start.getTime() + 90 * 60 * 1000);
  return {
    title: '',
    description: '',
    rules: 'All submissions must pass all sample and hidden test cases. Wrong attempts before Accepted add penalty minutes.',
    startTimeLocal: utcIsoToLocalInput(start.toISOString()),
    endTimeLocal: utcIsoToLocalInput(end.toISOString()),
    scoringMode: 'POINTS',
    penaltyMinutes: 10,
    selectedProblems: []
  };
}

export default function AdminContests({ onNavigateProblems, onNavigateDashboard }) {
  const { authFetch } = useAuth();
  const [contests, setContests] = useState([]);
  const [problems, setProblems] = useState([]);
  const [status, setStatus] = useState('loading');
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const [modalMode, setModalMode] = useState(null); // 'create' | 'edit' | null
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(createDefaultForm);
  const [formErrors, setFormErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const [inspectModal, setInspectModal] = useState(null); // { type: 'registrations'|'leaderboard', contestTitle, data }

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 4000);
  };

  const loadData = useCallback(async () => {
    try {
      const [contestData, problemData] = await Promise.all([
        getAdminContests(authFetch),
        getAdminProblems(authFetch)
      ]);
      setContests(Array.isArray(contestData) ? contestData : []);
      setProblems(Array.isArray(problemData) ? problemData : []);
      setStatus('success');
      setError('');
    } catch (err) {
      setStatus('error');
      setError(err?.message || 'Unable to load contest management data.');
    }
  }, [authFetch]);

  useEffect(() => {
    let cancelled = false;
    Promise.all([getAdminContests(authFetch), getAdminProblems(authFetch)])
      .then(([contestData, problemData]) => {
        if (cancelled) return;
        setContests(Array.isArray(contestData) ? contestData : []);
        setProblems(Array.isArray(problemData) ? problemData : []);
        setStatus('success');
        setError('');
      })
      .catch((err) => {
        if (cancelled) return;
        setStatus('error');
        setError(err?.message || 'Unable to load contest management data.');
      });
    return () => {
      cancelled = true;
    };
  }, [authFetch]);

  const stats = useMemo(() => {
    const counts = { total: contests.length, draft: 0, upcoming: 0, ongoing: 0, completed: 0 };
    for (const c of contests) {
      const key = (c.status || '').toLowerCase();
      if (key in counts) counts[key] += 1;
    }
    return counts;
  }, [contests]);

  const openCreateModal = () => {
    setEditingId(null);
    setForm(createDefaultForm());
    setFormErrors({});
    setModalMode('create');
  };

  const openEditModal = async (contestId) => {
    try {
      const detail = await getAdminContestById(authFetch, contestId);
      setEditingId(contestId);
      setForm({
        title: detail.title || '',
        description: detail.description || '',
        rules: detail.rules || '',
        startTimeLocal: utcIsoToLocalInput(detail.startTime),
        endTimeLocal: utcIsoToLocalInput(detail.endTime),
        scoringMode: detail.scoringMode || 'POINTS',
        penaltyMinutes: detail.penaltyMinutes ?? 10,
        selectedProblems: (detail.problems || []).map((p, idx) => ({
          problemId: p.problemId,
          sortOrder: p.sortOrder ?? idx + 1,
          points: p.points ?? 100
        }))
      });
      setFormErrors({});
      setModalMode('edit');
    } catch (err) {
      showToast(err?.message || 'Unable to load contest for editing.');
    }
  };

  const toggleProblemSelection = (problemId) => {
    setForm((prev) => {
      const exists = prev.selectedProblems.some((p) => p.problemId === problemId);
      if (exists) {
        const next = prev.selectedProblems
          .filter((p) => p.problemId !== problemId)
          .map((p, idx) => ({ ...p, sortOrder: idx + 1 }));
        return { ...prev, selectedProblems: next };
      }
      return {
        ...prev,
        selectedProblems: [
          ...prev.selectedProblems,
          { problemId, sortOrder: prev.selectedProblems.length + 1, points: 100 }
        ]
      };
    });
  };

  const updateProblemPoints = (problemId, rawValue) => {
    setForm((prev) => ({
      ...prev,
      selectedProblems: prev.selectedProblems.map((p) => (
        p.problemId === problemId ? { ...p, points: Number(rawValue) } : p
      ))
    }));
  };

  const handleSaveContest = async (e) => {
    e.preventDefault();
    const errors = validateContestForm(form);
    if (Object.keys(errors).length > 0) {
      setFormErrors(errors);
      return;
    }

    const durationMinutes = computeDurationMinutes(form.startTimeLocal, form.endTimeLocal);
    const payload = {
      title: form.title.trim(),
      description: form.description.trim(),
      rules: form.rules?.trim() || null,
      startTime: localInputToUtcIso(form.startTimeLocal),
      endTime: localInputToUtcIso(form.endTimeLocal),
      durationMinutes,
      scoringMode: form.scoringMode,
      penaltyMinutes: Number(form.penaltyMinutes ?? 10),
      problems: form.selectedProblems.map((item, idx) => ({
        problemId: item.problemId,
        sortOrder: idx + 1,
        points: Number(item.points)
      }))
    };

    setSubmitting(true);
    setFormErrors({});
    try {
      if (modalMode === 'edit' && editingId) {
        await updateAdminContest(authFetch, editingId, payload);
        showToast('Contest updated successfully.');
      } else {
        await createAdminContest(authFetch, payload);
        showToast('Draft contest created successfully.');
      }
      setModalMode(null);
      await loadData();
    } catch (err) {
      setFormErrors({ submit: err?.message || 'Unable to save contest.' });
    } finally {
      setSubmitting(false);
    }
  };

  const handlePublish = async (contest) => {
    if (!window.confirm(`Publish "${contest.title}"? It will become visible to students immediately.`)) return;
    try {
      await publishAdminContest(authFetch, contest.id);
      showToast(`Published "${contest.title}".`);
      await loadData();
    } catch (err) {
      showToast(err?.message || 'Unable to publish contest.');
    }
  };

  const handleCancel = async (contest) => {
    if (!window.confirm(`Cancel "${contest.title}"? Students will no longer be able to participate.`)) return;
    try {
      await cancelAdminContest(authFetch, contest.id);
      showToast(`Cancelled "${contest.title}".`);
      await loadData();
    } catch (err) {
      showToast(err?.message || 'Unable to cancel contest.');
    }
  };

  const openRegistrations = async (contest) => {
    try {
      const data = await getAdminContestRegistrations(authFetch, contest.id);
      setInspectModal({ type: 'registrations', contestTitle: contest.title, data });
    } catch (err) {
      showToast(err?.message || 'Unable to load registrations.');
    }
  };

  const openLeaderboard = async (contest) => {
    try {
      const data = await getAdminContestLeaderboard(authFetch, contest.id);
      setInspectModal({ type: 'leaderboard', contestTitle: contest.title, data });
    } catch (err) {
      showToast(err?.message || 'Unable to load leaderboard.');
    }
  };

  const calculatedDuration = computeDurationMinutes(form.startTimeLocal, form.endTimeLocal);

  return (
    <section className="admin-problems-wrapper contests-page" aria-label="Admin Contest Management">
      <div className="contests-container">
        {toast && (
          <div className="contest-admin-toast" role="status">{toast}</div>
        )}

        <header className="admin-header-row">
          <div className="admin-header-meta">
            <div className="admin-badge-pill">
              <span className="admin-badge-icon">🏆</span>
              <span>ADMINISTRATIVE CONSOLE</span>
            </div>
            <h1 className="admin-page-title">Contest Management</h1>
            <p className="admin-page-description">
              Create, schedule, publish, monitor registrations, and review results for coding contests.
            </p>
          </div>
          <div className="admin-header-actions">
            {onNavigateProblems && (
              <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateProblems}>
                ← Problems
              </button>
            )}
            {onNavigateDashboard && (
              <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateDashboard}>
                Dashboard
              </button>
            )}
            <button type="button" className="btn btn-primary btn-sm" onClick={openCreateModal}>
              + Create Contest
            </button>
          </div>
        </header>

        <section className="achievements-summary-strip" aria-label="Contest statistics">
          <div className="achievements-stat-card">
            <span className="achievements-stat-label">Total Contests</span>
            <span className="achievements-stat-value">{stats.total}</span>
          </div>
          <div className="achievements-stat-card">
            <span className="achievements-stat-label">Drafts</span>
            <span className="achievements-stat-value">{stats.draft}</span>
          </div>
          <div className="achievements-stat-card">
            <span className="achievements-stat-label">Upcoming / Live</span>
            <span className="achievements-stat-value is-accent">{stats.upcoming + stats.ongoing}</span>
          </div>
          <div className="achievements-stat-card">
            <span className="achievements-stat-label">Completed</span>
            <span className="achievements-stat-value">{stats.completed}</span>
          </div>
        </section>

        {status === 'loading' && (
          <div className="contests-state-card" role="status">
            <span className="loading-spinner" aria-hidden="true" />
            <p>Loading contests…</p>
          </div>
        )}

        {status === 'error' && (
          <div className="contests-state-card is-error" role="alert">
            <p>{error}</p>
            <button type="button" className="btn btn-primary btn-sm" onClick={loadData}>Retry</button>
          </div>
        )}

        {status === 'success' && contests.length === 0 && (
          <div className="contests-empty-card">
            <p>No contests created yet. Click <strong>+ Create Contest</strong> to schedule your first round.</p>
          </div>
        )}

        {status === 'success' && contests.length > 0 && (
          <div className="contest-table-wrap">
            <table className="contest-table">
              <thead>
                <tr>
                  <th>Title</th>
                  <th>Status</th>
                  <th>Window (Local)</th>
                  <th>Problems</th>
                  <th>Registered / Subs</th>
                  <th>Scoring</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {contests.map((c) => {
                  const meta = getContestStatusMeta(c.status);
                  const canEdit = c.status === 'DRAFT' || c.status === 'UPCOMING';
                  const canPublish = c.status === 'DRAFT';
                  const canCancel = c.status === 'DRAFT' || c.status === 'UPCOMING' || c.status === 'ONGOING';
                  return (
                    <tr key={c.id}>
                      <td><strong>{c.title}</strong></td>
                      <td><span className={`contest-status-badge tone-${meta.tone}`}>{meta.label}</span></td>
                      <td>
                        <div className="contest-window-cell">
                          <span>{formatContestDateTime(c.startTime)}</span>
                          <span className="contest-muted-text">{formatDuration(c.durationMinutes)}</span>
                        </div>
                      </td>
                      <td>{c.problemCount}</td>
                      <td>{c.registrationCount} / {c.submissionCount}</td>
                      <td>{getScoringModeLabel(c.scoringMode)}</td>
                      <td>
                        <div className="contest-admin-actions">
                          {canEdit && (
                            <button type="button" className="btn btn-secondary btn-sm" onClick={() => openEditModal(c.id)}>
                              Edit
                            </button>
                          )}
                          {canPublish && (
                            <button type="button" className="btn btn-primary btn-sm" onClick={() => handlePublish(c)}>
                              Publish
                            </button>
                          )}
                          <button type="button" className="btn btn-ghost btn-sm" onClick={() => openRegistrations(c)}>
                            Regs
                          </button>
                          <button type="button" className="btn btn-ghost btn-sm" onClick={() => openLeaderboard(c)}>
                            Board
                          </button>
                          {canCancel && (
                            <button type="button" className="btn btn-ghost btn-sm contest-danger-btn" onClick={() => handleCancel(c)}>
                              Cancel
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {/* Create / Edit Contest Modal */}
        {modalMode && (
          <div className="contest-modal-backdrop" role="dialog" aria-modal="true" aria-label={modalMode === 'edit' ? 'Edit Contest' : 'Create Contest'}>
            <div className="contest-modal">
              <div className="contest-modal-header">
                <h2>{modalMode === 'edit' ? 'Edit Contest' : 'Create New Contest'}</h2>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setModalMode(null)} aria-label="Close modal">✕</button>
              </div>

              <form onSubmit={handleSaveContest} className="contest-form">
                {formErrors.submit && <div className="contest-inline-error" role="alert">{formErrors.submit}</div>}

                <label className="contest-field">
                  <span>Title *</span>
                  <input
                    type="text"
                    value={form.title}
                    onChange={(e) => setForm((f) => ({ ...f, title: e.target.value }))}
                    placeholder="e.g., CodeClimb Weekly Contest #1"
                  />
                  {formErrors.title && <small className="contest-field-error">{formErrors.title}</small>}
                </label>

                <label className="contest-field">
                  <span>Description *</span>
                  <textarea
                    rows={3}
                    value={form.description}
                    onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))}
                  />
                  {formErrors.description && <small className="contest-field-error">{formErrors.description}</small>}
                </label>

                <label className="contest-field">
                  <span>Rules</span>
                  <textarea
                    rows={2}
                    value={form.rules}
                    onChange={(e) => setForm((f) => ({ ...f, rules: e.target.value }))}
                  />
                </label>

                <div className="contest-form-row">
                  <label className="contest-field">
                    <span>Start Time (Local → saved UTC) *</span>
                    <input
                      type="datetime-local"
                      value={form.startTimeLocal}
                      onChange={(e) => setForm((f) => ({ ...f, startTimeLocal: e.target.value }))}
                    />
                    {formErrors.startTimeLocal && <small className="contest-field-error">{formErrors.startTimeLocal}</small>}
                  </label>
                  <label className="contest-field">
                    <span>End Time (Local → saved UTC) *</span>
                    <input
                      type="datetime-local"
                      value={form.endTimeLocal}
                      onChange={(e) => setForm((f) => ({ ...f, endTimeLocal: e.target.value }))}
                    />
                    {formErrors.endTimeLocal && <small className="contest-field-error">{formErrors.endTimeLocal}</small>}
                  </label>
                </div>

                <div className="contest-form-row">
                  <label className="contest-field">
                    <span>Calculated Duration</span>
                    <input type="text" readOnly value={calculatedDuration > 0 ? `${calculatedDuration} min (${formatDuration(calculatedDuration)})` : 'Invalid window'} />
                  </label>
                  <label className="contest-field">
                    <span>Scoring Mode</span>
                    <select value={form.scoringMode} onChange={(e) => setForm((f) => ({ ...f, scoringMode: e.target.value }))}>
                      <option value="POINTS">Points + Penalty</option>
                      <option value="BINARY">Binary (1 pt/solve) + Penalty</option>
                    </select>
                  </label>
                  <label className="contest-field">
                    <span>Penalty (min / wrong)</span>
                    <input
                      type="number"
                      min={0}
                      max={120}
                      value={form.penaltyMinutes}
                      onChange={(e) => setForm((f) => ({ ...f, penaltyMinutes: Number(e.target.value) }))}
                    />
                    {formErrors.penaltyMinutes && <small className="contest-field-error">{formErrors.penaltyMinutes}</small>}
                  </label>
                </div>

                <div className="contest-field">
                  <span>Select Contest Problems ({form.selectedProblems.length} selected) *</span>
                  {formErrors.selectedProblems && <small className="contest-field-error">{formErrors.selectedProblems}</small>}
                  <div className="contest-problem-picker">
                    {problems.map((p) => {
                      const selected = form.selectedProblems.find((sp) => sp.problemId === p.id);
                      return (
                        <div key={p.id} className={`contest-picker-row ${selected ? 'is-selected' : ''}`}>
                          <label className="contest-picker-check">
                            <input
                              type="checkbox"
                              checked={Boolean(selected)}
                              onChange={() => toggleProblemSelection(p.id)}
                            />
                            <span>#{p.id} {p.title}</span>
                            <span className={`diff-pill ${(p.difficulty || '').toLowerCase()}`}>{p.difficulty}</span>
                          </label>
                          {selected && (
                            <label className="contest-picker-points">
                              <span>Pts</span>
                              <input
                                type="number"
                                min={1}
                                max={10000}
                                value={selected.points}
                                onChange={(e) => updateProblemPoints(p.id, e.target.value)}
                              />
                            </label>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>

                <div className="contest-modal-footer">
                  <button type="button" className="btn btn-secondary btn-sm" onClick={() => setModalMode(null)}>Cancel</button>
                  <button type="submit" className="btn btn-primary btn-sm" disabled={submitting}>
                    {submitting ? 'Saving…' : modalMode === 'edit' ? 'Save Changes' : 'Create Draft'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        )}

        {/* Registrations / Leaderboard Modal */}
        {inspectModal && (
          <div className="contest-modal-backdrop" role="dialog" aria-modal="true">
            <div className="contest-modal">
              <div className="contest-modal-header">
                <h2>
                  {inspectModal.type === 'registrations' ? 'Registrations' : 'Leaderboard'} — {inspectModal.contestTitle}
                </h2>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setInspectModal(null)}>✕</button>
              </div>

              {inspectModal.type === 'registrations' ? (
                <div>
                  <p className="contest-muted-text" style={{ marginBottom: '0.75rem' }}>
                    Total registered: <strong>{inspectModal.data.totalRegistrations}</strong> · Active participants:{' '}
                    <strong>{inspectModal.data.activeParticipants}</strong> · Total submissions:{' '}
                    <strong>{inspectModal.data.totalSubmissions}</strong>
                  </p>
                  {inspectModal.data.registrations.length === 0 ? (
                    <div className="contests-empty-card"><p>No students registered yet.</p></div>
                  ) : (
                    <div className="contest-table-wrap">
                      <table className="contest-table">
                        <thead>
                          <tr>
                            <th>Student</th>
                            <th>Username</th>
                            <th>Registered At</th>
                          </tr>
                        </thead>
                        <tbody>
                          {inspectModal.data.registrations.map((r) => (
                            <tr key={r.id}>
                              <td>{r.fullName}</td>
                              <td>@{r.username}</td>
                              <td>{formatContestDateTime(r.registeredAt)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              ) : (
                inspectModal.data.entries.length === 0 ? (
                  <div className="contests-empty-card"><p>No leaderboard entries yet.</p></div>
                ) : (
                  <div className="contest-table-wrap">
                    <table className="contest-table">
                      <thead>
                        <tr>
                          <th>Rank</th>
                          <th>Student</th>
                          <th>Score</th>
                          <th>Solved</th>
                          <th>Penalty</th>
                          <th>Subs</th>
                        </tr>
                      </thead>
                      <tbody>
                        {inspectModal.data.entries.map((entry) => (
                          <tr key={entry.username}>
                            <td>#{entry.rank}</td>
                            <td>{entry.fullName} (@{entry.username})</td>
                            <td><strong>{entry.score}</strong></td>
                            <td>{entry.solvedCount} / {entry.totalProblems}</td>
                            <td>{entry.penaltyMinutes}m</td>
                            <td>{entry.submissionsCount}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )
              )}
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
