import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  buildActivityCalendarGrid,
  formatActivityTooltip,
  getActivityLevel,
  getAdjacentYearOptions,
  isLeapYear,
  normalizeActivityCalendar
} from '../src/utils/activityCalendar.js';
import { getStudentActivityCalendar } from '../src/services/api.js';
import { createRequestCache } from '../src/utils/requestCache.js';

describe('Coding Activity Calendar Utilities & API Helpers', () => {
  it('detects leap years accurately', () => {
    assert.equal(isLeapYear(2024), true);
    assert.equal(isLeapYear(2000), true);
    assert.equal(isLeapYear(2026), false);
    assert.equal(isLeapYear(1900), false);
  });

  it('maps submission counts to deterministic intensity levels 0-4', () => {
    assert.equal(getActivityLevel(0), 0);
    assert.equal(getActivityLevel(-2), 0);
    assert.equal(getActivityLevel(1), 1);
    assert.equal(getActivityLevel(2), 1);
    assert.equal(getActivityLevel(3), 2);
    assert.equal(getActivityLevel(4), 2);
    assert.equal(getActivityLevel(5), 3);
    assert.equal(getActivityLevel(6), 3);
    assert.equal(getActivityLevel(7), 4);
    assert.equal(getActivityLevel(25), 4);
  });

  it('builds complete 365-day and 366-day grids with leading/trailing padding and month labels', () => {
    const grid2026 = buildActivityCalendarGrid(2026, [
      { date: '2026-01-01', totalSubmissions: 2, acceptedSubmissions: 1, active: true, activityLevel: 1 },
      { date: '2026-12-31', totalSubmissions: 7, acceptedSubmissions: 5, active: true, activityLevel: 4 }
    ]);
    assert.equal(grid2026.totalDays, 365);
    assert.equal(grid2026.monthLabels.length, 12);
    assert.equal(grid2026.monthLabels[0].label, 'Jan');
    assert.equal(grid2026.monthLabels[11].label, 'Dec');
    const realCells2026 = grid2026.weeks.flat().filter((c) => !c.isPadding);
    assert.equal(realCells2026.length, 365);
    assert.equal(realCells2026[0].date, '2026-01-01');
    assert.equal(realCells2026[0].activityLevel, 1);
    assert.equal(realCells2026[364].date, '2026-12-31');
    assert.equal(realCells2026[364].activityLevel, 4);
    // Jan 1, 2026 is Thursday (day 4) -> 4 leading padding cells
    assert.equal(grid2026.weeks[0].filter((c) => c.isPadding).length, 4);
    // Every week has exactly 7 rows
    assert.ok(grid2026.weeks.every((week) => week.length === 7));

    const grid2024 = buildActivityCalendarGrid(2024, [
      { date: '2024-02-29', totalSubmissions: 3, acceptedSubmissions: 2, active: true, activityLevel: 2 }
    ]);
    assert.equal(grid2024.totalDays, 366);
    const feb29 = grid2024.weeks.flat().find((c) => c.date === '2024-02-29');
    assert.ok(feb29);
    assert.equal(feb29.totalSubmissions, 3);
    assert.equal(feb29.acceptedSubmissions, 2);
    assert.equal(feb29.activityLevel, 2);
  });

  it('normalizes empty activity payloads without inventing fake data', () => {
    const empty = normalizeActivityCalendar(null, 2026);
    assert.equal(empty.year, 2026);
    assert.equal(empty.totalSubmissions, 0);
    assert.equal(empty.acceptedSubmissions, 0);
    assert.equal(empty.totalActiveDays, 0);
    assert.equal(empty.currentStreak, 0);
    assert.equal(empty.longestStreak, 0);
    assert.equal(empty.lastActivityDate, null);
    assert.deepEqual(empty.days, []);
  });

  it('formats accessible tooltip text accurately for active, single, and empty days', () => {
    assert.equal(formatActivityTooltip({ isPadding: true }), '');
    assert.equal(
      formatActivityTooltip({ date: '2026-01-01', totalSubmissions: 0, acceptedSubmissions: 0 }),
      'Jan 1, 2026 — No completed submissions'
    );
    assert.equal(
      formatActivityTooltip({ date: '2024-02-29', totalSubmissions: 1, acceptedSubmissions: 1 }),
      'Feb 29, 2024 — 1 submission (1 accepted)'
    );
    assert.equal(
      formatActivityTooltip({ date: '2026-12-27', totalSubmissions: 5, acceptedSubmissions: 3 }),
      'Dec 27, 2026 — 5 submissions (3 accepted)'
    );
  });

  it('computes year navigation bounds cleanly', () => {
    assert.deepEqual(getAdjacentYearOptions([2026, 2025, 2024], 2026, 2020), {
      canGoPrev: true,
      canGoNext: false,
      prevYear: 2025,
      nextYear: 2027
    });
    assert.deepEqual(getAdjacentYearOptions([2026, 2025], 2020, 2020), {
      canGoPrev: false,
      canGoNext: true,
      prevYear: 2019,
      nextYear: 2021
    });
  });

  it('dispatches exact REST endpoint and supports cached retry/isolation', async () => {
    const calls = [];
    const authFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method });
      return { year: 2026, days: [] };
    };

    await getStudentActivityCalendar(authFetch, 2026);
    await getStudentActivityCalendar(authFetch);
    assert.deepEqual(calls, [
      { endpoint: '/api/student/activity-calendar?year=2026', method: 'GET' },
      { endpoint: '/api/student/activity-calendar', method: 'GET' }
    ]);

    const cache = createRequestCache();
    let fetches = 0;
    await assert.rejects(
      () => cache.getOrFetch('1:1', 'activity-calendar:2026', async () => {
        fetches += 1;
        throw new Error('temporary error');
      }),
      /temporary error/
    );
    const recovered = await cache.getOrFetch('1:1', 'activity-calendar:2026', async () => {
      fetches += 1;
      return { year: 2026, totalSubmissions: 2 };
    });
    assert.equal(fetches, 2);
    assert.equal(recovered.totalSubmissions, 2);
    cache.clearAll();
    const bob = await cache.getOrFetch('2:2', 'activity-calendar:2026', async () => {
      fetches += 1;
      return { year: 2026, totalSubmissions: 0 };
    });
    assert.equal(fetches, 3);
    assert.equal(bob.totalSubmissions, 0);
  });
});
