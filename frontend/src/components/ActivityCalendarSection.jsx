import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { getStudentActivityCalendar } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import {
  WEEKDAY_LABELS,
  buildActivityCalendarGrid,
  formatActivityTooltip,
  formatReadableActivityDate,
  getAdjacentYearOptions,
  normalizeActivityCalendar
} from '../utils/activityCalendar';

const CURRENT_YEAR = new Date().getFullYear();

function ActivityCalendarSection({ authFetch, sessionKey, refreshSignal = 0 }) {
  const [selectedYear, setSelectedYear] = useState(CURRENT_YEAR);
  const [state, setState] = useState({
    key: null,
    status: 'loading',
    data: normalizeActivityCalendar(null, CURRENT_YEAR),
    error: ''
  });
  const [activeCell, setActiveCell] = useState(null);
  const requestKey = `${sessionKey ?? 'anon'}:${selectedYear}:${refreshSignal}`;
  const sessionKeyRef = useRef(sessionKey);
  const prevRefreshRef = useRef(refreshSignal);

  useEffect(() => {
    sessionKeyRef.current = sessionKey;
  }, [sessionKey]);

  const loadCalendar = useCallback(async ({ force = false } = {}) => {
    const reqSession = sessionKeyRef.current;
    if (!reqSession) return;

    const resourceKey = `activity-calendar:${selectedYear}`;
    setState((prev) => ({
      key: requestKey,
      status: 'loading',
      data: prev.data?.year === selectedYear && prev.key?.startsWith(`${reqSession}:`)
        ? prev.data
        : normalizeActivityCalendar(null, selectedYear),
      error: ''
    }));

    try {
      const payload = await apiRequestCache.getOrFetch(
        reqSession,
        resourceKey,
        () => getStudentActivityCalendar(authFetch, selectedYear),
        { force }
      );
      if (sessionKeyRef.current === reqSession) {
        setState({
          key: requestKey,
          status: 'success',
          data: normalizeActivityCalendar(payload, selectedYear),
          error: ''
        });
      }
    } catch (error) {
      if (sessionKeyRef.current === reqSession) {
        setState({
          key: requestKey,
          status: 'error',
          data: normalizeActivityCalendar(null, selectedYear),
          error: error?.message || 'Unable to load coding activity calendar.'
        });
      }
    }
  }, [authFetch, selectedYear, requestKey]);

  useEffect(() => {
    if (!sessionKey) return undefined;
    const isRefresh = prevRefreshRef.current !== refreshSignal;
    prevRefreshRef.current = refreshSignal;
    loadCalendar({ force: isRefresh });
    return undefined;
  }, [sessionKey, refreshSignal, loadCalendar]);

  const currentStatus = state.key === requestKey ? state.status : 'loading';
  const calendar = state.data;

  const grid = useMemo(
    () => buildActivityCalendarGrid(selectedYear, calendar.days),
    [selectedYear, calendar.days]
  );

  const yearOptions = useMemo(() => {
    const set = new Set([CURRENT_YEAR, selectedYear, ...(calendar.availableYears || [])]);
    return Array.from(set).sort((a, b) => b - a);
  }, [calendar.availableYears, selectedYear]);

  const nav = getAdjacentYearOptions(yearOptions, selectedYear, 2020);
  const handleSelectYear = (year) => {
    setActiveCell(null);
    setSelectedYear(year);
  };

  return (
    <section className="dashboard-card activity-calendar-card" aria-labelledby="activity-calendar-title">
      <div className="activity-calendar-header">
        <div>
          <span className="dashboard-section-eyebrow">CODING ACTIVITY</span>
          <h3 id="activity-calendar-title" className="dashboard-section-title">
            Activity Calendar
          </h3>
          <p className="dashboard-section-desc">
            Genuine completed submission attempts by day (pending and running executions are excluded).
          </p>
        </div>

        <div className="activity-year-controls" aria-label="Activity calendar year selector">
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => handleSelectYear(nav.prevYear)}
            disabled={!nav.canGoPrev}
            aria-label={`View activity for ${nav.prevYear}`}
          >
            ←
          </button>
          <select
            className="catalog-topic-select activity-year-select"
            value={selectedYear}
            onChange={(e) => handleSelectYear(Number(e.target.value))}
            aria-label="Select year"
          >
            {yearOptions.map((year) => (
              <option key={year} value={year}>{year}</option>
            ))}
          </select>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => handleSelectYear(nav.nextYear)}
            disabled={!nav.canGoNext}
            aria-label={`View activity for ${nav.nextYear}`}
          >
            →
          </button>
        </div>
      </div>

      {currentStatus === 'loading' && (
        <div className="activity-state-box" role="status" aria-live="polite">
          <span className="problems-loading-spinner" aria-hidden="true" />
          <span>Loading {selectedYear} coding activity…</span>
        </div>
      )}

      {currentStatus === 'error' && (
        <div className="activity-state-box is-error" role="alert">
          <span>{state.error}</span>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={() => loadCalendar({ force: true })}
          >
            ↻ Retry
          </button>
        </div>
      )}

      {currentStatus === 'success' && (
        <>
          <div className="activity-stats-strip">
            <div className="activity-stat-pill">
              <strong>{calendar.currentStreak}</strong>
              <span>Current streak</span>
            </div>
            <div className="activity-stat-pill">
              <strong>{calendar.longestStreak}</strong>
              <span>Longest streak</span>
            </div>
            <div className="activity-stat-pill">
              <strong>{calendar.totalActiveDays}</strong>
              <span>Active days</span>
            </div>
            <div className="activity-stat-pill">
              <strong>{calendar.totalSubmissions}</strong>
              <span>Submissions ({selectedYear})</span>
            </div>
            <div className="activity-stat-pill">
              <strong>{calendar.acceptedSubmissions}</strong>
              <span>Accepted</span>
            </div>
          </div>

          <div className="activity-heatmap-scroll">
            <div
              className="activity-heatmap-layout"
              style={{ '--activity-week-count': grid.weeks.length }}
            >
              <div className="activity-month-row" aria-hidden="true">
                {grid.monthLabels.map((month) => (
                  <span
                    key={`${month.label}-${month.weekIndex}`}
                    className="activity-month-label"
                    style={{ gridColumn: `${month.weekIndex + 1}` }}
                  >
                    {month.label}
                  </span>
                ))}
              </div>

              <div className="activity-grid-body">
                <div className="activity-weekday-col" aria-hidden="true">
                  {Array.from({ length: 7 }).map((_, rowIndex) => {
                    const match = WEEKDAY_LABELS.find((w) => w.row === rowIndex);
                    return (
                      <span key={rowIndex} className="activity-weekday-label">
                        {match ? match.label : ''}
                      </span>
                    );
                  })}
                </div>

                <div
                  className="activity-weeks-grid"
                  role="grid"
                  aria-label={`${selectedYear} coding activity heatmap`}
                >
                  {grid.weeks.map((week, weekIndex) => (
                    <div key={`week-${weekIndex}`} className="activity-week-col" role="row">
                      {week.map((cell) => {
                        if (cell.isPadding) {
                          return <span key={cell.key} className="activity-cell is-padding" aria-hidden="true" />;
                        }
                        const tooltip = formatActivityTooltip(cell);
                        return (
                          <button
                            key={cell.key}
                            type="button"
                            className={`activity-cell level-${cell.activityLevel}${activeCell?.date === cell.date ? ' is-selected' : ''}`}
                            aria-label={tooltip}
                            title={tooltip}
                            onMouseEnter={() => setActiveCell(cell)}
                            onFocus={() => setActiveCell(cell)}
                            onClick={() => setActiveCell(cell)}
                          />
                        );
                      })}
                    </div>
                  ))}
                </div>
              </div>
            </div>
          </div>

          <div className="activity-footer-row">
            <div className="activity-tooltip-readout" aria-live="polite">
              {activeCell
                ? formatActivityTooltip(activeCell)
                : calendar.totalSubmissions === 0
                  ? `No completed submissions recorded in ${selectedYear} yet. Solve a problem to light up your calendar.`
                  : (calendar.lastActivityDate
                      ? `Last active: ${formatReadableActivityDate(calendar.lastActivityDate)} · Hover or focus any day for details.`
                      : 'Hover or focus any day for details.')}
            </div>
            <div className="activity-legend" aria-label="Activity intensity legend">
              <span>Less</span>
              {[0, 1, 2, 3, 4].map((level) => (
                <span key={level} className={`activity-cell level-${level} is-legend`} aria-hidden="true" />
              ))}
              <span>More</span>
            </div>
          </div>
        </>
      )}
    </section>
  );
}

export default ActivityCalendarSection;
