import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  findRecommendedStep,
  formatRoadmapPercentage,
  getDifficultyStageMeta,
  getRoadmapStatusMeta,
  getUnmetPrerequisites,
  normalizeRoadmapPayload,
  normalizeRoadmapSummary
} from '../src/utils/roadmap.js';
import {
  completeRoadmapStep,
  getStudentRoadmap,
  getStudentRoadmapProgress,
  resetRoadmapProgress,
  uncompleteRoadmapStep
} from '../src/services/api.js';
import { createRequestCache } from '../src/utils/requestCache.js';

describe('DSA Learning Roadmap Utilities & API Helpers', () => {
  const samplePayload = {
    summary: {
      totalSteps: 12,
      completedSteps: 1,
      inProgressSteps: 1,
      remainingSteps: 11,
      lockedSteps: 9,
      completionPercentage: 8.33,
      completedStepIds: [1],
      nextRecommendedStepId: 2
    },
    stages: [
      {
        stageOrder: 1,
        title: 'Stage 1: Foundations',
        completedCount: 1,
        totalCount: 2,
        steps: [
          {
            id: 1,
            topic: 'Fundamentals',
            title: 'Input, Output & Control Flow',
            status: 'COMPLETED',
            completed: true,
            prerequisites: []
          },
          {
            id: 2,
            topic: 'Mathematics',
            title: 'Math & Number Sense',
            status: 'IN_PROGRESS',
            completed: false,
            prerequisites: [
              { id: 1, topic: 'Fundamentals', completed: true }
            ]
          }
        ]
      },
      {
        stageOrder: 2,
        title: 'Stage 2: Core Data Structures',
        completedCount: 0,
        totalCount: 1,
        steps: [
          {
            id: 3,
            topic: 'Arrays',
            title: 'Arrays & Subarray Patterns',
            status: 'LOCKED',
            completed: false,
            prerequisites: [
              { id: 2, topic: 'Mathematics', completed: false }
            ]
          }
        ]
      }
    ]
  };

  it('normalizes missing or empty roadmap payloads to zero-progress defaults', () => {
    assert.deepEqual(normalizeRoadmapSummary(null), {
      totalSteps: 0,
      completedSteps: 0,
      inProgressSteps: 0,
      remainingSteps: 0,
      lockedSteps: 0,
      completionPercentage: 0,
      completedStepIds: [],
      nextRecommendedStepId: null
    });
    assert.deepEqual(normalizeRoadmapPayload(undefined).stages, []);
  });

  it('normalizes valid roadmap payload and formats percentages cleanly', () => {
    const normalized = normalizeRoadmapPayload(samplePayload);
    assert.equal(normalized.summary.totalSteps, 12);
    assert.equal(normalized.summary.completionPercentage, 8.3);
    assert.equal(normalized.stages.length, 2);
    assert.equal(formatRoadmapPercentage(-5), 0);
    assert.equal(formatRoadmapPercentage(125), 100);
    assert.equal(formatRoadmapPercentage(33.34), 33.3);
  });

  it('identifies unmet prerequisites and finds the recommended next step', () => {
    const normalized = normalizeRoadmapPayload(samplePayload);
    assert.equal(getUnmetPrerequisites(normalized.stages[0].steps[1]).length, 0);
    assert.deepEqual(
      getUnmetPrerequisites(normalized.stages[1].steps[0]).map((p) => p.topic),
      ['Mathematics']
    );

    const rec = findRecommendedStep(normalized.stages, 2);
    assert.equal(rec?.topic, 'Mathematics');
    assert.equal(findRecommendedStep(normalized.stages, 999), null);
  });

  it('maps roadmap statuses and difficulty stages with safe fallbacks', () => {
    assert.equal(getRoadmapStatusMeta('COMPLETED').label, 'Completed');
    assert.equal(getRoadmapStatusMeta('LOCKED').label, 'Locked');
    assert.equal(getRoadmapStatusMeta('IN_PROGRESS').label, 'In Progress');
    assert.equal(getRoadmapStatusMeta('UNKNOWN').label, 'Not Started');

    assert.equal(getDifficultyStageMeta('BEGINNER').label, 'Beginner');
    assert.equal(getDifficultyStageMeta('INTERMEDIATE').label, 'Intermediate');
    assert.equal(getDifficultyStageMeta('ADVANCED').label, 'Advanced');
  });

  it('dispatches exact REST endpoints via authFetch', async () => {
    const calls = [];
    const authFetch = async (endpoint, options) => {
      calls.push({ endpoint, method: options?.method });
      return {};
    };

    await getStudentRoadmap(authFetch);
    await getStudentRoadmapProgress(authFetch);
    await completeRoadmapStep(authFetch, 2);
    await uncompleteRoadmapStep(authFetch, 2);
    await resetRoadmapProgress(authFetch);

    assert.deepEqual(calls, [
      { endpoint: '/api/student/roadmap', method: 'GET' },
      { endpoint: '/api/student/roadmap/progress', method: 'GET' },
      { endpoint: '/api/student/roadmap/steps/2/complete', method: 'POST' },
      { endpoint: '/api/student/roadmap/steps/2/complete', method: 'DELETE' },
      { endpoint: '/api/student/roadmap/progress', method: 'DELETE' }
    ]);
  });

  it('isolates cached roadmap state strictly per sessionKey and clears on logout', async () => {
    const cache = createRequestCache();
    let calls = 0;

    await cache.getOrFetch('1:1', 'roadmap', async () => {
      calls += 1;
      return samplePayload;
    });
    await cache.getOrFetch('1:1', 'roadmap', async () => {
      calls += 1;
      return null;
    });
    assert.equal(calls, 1);

    cache.clearAll();
    const bobData = await cache.getOrFetch('2:2', 'roadmap', async () => {
      calls += 1;
      return { summary: { completedSteps: 0 }, stages: [] };
    });
    assert.equal(calls, 2);
    assert.equal(bobData.summary.completedSteps, 0);
  });
});
