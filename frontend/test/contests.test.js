import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import {
  computeDurationMinutes,
  filterContestsByStatus,
  formatCountdown,
  formatDuration,
  getContestStatusMeta,
  getScoringModeLabel,
  localInputToUtcIso,
  utcIsoToLocalInput,
  validateContestForm
} from '../src/utils/contests.js';
import {
  cancelAdminContest,
  createAdminContest,
  getAdminContestLeaderboard,
  getAdminContestRegistrations,
  getAdminContests,
  getMyContestSubmissions,
  getStudentContestById,
  getStudentContestLeaderboard,
  getStudentContests,
  publishAdminContest,
  registerStudentContest,
  submitContestSolution,
  unregisterStudentContest,
  updateAdminContest
} from '../src/services/api.js';

describe('contest utility helpers', () => {
  it('maps all 5 lifecycle statuses and scoring modes safely', () => {
    assert.equal(getContestStatusMeta('DRAFT').label, 'Draft');
    assert.equal(getContestStatusMeta('UPCOMING').label, 'Upcoming');
    assert.equal(getContestStatusMeta('ONGOING').label, 'Live Now');
    assert.equal(getContestStatusMeta('COMPLETED').label, 'Completed');
    assert.equal(getContestStatusMeta('CANCELLED').label, 'Cancelled');
    assert.match(getScoringModeLabel('POINTS'), /Points/);
    assert.match(getScoringModeLabel('BINARY'), /Pass\/Fail/);
  });

  it('formats durations and live countdowns accurately', () => {
    assert.equal(formatDuration(90), '1h 30m');
    assert.equal(formatDuration(1500), '1d 1h');
    assert.equal(formatDuration(45), '45m');
    assert.equal(formatDuration(0), '—');

    const base = Date.parse('2026-12-28T10:00:00Z');
    assert.equal(formatCountdown('2026-12-28T11:30:45Z', base), '01:30:45');
    assert.equal(formatCountdown('2026-12-29T12:00:00Z', base), '1d 02:00:00');
    assert.equal(formatCountdown('2026-12-28T09:00:00Z', base), '00:00:00');
  });

  it('converts local datetime inputs to UTC ISO strings and computes duration', () => {
    const startUtc = '2026-12-29T10:00:00.000Z';
    const localInput = utcIsoToLocalInput(startUtc);
    assert.match(localInput, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/);
    const roundTrip = localInputToUtcIso(localInput);
    assert.equal(Date.parse(roundTrip), Date.parse(startUtc));

    const endLocal = utcIsoToLocalInput('2026-12-29T11:30:00.000Z');
    assert.equal(computeDurationMinutes(localInput, endLocal), 90);
    assert.equal(computeDurationMinutes(endLocal, localInput), 0);
  });

  it('validates contest forms and filters by status', () => {
    const invalid = validateContestForm({
      title: '',
      description: '',
      startTimeLocal: '2026-12-29T12:00',
      endTimeLocal: '2026-12-29T10:00',
      penaltyMinutes: 200,
      selectedProblems: []
    });
    assert.ok(invalid.title);
    assert.ok(invalid.description);
    assert.ok(invalid.endTimeLocal);
    assert.ok(invalid.penaltyMinutes);
    assert.ok(invalid.selectedProblems);

    const valid = validateContestForm({
      title: 'Weekly #1',
      description: 'Practice round',
      rules: 'Be honest',
      startTimeLocal: '2026-12-29T10:00',
      endTimeLocal: '2026-12-29T11:30',
      penaltyMinutes: 10,
      selectedProblems: [{ problemId: 1, sortOrder: 1, points: 100 }]
    });
    assert.deepEqual(valid, {});

    const sample = [
      { id: 1, status: 'UPCOMING' },
      { id: 2, status: 'ONGOING' },
      { id: 3, status: 'COMPLETED' }
    ];
    assert.equal(filterContestsByStatus(sample, 'ALL').length, 3);
    assert.deepEqual(filterContestsByStatus(sample, 'ONGOING').map((c) => c.id), [2]);
  });
});

describe('contest API helpers', () => {
  it('dispatches exact admin and student contest REST endpoints via authFetch', async () => {
    const calls = [];
    const mockAuthFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method });
      return {};
    };

    await getAdminContests(mockAuthFetch);
    await createAdminContest(mockAuthFetch, { title: 'A' });
    await updateAdminContest(mockAuthFetch, 5, { title: 'B' });
    await publishAdminContest(mockAuthFetch, 5);
    await cancelAdminContest(mockAuthFetch, 5);
    await getAdminContestRegistrations(mockAuthFetch, 5);
    await getAdminContestLeaderboard(mockAuthFetch, 5);

    await getStudentContests(mockAuthFetch);
    await getStudentContestById(mockAuthFetch, 5);
    await registerStudentContest(mockAuthFetch, 5);
    await unregisterStudentContest(mockAuthFetch, 5);
    await submitContestSolution(mockAuthFetch, 5, { problemId: 1, language: 'java', sourceCode: 'x' });
    await getMyContestSubmissions(mockAuthFetch, 5);
    await getStudentContestLeaderboard(mockAuthFetch, 5);

    assert.deepEqual(calls, [
      { endpoint: '/api/admin/contests', method: 'GET' },
      { endpoint: '/api/admin/contests', method: 'POST' },
      { endpoint: '/api/admin/contests/5', method: 'PUT' },
      { endpoint: '/api/admin/contests/5/publish', method: 'POST' },
      { endpoint: '/api/admin/contests/5/cancel', method: 'POST' },
      { endpoint: '/api/admin/contests/5/registrations', method: 'GET' },
      { endpoint: '/api/admin/contests/5/leaderboard', method: 'GET' },
      { endpoint: '/api/student/contests', method: 'GET' },
      { endpoint: '/api/student/contests/5', method: 'GET' },
      { endpoint: '/api/student/contests/5/register', method: 'POST' },
      { endpoint: '/api/student/contests/5/register', method: 'DELETE' },
      { endpoint: '/api/student/contests/5/submit', method: 'POST' },
      { endpoint: '/api/student/contests/5/submissions', method: 'GET' },
      { endpoint: '/api/student/contests/5/leaderboard', method: 'GET' }
    ]);
  });
});
