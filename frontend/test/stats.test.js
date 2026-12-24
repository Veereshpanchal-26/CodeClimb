import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { getStudentDashboardStats } from '../src/services/api.js';

describe('Dashboard Statistics API & Formatting Utilities', () => {
  describe('getStudentDashboardStats()', () => {
    it('dispatches GET /api/student/dashboard-stats using authFetch wrapper', async () => {
      let calledUrl = null;
      let calledOptions = null;

      const mockAuthFetch = async (url, options) => {
        calledUrl = url;
        calledOptions = options;
        return {
          totalProblems: 5,
          distinctProblemsSolved: 2,
          totalSubmissions: 3,
          acceptedSubmissions: 2,
          wrongAnswerSubmissions: 1,
          otherErrorSubmissions: 0,
          successRate: 66.7,
          currentStreakDays: 2,
          difficulty: {
            easySolved: 1,
            totalEasy: 2,
            mediumSolved: 1,
            totalMedium: 2,
            hardSolved: 0,
            totalHard: 1
          },
          recentSubmissions: [
            {
              id: 10,
              problemId: 1,
              problemTitle: 'Two Sum',
              difficulty: 'EASY',
              language: 'JAVA',
              status: 'ACCEPTED',
              executionTimeMs: 45,
              memoryKb: 15000,
              submittedAt: '2026-11-24T10:00:00'
            }
          ]
        };
      };

      const result = await getStudentDashboardStats(mockAuthFetch);

      assert.equal(calledUrl, '/api/student/dashboard-stats');
      assert.equal(calledOptions.method, 'GET');
      assert.equal(result.totalProblems, 5);
      assert.equal(result.distinctProblemsSolved, 2);
      assert.equal(result.successRate, 66.7);
      assert.equal(result.currentStreakDays, 2);
      assert.equal(result.recentSubmissions.length, 1);
      assert.equal(result.recentSubmissions[0].problemTitle, 'Two Sum');
    });

    it('propagates 401 Unauthorized errors from authFetch', async () => {
      const mockAuthFetch = async () => {
        const err = new Error('Authentication required. Your session may have expired.');
        err.status = 401;
        throw err;
      };

      await assert.rejects(
        async () => {
          await getStudentDashboardStats(mockAuthFetch);
        },
        (err) => {
          assert.equal(err.status, 401);
          assert.match(err.message, /Authentication required/);
          return true;
        }
      );
    });
  });

  describe('Dashboard Formatting & State Logic', () => {
    function formatVerdict(status) {
      const labels = {
        ACCEPTED: 'Accepted',
        WRONG_ANSWER: 'Wrong Answer',
        COMPILATION_ERROR: 'Compilation Error',
        RUNTIME_ERROR: 'Runtime Error',
        TIME_LIMIT_EXCEEDED: 'Time Limit Exceeded',
        MEMORY_LIMIT_EXCEEDED: 'Memory Limit Exceeded',
        PENDING: 'Pending',
        RUNNING: 'Running'
      };
      return labels[status] || String(status || 'Unknown').replace(/_/g, ' ');
    }

    it('formats known verdict statuses accurately', () => {
      assert.equal(formatVerdict('ACCEPTED'), 'Accepted');
      assert.equal(formatVerdict('WRONG_ANSWER'), 'Wrong Answer');
      assert.equal(formatVerdict('COMPILATION_ERROR'), 'Compilation Error');
      assert.equal(formatVerdict('RUNTIME_ERROR'), 'Runtime Error');
      assert.equal(formatVerdict('TIME_LIMIT_EXCEEDED'), 'Time Limit Exceeded');
      assert.equal(formatVerdict('MEMORY_LIMIT_EXCEEDED'), 'Memory Limit Exceeded');
      assert.equal(formatVerdict('PENDING'), 'Pending');
      assert.equal(formatVerdict('RUNNING'), 'Running');
    });

    it('falls back gracefully on unknown verdict statuses', () => {
      assert.equal(formatVerdict('CUSTOM_STATUS'), 'CUSTOM STATUS');
      assert.equal(formatVerdict(null), 'Unknown');
      assert.equal(formatVerdict(undefined), 'Unknown');
    });

    function formatStreakNote(currentStreakDays) {
      if (currentStreakDays > 0) {
        return '🔥 Active streak! Solve problems today to keep it going.';
      }
      return 'Submit an accepted solution to start your learning streak!';
    }

    it('renders encouraging streak copy for active vs 0 streaks', () => {
      assert.match(formatStreakNote(1), /Active streak/);
      assert.match(formatStreakNote(5), /Active streak/);
      assert.match(formatStreakNote(0), /start your learning streak/);
    });

    function calculateDifficultySummary(diff) {
      if (!diff) return '0/0';
      const solved = (diff.easySolved || 0) + (diff.mediumSolved || 0) + (diff.hardSolved || 0);
      const total = (diff.totalEasy || 0) + (diff.totalMedium || 0) + (diff.totalHard || 0);
      return `${solved}/${total}`;
    }

    it('calculates total difficulty breakdown accurately', () => {
      const diff = {
        easySolved: 2,
        totalEasy: 5,
        mediumSolved: 1,
        totalMedium: 3,
        hardSolved: 0,
        totalHard: 2
      };
      assert.equal(calculateDifficultySummary(diff), '3/10');
      assert.equal(calculateDifficultySummary(null), '0/0');
    });
  });
});
