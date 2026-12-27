/**
 * Pure formatting and normalization helpers for the Student Leaderboard.
 * Never fabricates names, ranks, or scores when backend data is empty or missing.
 */

function toNonNegativeInt(value) {
  const num = Number(value);
  return Number.isFinite(num) && num >= 0 ? Math.floor(num) : 0;
}

export function getSafeInitials(entry) {
  if (typeof entry?.initials === 'string' && entry.initials.trim()) {
    return entry.initials.trim().slice(0, 2).toUpperCase();
  }
  const name = typeof entry?.displayName === 'string' ? entry.displayName.trim() : '';
  if (!name) return 'S';
  const parts = name.split(/\s+/).filter(Boolean);
  return parts.slice(0, 2).map((p) => p.charAt(0).toUpperCase()).join('') || 'S';
}

export function normalizeLeaderboardEntry(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const rank = toNonNegativeInt(raw.rank);
  const displayName = typeof raw.displayName === 'string' && raw.displayName.trim()
    ? raw.displayName.trim()
    : 'Student';

  return {
    rank,
    displayName,
    initials: getSafeInitials({ initials: raw.initials, displayName }),
    hasProfilePhoto: raw.hasProfilePhoto === true,
    totalSolved: toNonNegativeInt(raw.totalSolved),
    easySolved: toNonNegativeInt(raw.easySolved),
    mediumSolved: toNonNegativeInt(raw.mediumSolved),
    hardSolved: toNonNegativeInt(raw.hardSolved),
    currentUser: raw.currentUser === true
  };
}

export function normalizeLeaderboardResponse(payload) {
  if (!payload || typeof payload !== 'object') {
    return {
      entries: [],
      topThree: [],
      currentStudent: null,
      page: 0,
      size: 20,
      totalStudents: 0,
      totalPages: 0,
      hasNext: false,
      hasPrevious: false
    };
  }

  return {
    entries: Array.isArray(payload.entries)
      ? payload.entries.map(normalizeLeaderboardEntry).filter(Boolean)
      : [],
    topThree: Array.isArray(payload.topThree)
      ? payload.topThree.map(normalizeLeaderboardEntry).filter(Boolean)
      : [],
    currentStudent: normalizeLeaderboardEntry(payload.currentStudent),
    page: toNonNegativeInt(payload.page),
    size: toNonNegativeInt(payload.size) || 20,
    totalStudents: toNonNegativeInt(payload.totalStudents),
    totalPages: toNonNegativeInt(payload.totalPages),
    hasNext: payload.hasNext === true,
    hasPrevious: payload.hasPrevious === true
  };
}

export function getRankAccentTone(rank) {
  if (rank === 1) return 'gold';
  if (rank === 2) return 'silver';
  if (rank === 3) return 'bronze';
  return 'default';
}

export function formatRankLabel(rank) {
  const num = toNonNegativeInt(rank);
  return num > 0 ? `#${num}` : '—';
}
