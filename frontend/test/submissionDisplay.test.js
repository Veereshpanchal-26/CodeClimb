import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { getProblemSamples, runProblemSamples } from '../src/services/api.js';
import {
  VERDICT_LABELS,
  filterSubmissionsByProblemId,
  formatMemoryUsage,
  formatVerdict,
  getPassProgress,
  getRunOutputComparison,
  getSampleStatusMeta,
  getSubmissionDiagnosticsView,
  getSubmissionProblemBadges,
  getVerdictGuidance,
  getVerdictTone,
  getWorkspaceStatusTone,
  normalizeOutput,
  normalizeSampleInput,
  resolveDisplayedSamples,
  sortSampleTestCases,
  summarizeSampleRun
} from '../src/utils/submissionDisplay.js';

describe('Submission Display & Evaluation Helpers', () => {
  it('formats every supported verdict status label accurately', () => {
    const expected = {
      ACCEPTED: 'Accepted',
      WRONG_ANSWER: 'Wrong Answer',
      COMPILATION_ERROR: 'Compilation Error',
      RUNTIME_ERROR: 'Runtime Error',
      TIME_LIMIT_EXCEEDED: 'Time Limit Exceeded',
      MEMORY_LIMIT_EXCEEDED: 'Memory Limit Exceeded',
      PENDING: 'Pending',
      RUNNING: 'Running',
      SERVER_ERROR: 'Server Error',
      SERVER_BUSY: 'Server Busy',
      MISSING_TOOLCHAIN: 'Missing Toolchain'
    };

    assert.deepEqual(VERDICT_LABELS, expected);
    for (const [status, label] of Object.entries(expected)) {
      assert.equal(formatVerdict(status), label);
      assert.equal(formatVerdict(status.toLowerCase()), label);
    }

    assert.equal(formatVerdict('CUSTOM_STATUS'), 'CUSTOM STATUS');
    assert.equal(formatVerdict(null), 'Unknown');
    assert.equal(formatVerdict(''), 'Unknown');
  });

  it('maps verdict tones consistently for history and workspace pills', () => {
    assert.equal(getVerdictTone('ACCEPTED'), 'accepted');
    assert.equal(getVerdictTone('WRONG_ANSWER'), 'error');
    assert.equal(getVerdictTone('COMPILATION_ERROR'), 'error');
    assert.equal(getVerdictTone('RUNTIME_ERROR'), 'error');
    assert.equal(getVerdictTone('MEMORY_LIMIT_EXCEEDED'), 'error');
    assert.equal(getVerdictTone('SERVER_ERROR'), 'error');
    assert.equal(getVerdictTone('MISSING_TOOLCHAIN'), 'error');
    assert.equal(getVerdictTone('TIME_LIMIT_EXCEEDED'), 'warning');
    assert.equal(getVerdictTone('SERVER_BUSY'), 'warning');
    assert.equal(getVerdictTone('PENDING'), 'active');
    assert.equal(getVerdictTone('RUNNING'), 'active');
    assert.equal(getVerdictTone('SOMETHING_ELSE'), 'neutral');

    assert.equal(getWorkspaceStatusTone('ACCEPTED'), 'success');
    assert.equal(getWorkspaceStatusTone('COMPILATION_ERROR'), 'compile_error');
    assert.equal(getWorkspaceStatusTone('TIME_LIMIT_EXCEEDED'), 'time_limit_exceeded');
    assert.equal(getWorkspaceStatusTone('SERVER_BUSY'), 'server_busy');
    assert.equal(getWorkspaceStatusTone('PENDING'), 'server_busy');
    assert.equal(getWorkspaceStatusTone('RUNNING'), 'server_busy');
    assert.equal(getWorkspaceStatusTone('MISSING_TOOLCHAIN'), 'toolchain_missing');
    assert.equal(getWorkspaceStatusTone('MEMORY_LIMIT_EXCEEDED'), 'runtime_error');
    assert.equal(getWorkspaceStatusTone('SERVER_ERROR'), 'internal_error');
  });

  it('provides safe actionable guidance for failed and error verdicts without leaking test data', () => {
    assert.equal(getVerdictGuidance('ACCEPTED'), null);
    assert.equal(getVerdictGuidance(null), null);
    assert.match(getVerdictGuidance('COMPILATION_ERROR'), /Run Code/i);
    assert.match(getVerdictGuidance('RUNTIME_ERROR'), /Run Code/i);
    assert.match(getVerdictGuidance('WRONG_ANSWER'), /edge cases/i);
    assert.match(getVerdictGuidance('TIME_LIMIT_EXCEEDED'), /time limit/i);
    assert.match(getVerdictGuidance('MEMORY_LIMIT_EXCEEDED'), /memory/i);
    assert.match(getVerdictGuidance('SERVER_BUSY'), /busy/i);
    assert.match(getVerdictGuidance('SERVER_ERROR'), /not marked wrong/i);
    assert.match(getVerdictGuidance('MISSING_TOOLCHAIN'), /unavailable/i);
    assert.ok(getVerdictGuidance('PENDING'));
    assert.ok(getVerdictGuidance('RUNNING'));
  });

  it('formats memory usage in KB and MB with safe edge-case handling', () => {
    assert.equal(formatMemoryUsage(null), 'N/A');
    assert.equal(formatMemoryUsage(undefined), 'N/A');
    assert.equal(formatMemoryUsage(''), 'N/A');
    assert.equal(formatMemoryUsage(-5), 'N/A');
    assert.equal(formatMemoryUsage(0), '0 KB');
    assert.equal(formatMemoryUsage(512), '512 KB');
    assert.equal(formatMemoryUsage(1023), '1023 KB');
    assert.equal(formatMemoryUsage(1024), '1 MB');
    assert.equal(formatMemoryUsage(1536), '1.5 MB');
    assert.equal(formatMemoryUsage(246268), '240.5 MB');
    assert.equal(formatMemoryUsage(2048), '2 MB');
  });

  it('computes safe clamped pass progress', () => {
    assert.deepEqual(getPassProgress(0, 0), { passed: 0, total: 0, percent: 0 });
    assert.deepEqual(getPassProgress(3, 5), { passed: 3, total: 5, percent: 60 });
    assert.deepEqual(getPassProgress(5, 5), { passed: 5, total: 5, percent: 100 });
    assert.deepEqual(getPassProgress(7, 5), { passed: 5, total: 5, percent: 100 });
    assert.deepEqual(getPassProgress(-2, 5), { passed: 0, total: 5, percent: 0 });
  });

  it('normalizes placeholder sample inputs like Hello World to empty string for Use sample input', () => {
    assert.equal(normalizeSampleInput('No input'), '');
    assert.equal(normalizeSampleInput('  no input  '), '');
    assert.equal(normalizeSampleInput('  NONE  '), '');
    assert.equal(normalizeSampleInput('N/A'), '');
    assert.equal(normalizeSampleInput(''), '');
    assert.equal(normalizeSampleInput(null), '');
    assert.equal(normalizeSampleInput(undefined), '');
    assert.equal(normalizeSampleInput('3 5'), '3 5');
    assert.equal(normalizeSampleInput('4\n2 7 11 15\n9'), '4\n2 7 11 15\n9');
  });

  it('compares Hello World empty-stdin Run Code output against sample output accurately', () => {
    const helloProblem = { sampleInput: 'No input', sampleOutput: 'Hello World' };

    const matched = getRunOutputComparison(
      { status: 'SUCCESS', input: '', stdout: 'Hello World\n' },
      helloProblem
    );
    assert.equal(matched.isSampleInput, true);
    assert.equal(matched.showSampleOutput, true);
    assert.equal(matched.label, 'Output Matched');
    assert.equal(matched.tone, 'matched');

    const mismatched = getRunOutputComparison(
      { status: 'SUCCESS', input: '', stdout: 'Hi World\n' },
      helloProblem
    );
    assert.equal(mismatched.label, 'Output Mismatch');
    assert.equal(mismatched.tone, 'mismatched');
  });

  it('does not misleadingly compare custom stdin output against the sample output', () => {
    const twoSumProblem = { sampleInput: '4\n2 7 11 15\n9', sampleOutput: '0 1' };

    const custom = getRunOutputComparison(
      { status: 'SUCCESS', input: '3\n3 2 4\n6', stdout: '1 2\n' },
      twoSumProblem
    );
    assert.equal(custom.isSampleInput, false);
    assert.equal(custom.showSampleOutput, false);
    assert.equal(custom.label, 'Custom Input Run');
    assert.equal(custom.tone, 'unavailable');

    const crlfSample = getRunOutputComparison(
      { status: 'SUCCESS', input: '4\r\n2 7 11 15\r\n9', stdout: '0 1  \r\n\r\n' },
      twoSumProblem
    );
    assert.equal(crlfSample.isSampleInput, true);
    assert.equal(crlfSample.showSampleOutput, true);
    assert.equal(crlfSample.label, 'Output Matched');
    assert.equal(normalizeOutput('0 1  \r\n\r\n'), '0 1');
  });

  it('extracts difficulty and topic badges safely across valid and missing values', () => {
    assert.deepEqual(
      getSubmissionProblemBadges({ difficulty: 'Medium', topic: 'Hashing' }),
      { difficultyLabel: 'Medium', difficultyTone: 'medium', topicLabel: 'Hashing' }
    );
    assert.deepEqual(
      getSubmissionProblemBadges({ difficulty: '  EASY  ', topic: '  Arrays  ' }),
      { difficultyLabel: 'Easy', difficultyTone: 'easy', topicLabel: 'Arrays' }
    );
    assert.deepEqual(
      getSubmissionProblemBadges({ difficulty: 'hard', topic: 'Dynamic Programming' }),
      { difficultyLabel: 'Hard', difficultyTone: 'hard', topicLabel: 'Dynamic Programming' }
    );
    assert.deepEqual(
      getSubmissionProblemBadges({ difficulty: null, topic: '   ' }),
      { difficultyLabel: null, difficultyTone: null, topicLabel: null }
    );
    assert.deepEqual(
      getSubmissionProblemBadges({ difficulty: 'EXPERT', topic: '' }),
      { difficultyLabel: null, difficultyTone: null, topicLabel: null }
    );
    assert.deepEqual(
      getSubmissionProblemBadges(null),
      { difficultyLabel: null, difficultyTone: null, topicLabel: null }
    );
  });

  it('filters previous submissions strictly by problem ID and sorts newest-first with ID tie-break', () => {
    const sample = [
      { id: 10, problemId: 11, submittedAt: '2026-12-24T10:00:00Z', status: 'WRONG_ANSWER' },
      { id: 12, problemId: 13, submittedAt: '2026-12-24T12:00:00Z', status: 'ACCEPTED' },
      { id: 15, problemId: '11', submittedAt: '2026-12-24T10:00:00Z', status: 'ACCEPTED' },
      { id: 18, problemId: 11, submittedAt: '2026-12-24T11:30:00Z', status: 'TIME_LIMIT_EXCEEDED' },
      { id: 19, problemId: 111, submittedAt: '2026-12-24T12:30:00Z', status: 'ACCEPTED' },
      null
    ];

    const filtered = filterSubmissionsByProblemId(sample, '11');
    assert.deepEqual(
      filtered.map((item) => item.id),
      [18, 15, 10]
    );
    assert.deepEqual(filterSubmissionsByProblemId(sample, 13).map((item) => item.id), [12]);
    assert.deepEqual(filterSubmissionsByProblemId(sample, 99), []);
    assert.deepEqual(filterSubmissionsByProblemId(sample, 'abc'), []);
    assert.deepEqual(filterSubmissionsByProblemId(sample, 0), []);
    assert.deepEqual(filterSubmissionsByProblemId(null, 11), []);
  });

  it('calls GET /api/problems/{id}/samples and POST /api/problems/{id}/run-samples via authFetch only', async () => {
    const calls = [];
    const fakeAuthFetch = async (endpoint, options) => {
      calls.push({ endpoint, options });
      return endpoint.endsWith('/run-samples') ? { overallStatus: 'PASSED' } : [];
    };

    await getProblemSamples(fakeAuthFetch, 11);
    await runProblemSamples(fakeAuthFetch, 11, {
      language: 'java',
      sourceCode: 'class Solution {}'
    });

    assert.equal(calls.length, 2);
    assert.equal(calls[0].endpoint, '/api/problems/11/samples');
    assert.equal(calls[0].options.method, 'GET');
    assert.equal(calls[1].endpoint, '/api/problems/11/run-samples');
    assert.equal(calls[1].options.method, 'POST');
    assert.deepEqual(JSON.parse(calls[1].options.body), {
      language: 'java',
      sourceCode: 'class Solution {}'
    });
    assert.equal(calls.some((c) => c.endpoint === '/api/submissions'), false);
    assert.equal(calls.some((c) => c.endpoint === '/api/execute'), false);
  });

  it('sorts visible samples by sortOrder/id, excludes hidden entries, and falls back to statement sample', () => {
    const unsorted = [
      { id: 22, sortOrder: 2, inputData: '3\n3 2 4\n6', expectedOutput: '1 2' },
      { id: 99, sortOrder: 1, inputData: 'secret', expectedOutput: 'secret', hidden: true },
      { id: 20, sortOrder: 1, inputData: '4\n2 7 11 15\n9', expectedOutput: '0 1' },
      { id: 19, sortOrder: 1, inputData: '2\n3 3\n6', expectedOutput: '0 1' }
    ];

    const sorted = sortSampleTestCases(unsorted);
    assert.deepEqual(sorted.map((item) => item.id), [19, 20, 22]);

    const fromApi = resolveDisplayedSamples(unsorted, 'success', {
      sampleInput: 'fallback',
      sampleOutput: 'fallback-out'
    });
    assert.equal(fromApi.source, 'api');
    assert.equal(fromApi.samples.length, 3);

    const fromEmpty = resolveDisplayedSamples([], 'success', {
      sampleInput: 'No input',
      sampleOutput: 'Hello World'
    });
    assert.equal(fromEmpty.source, 'fallback');
    assert.equal(fromEmpty.samples.length, 1);
    assert.equal(normalizeSampleInput(fromEmpty.samples[0].inputData), '');

    const fromError = resolveDisplayedSamples([], 'error', {
      sampleInput: '3 5',
      sampleOutput: '8'
    });
    assert.equal(fromError.source, 'fallback');
    assert.equal(normalizeSampleInput(fromError.samples[0].inputData), '3 5');

    assert.equal(resolveDisplayedSamples([], 'success', {}).source, 'empty');
  });

  it('summarizes sample execution results including short-circuited skipped cases accurately', () => {
    const passed = summarizeSampleRun({
      overallStatus: 'PASSED',
      passedCount: 2,
      totalCount: 2,
      evaluatedCount: 2,
      cases: [
        { caseNumber: 1, sortOrder: 1, status: 'PASSED', passed: true, inputData: '1', expectedOutput: '1', actualOutput: '1', executionTimeMs: 40, memoryKb: 512 },
        { caseNumber: 2, sortOrder: 2, status: 'PASSED', passed: true, inputData: '2', expectedOutput: '2', actualOutput: '2', executionTimeMs: 55, memoryKb: 640 }
      ]
    });
    assert.equal(passed.overallStatus, 'PASSED');
    assert.equal(passed.passedCount, 2);
    assert.equal(passed.skippedCount, 0);
    assert.deepEqual(passed.skippedCaseNumbers, []);

    const compileErr = summarizeSampleRun({
      overallStatus: 'COMPILE_ERROR',
      passedCount: 0,
      totalCount: 2,
      evaluatedCount: 1,
      compileOutput: 'error: missing semicolon',
      diagnosticMessage: 'Compilation failed.',
      cases: [
        { caseNumber: 1, sortOrder: 1, status: 'COMPILE_ERROR', passed: false, inputData: '1', expectedOutput: '1' }
      ]
    });
    assert.equal(compileErr.compileOutput, 'error: missing semicolon');
    assert.equal(compileErr.skippedCount, 1);
    assert.deepEqual(compileErr.skippedCaseNumbers, [2]);
    assert.equal(getSampleStatusMeta('SKIPPED').label, 'Skipped');

    const busy = summarizeSampleRun({
      overallStatus: 'SERVER_BUSY',
      passedCount: 0,
      totalCount: 2,
      evaluatedCount: 1,
      diagnosticMessage: 'Service busy.',
      cases: [
        { caseNumber: 1, sortOrder: 1, status: 'SERVER_BUSY', passed: false, inputData: '1', expectedOutput: '1', stderr: 'raw provider detail' }
      ]
    });
    assert.equal(busy.cases[0].stderr, null);
    assert.equal(busy.diagnosticMessage, 'Service busy.');
    assert.deepEqual(busy.skippedCaseNumbers, [2]);

    const runtime = summarizeSampleRun({
      overallStatus: 'RUNTIME_ERROR',
      passedCount: 1,
      totalCount: 2,
      evaluatedCount: 2,
      cases: [
        { caseNumber: 1, sortOrder: 1, status: 'RUNTIME_ERROR', passed: false, inputData: '0', expectedOutput: '1', stderr: 'ArithmeticException' },
        { caseNumber: 2, sortOrder: 2, status: 'PASSED', passed: true, inputData: '1', expectedOutput: '1', actualOutput: '1' }
      ]
    });
    assert.equal(runtime.cases[0].stderr, 'ArithmeticException');
    assert.equal(runtime.cases[1].passed, true);
  });

  it('builds safe submit diagnostics without ever exposing hidden input, output, or stderr', () => {
    // Historical submission with all diagnostic fields missing/null.
    const legacy = getSubmissionDiagnosticsView({
      id: 1,
      status: 'WRONG_ANSWER',
      totalTestCases: 5,
      passedTestCases: 2
    });
    assert.equal(legacy.hasAnyDiagnostics, false);
    assert.equal(legacy.failureLabel, null);
    assert.equal(legacy.visibleMismatch, null);
    assert.equal(legacy.stderr, null);

    // Compilation error.
    const compile = getSubmissionDiagnosticsView({
      status: 'COMPILATION_ERROR',
      compileOutput: 'Solution.java:4: error: expected ;',
      diagnosticMessage: 'Compilation failed.'
    });
    assert.equal(compile.compileOutput, 'Solution.java:4: error: expected ;');
    assert.equal(compile.failureLabel, null);

    // Visible wrong answer.
    const visibleWa = getSubmissionDiagnosticsView({
      status: 'WRONG_ANSWER',
      totalTestCases: 5,
      passedTestCases: 0,
      failedTestCaseNumber: 1,
      failedTestCaseIsHidden: false,
      failedInput: '1 2',
      failedExpectedOutput: '3',
      failedActualOutput: '4',
      diagnosticMessage: 'Output did not match expected output on sample test case 1.'
    });
    assert.equal(visibleWa.failureLabel, 'Failed on test case 1 of 5');
    assert.equal(visibleWa.visibilityLabel, 'Sample test case');
    assert.deepEqual(visibleWa.visibleMismatch, {
      input: '1 2',
      expectedOutput: '3',
      actualOutput: '4'
    });

    // Hidden wrong answer — strictly strips any unexpected hidden fields.
    const hiddenWa = getSubmissionDiagnosticsView({
      status: 'WRONG_ANSWER',
      totalTestCases: 5,
      passedTestCases: 2,
      failedTestCaseNumber: 3,
      failedTestCaseIsHidden: true,
      failedInput: 'SHOULD_NOT_APPEAR',
      failedExpectedOutput: 'SHOULD_NOT_APPEAR',
      failedActualOutput: 'SHOULD_NOT_APPEAR',
      stderr: 'SHOULD_NOT_APPEAR',
      diagnosticMessage: 'Wrong answer on hidden test case 3.'
    });
    assert.equal(hiddenWa.failureLabel, 'Failed on test case 3 of 5');
    assert.equal(hiddenWa.visibilityLabel, 'Hidden test case');
    assert.equal(hiddenWa.isHidden, true);
    assert.equal(hiddenWa.visibleMismatch, null);
    assert.equal(hiddenWa.stderr, null);

    // Visible vs hidden runtime error.
    const visibleRe = getSubmissionDiagnosticsView({
      status: 'RUNTIME_ERROR',
      totalTestCases: 5,
      passedTestCases: 0,
      failedTestCaseNumber: 1,
      failedTestCaseIsHidden: false,
      stderr: 'ArrayIndexOutOfBoundsException'
    });
    assert.equal(visibleRe.stderr, 'ArrayIndexOutOfBoundsException');

    const hiddenRe = getSubmissionDiagnosticsView({
      status: 'RUNTIME_ERROR',
      totalTestCases: 5,
      passedTestCases: 2,
      failedTestCaseNumber: 3,
      failedTestCaseIsHidden: true,
      stderr: 'SECRET_STDIN_ECHO'
    });
    assert.equal(hiddenRe.stderr, null);
  });
});
