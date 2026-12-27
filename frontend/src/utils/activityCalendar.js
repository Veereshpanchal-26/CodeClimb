/**
 * Pure utilities for generating and formatting CodeClimb's GitHub-style
 * Coding Activity Calendar without any fabricated or placeholder data.
 * Uses UTC date arithmetic exclusively so daylight-saving transitions never skip or duplicate dates.
 */

export const MONTH_LABELS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
export const WEEKDAY_LABELS = [
  { row: 1, label: 'Mon' },
  { row: 3, label: 'Wed' },
  { row: 5, label: 'Fri' }
];

export function isLeapYear(year) {
  const y = Number(year);
  if (!Number.isInteger(y)) return false;
  return (y % 4 === 0 && y % 100 !== 0) || y % 400 === 0;
}

export function getActivityLevel(totalSubmissions) {
  const count = Number(totalSubmissions);
  if (!Number.isFinite(count) || count <= 0) return 0;
  if (count <= 2) return 1;
  if (count <= 4) return 2;
  if (count <= 6) return 3;
  return 4;
}

export function formatDateKeyFromUTC(date) {
  const y = date.getUTCFullYear();
  const m = String(date.getUTCMonth() + 1).padStart(2, '0');
  const d = String(date.getUTCDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function formatReadableActivityDate(dateKey) {
  if (typeof dateKey !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(dateKey)) {
    return 'Unknown date';
  }
  const [y, m, d] = dateKey.split('-').map(Number);
  const utc = new Date(Date.UTC(y, m - 1, d));
  if (Number.isNaN(utc.getTime())) return dateKey;
  return `${MONTH_LABELS[utc.getUTCMonth()]} ${utc.getUTCDate()}, ${utc.getUTCFullYear()}`;
}

export function formatActivityTooltip(cell) {
  if (!cell || cell.isPadding) return '';
  const dateLabel = formatReadableActivityDate(cell.date);
  const total = Number(cell.totalSubmissions) || 0;
  const accepted = Number(cell.acceptedSubmissions) || 0;

  if (total <= 0) {
    return `${dateLabel} — No completed submissions`;
  }
  const noun = total === 1 ? 'submission' : 'submissions';
  return `${dateLabel} — ${total} ${noun} (${accepted} accepted)`;
}

function toNonNegativeInt(value) {
  const num = Number(value);
  return Number.isFinite(num) && num >= 0 ? Math.floor(num) : 0;
}

/**
 * Normalizes backend ActivityCalendarResponse safely while preserving real zero-activity state.
 */
export function normalizeActivityCalendar(payload, fallbackYear = new Date().getFullYear()) {
  const rawYear = Number(payload?.year);
  const year = Number.isInteger(rawYear) && rawYear >= 2020 ? rawYear : fallbackYear;
  const availableYears = Array.isArray(payload?.availableYears) && payload.availableYears.length > 0
    ? [...new Set(payload.availableYears.map(Number).filter((y) => Number.isInteger(y) && y >= 2020))].sort((a, b) => b - a)
    : [year];

  return {
    year,
    totalSubmissions: toNonNegativeInt(payload?.totalSubmissions),
    acceptedSubmissions: toNonNegativeInt(payload?.acceptedSubmissions),
    totalActiveDays: toNonNegativeInt(payload?.totalActiveDays),
    currentStreak: toNonNegativeInt(payload?.currentStreak),
    longestStreak: toNonNegativeInt(payload?.longestStreak),
    lastActivityDate: typeof payload?.lastActivityDate === 'string' ? payload.lastActivityDate : null,
    availableYears,
    days: Array.isArray(payload?.days) ? payload.days : []
  };
}

/**
 * Builds a Sunday-through-Saturday weekly matrix covering every calendar day of `year`
 * (365 days in normal years, 366 days in leap years) with leading/trailing padding cells.
 */
export function buildActivityCalendarGrid(year, apiDays = []) {
  const numericYear = Number(year);
  const byDate = new Map();

  if (Array.isArray(apiDays)) {
    for (const day of apiDays) {
      if (!day || typeof day.date !== 'string') continue;
      const total = toNonNegativeInt(day.totalSubmissions);
      const accepted = Math.min(total, toNonNegativeInt(day.acceptedSubmissions));
      const level = Number.isInteger(day.activityLevel)
        ? Math.max(0, Math.min(4, day.activityLevel))
        : getActivityLevel(total);
      byDate.set(day.date, {
        date: day.date,
        totalSubmissions: total,
        acceptedSubmissions: accepted,
        active: Boolean(day.active ?? total > 0),
        activityLevel: total > 0 ? level : 0
      });
    }
  }

  const jan1 = new Date(Date.UTC(numericYear, 0, 1));
  const dec31 = new Date(Date.UTC(numericYear, 11, 31));
  const leadingEmpty = jan1.getUTCDay(); // 0 = Sun .. 6 = Sat
  const trailingEmpty = 6 - dec31.getUTCDay();
  const totalDays = isLeapYear(numericYear) ? 366 : 365;

  const flatCells = [];
  for (let i = 0; i < leadingEmpty; i++) {
    flatCells.push({ isPadding: true, key: `pad-start-${i}` });
  }

  for (let offset = 0; offset < totalDays; offset++) {
    const current = new Date(Date.UTC(numericYear, 0, 1 + offset));
    const dateKey = formatDateKeyFromUTC(current);
    const entry = byDate.get(dateKey);
    flatCells.push({
      isPadding: false,
      key: dateKey,
      date: dateKey,
      month: current.getUTCMonth(),
      dayOfMonth: current.getUTCDate(),
      totalSubmissions: entry ? entry.totalSubmissions : 0,
      acceptedSubmissions: entry ? entry.acceptedSubmissions : 0,
      active: entry ? entry.active : false,
      activityLevel: entry ? entry.activityLevel : 0
    });
  }

  for (let i = 0; i < trailingEmpty; i++) {
    flatCells.push({ isPadding: true, key: `pad-end-${i}` });
  }

  const weeks = [];
  for (let i = 0; i < flatCells.length; i += 7) {
    weeks.push(flatCells.slice(i, i + 7));
  }

  const monthLabels = [];
  const seenMonths = new Set();
  for (let weekIndex = 0; weekIndex < weeks.length; weekIndex++) {
    const firstOfMonth = weeks[weekIndex].find((cell) => !cell.isPadding && cell.dayOfMonth === 1);
    if (firstOfMonth && !seenMonths.has(firstOfMonth.month)) {
      seenMonths.add(firstOfMonth.month);
      monthLabels.push({ label: MONTH_LABELS[firstOfMonth.month], weekIndex });
    }
  }

  return {
    year: numericYear,
    totalDays,
    weeks,
    monthLabels
  };
}

export function getAdjacentYearOptions(availableYears, selectedYear, minYear = 2020) {
  const years = Array.isArray(availableYears) && availableYears.length > 0
    ? [...availableYears].sort((a, b) => a - b)
    : [selectedYear];
  const currentMax = Math.max(...years, selectedYear);
  const currentMin = Math.min(...years, minYear);
  return {
    canGoPrev: selectedYear > currentMin,
    canGoNext: selectedYear < currentMax,
    prevYear: selectedYear - 1,
    nextYear: selectedYear + 1
  };
}
