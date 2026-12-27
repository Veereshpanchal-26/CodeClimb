export const ACHIEVEMENT_CATEGORIES = [
  'MILESTONES',
  'DIFFICULTY',
  'CONSISTENCY',
  'TOPICS',
  'LEARNING'
];

export const CATEGORY_LABELS = {
  ALL: 'All',
  MILESTONES: 'Milestones',
  DIFFICULTY: 'Difficulty',
  CONSISTENCY: 'Consistency',
  TOPICS: 'Topics',
  LEARNING: 'Learning'
};

export const EMPTY_SUMMARY = Object.freeze({
  totalBadges: 0,
  earnedBadges: 0,
  lockedBadges: 0,
  completionPercentage: 0,
  earnedByCategory: Object.freeze({
    MILESTONES: 0,
    DIFFICULTY: 0,
    CONSISTENCY: 0,
    TOPICS: 0,
    LEARNING: 0
  })
});

function toNonNegativeInt(value, fallback = 0) {
  const num = Number(value);
  if (!Number.isFinite(num) || num < 0) return fallback;
  return Math.floor(num);
}

export function normalizeAchievement(raw) {
  if (!raw || typeof raw !== 'object') return null;
  const target = Math.max(1, toNonNegativeInt(raw.target, 1));
  const currentProgress = Math.min(target, toNonNegativeInt(raw.currentProgress, 0));
  const earned = Boolean(raw.earned);
  const rawPct = Number(raw.progressPercentage);
  const computedPct = earned ? 100 : Math.round((currentProgress * 100) / target);
  const progressPercentage = Number.isFinite(rawPct)
    ? Math.max(0, Math.min(100, Math.round(rawPct)))
    : Math.max(0, Math.min(100, computedPct));

  return {
    code: typeof raw.code === 'string' ? raw.code : '',
    title: typeof raw.title === 'string' ? raw.title : 'Achievement',
    description: typeof raw.description === 'string' ? raw.description : '',
    category: typeof raw.category === 'string' ? raw.category.toUpperCase() : 'MILESTONES',
    icon: typeof raw.icon === 'string' && raw.icon.trim() ? raw.icon : '🏅',
    earned,
    currentProgress,
    target,
    progressPercentage,
    earnedAt: earned && typeof raw.earnedAt === 'string' && raw.earnedAt.trim() ? raw.earnedAt : null
  };
}

export function normalizeAchievementsSummary(raw) {
  if (!raw || typeof raw !== 'object') {
    return {
      ...EMPTY_SUMMARY,
      earnedByCategory: { ...EMPTY_SUMMARY.earnedByCategory }
    };
  }
  const totalBadges = toNonNegativeInt(raw.totalBadges, 0);
  const earnedBadges = Math.min(totalBadges || toNonNegativeInt(raw.earnedBadges, 0), toNonNegativeInt(raw.earnedBadges, 0));
  const lockedBadges = raw.lockedBadges !== undefined
    ? toNonNegativeInt(raw.lockedBadges, Math.max(0, totalBadges - earnedBadges))
    : Math.max(0, totalBadges - earnedBadges);
  const rawPct = Number(raw.completionPercentage);
  const completionPercentage = Number.isFinite(rawPct)
    ? Math.max(0, Math.min(100, Math.round(rawPct)))
    : (totalBadges === 0 ? 0 : Math.round((earnedBadges * 100) / totalBadges));

  const earnedByCategory = {};
  for (const cat of ACHIEVEMENT_CATEGORIES) {
    earnedByCategory[cat] = toNonNegativeInt(raw.earnedByCategory?.[cat], 0);
  }

  return {
    totalBadges,
    earnedBadges,
    lockedBadges,
    completionPercentage,
    earnedByCategory
  };
}

export function normalizeAchievementsResponse(raw) {
  if (!raw || typeof raw !== 'object') {
    return {
      summary: normalizeAchievementsSummary(null),
      earned: [],
      locked: [],
      achievements: []
    };
  }

  const allSource = Array.isArray(raw.achievements)
    ? raw.achievements
    : [
        ...(Array.isArray(raw.earned) ? raw.earned : []),
        ...(Array.isArray(raw.locked) ? raw.locked : [])
      ];
  const achievements = allSource.map(normalizeAchievement).filter(Boolean);
  const earned = Array.isArray(raw.earned)
    ? raw.earned.map(normalizeAchievement).filter(Boolean)
    : achievements.filter((item) => item.earned);
  const locked = Array.isArray(raw.locked)
    ? raw.locked.map(normalizeAchievement).filter(Boolean)
    : achievements.filter((item) => !item.earned);

  const summary = raw.summary
    ? normalizeAchievementsSummary(raw.summary)
    : normalizeAchievementsSummary({
        totalBadges: achievements.length,
        earnedBadges: earned.length,
        lockedBadges: locked.length
      });

  return { summary, earned, locked, achievements };
}

export function getCategoryLabel(category) {
  const key = typeof category === 'string' ? category.toUpperCase() : '';
  return CATEGORY_LABELS[key] || category || 'General';
}

export function filterAchievementsByCategory(items, category = 'ALL') {
  if (!Array.isArray(items)) return [];
  const normalizedCategory = typeof category === 'string' ? category.toUpperCase() : 'ALL';
  if (!normalizedCategory || normalizedCategory === 'ALL') {
    return items;
  }
  return items.filter((item) => item?.category === normalizedCategory);
}

export function getAchievementProgressText(achievement) {
  if (!achievement) return '0 / 1';
  const target = Math.max(1, toNonNegativeInt(achievement.target, 1));
  const current = Math.min(target, toNonNegativeInt(achievement.currentProgress, 0));
  return `${current} / ${target}`;
}

export function formatAchievementDate(isoString) {
  if (!isoString || typeof isoString !== 'string') return null;
  const parsed = new Date(isoString);
  if (Number.isNaN(parsed.getTime())) return null;
  return parsed.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric'
  });
}
