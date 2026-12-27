/**
 * Pure utilities for normalizing and displaying CodeClimb's DSA Learning Roadmap.
 * Zero duplicate topic vocabularies: strictly reflects backend canonical topics.
 */

export const ROADMAP_STATUS_META = {
  COMPLETED: { label: 'Completed', tone: 'completed' },
  IN_PROGRESS: { label: 'In Progress', tone: 'in-progress' },
  NOT_STARTED: { label: 'Not Started', tone: 'not-started' },
  LOCKED: { label: 'Locked', tone: 'locked' }
};

export const DIFFICULTY_STAGE_META = {
  BEGINNER: { label: 'Beginner', tone: 'easy' },
  INTERMEDIATE: { label: 'Intermediate', tone: 'medium' },
  ADVANCED: { label: 'Advanced', tone: 'hard' }
};

function toNonNegativeInt(value) {
  const num = Number(value);
  return Number.isFinite(num) && num >= 0 ? Math.floor(num) : 0;
}

export function formatRoadmapPercentage(value) {
  const num = Number(value);
  if (!Number.isFinite(num) || num <= 0) return 0;
  if (num >= 100) return 100;
  return Math.round(num * 10) / 10;
}

export function normalizeRoadmapSummary(summary) {
  if (!summary || typeof summary !== 'object') {
    return {
      totalSteps: 0,
      completedSteps: 0,
      inProgressSteps: 0,
      remainingSteps: 0,
      lockedSteps: 0,
      completionPercentage: 0,
      completedStepIds: [],
      nextRecommendedStepId: null
    };
  }

  return {
    totalSteps: toNonNegativeInt(summary.totalSteps),
    completedSteps: toNonNegativeInt(summary.completedSteps),
    inProgressSteps: toNonNegativeInt(summary.inProgressSteps),
    remainingSteps: toNonNegativeInt(summary.remainingSteps),
    lockedSteps: toNonNegativeInt(summary.lockedSteps),
    completionPercentage: formatRoadmapPercentage(summary.completionPercentage),
    completedStepIds: Array.isArray(summary.completedStepIds) ? summary.completedStepIds : [],
    nextRecommendedStepId: summary.nextRecommendedStepId ?? null
  };
}

export function normalizeRoadmapPayload(payload) {
  if (!payload || typeof payload !== 'object') {
    return { summary: normalizeRoadmapSummary(null), stages: [] };
  }

  const stages = Array.isArray(payload.stages)
    ? payload.stages.map((stage) => ({
        stageOrder: toNonNegativeInt(stage?.stageOrder),
        title: typeof stage?.title === 'string' ? stage.title : 'Learning Stage',
        completedCount: toNonNegativeInt(stage?.completedCount),
        totalCount: toNonNegativeInt(stage?.totalCount),
        steps: Array.isArray(stage?.steps) ? stage.steps : []
      }))
    : [];

  return {
    summary: normalizeRoadmapSummary(payload.summary),
    stages
  };
}

export function getUnmetPrerequisites(step) {
  const prereqs = Array.isArray(step?.prerequisites) ? step.prerequisites : [];
  return prereqs.filter((item) => item && item.completed !== true);
}

export function findRecommendedStep(stages, nextRecommendedStepId) {
  if (!Array.isArray(stages) || nextRecommendedStepId == null) {
    return null;
  }
  for (const stage of stages) {
    const steps = Array.isArray(stage?.steps) ? stage.steps : [];
    const match = steps.find((step) => Number(step?.id) === Number(nextRecommendedStepId));
    if (match) {
      return match;
    }
  }
  return null;
}

export function getRoadmapStatusMeta(status) {
  const key = String(status || 'NOT_STARTED').trim().toUpperCase();
  return ROADMAP_STATUS_META[key] || ROADMAP_STATUS_META.NOT_STARTED;
}

export function getDifficultyStageMeta(difficultyStage) {
  const key = String(difficultyStage || 'BEGINNER').trim().toUpperCase();
  return DIFFICULTY_STAGE_META[key] || DIFFICULTY_STAGE_META.BEGINNER;
}
