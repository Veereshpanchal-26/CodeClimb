/**
 * Shared display, formatting, guidance, and sample-comparison utilities
 * for student submissions and code execution across CodeClimb.
 *
 * Centralizes verdict metadata without modifying backend verdict values
 * or exposing any hidden test-case information.
 */

export const VERDICT_LABELS = {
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

export const PRIMARY_VERDICT_OPTIONS = [
  'ACCEPTED',
  'WRONG_ANSWER',
  'COMPILATION_ERROR',
  'RUNTIME_ERROR',
  'TIME_LIMIT_EXCEEDED'
];

export const VERDICT_GUIDANCE = {
  WRONG_ANSWER: 'Check edge cases, output formatting, and integer bounds, then test with Run Code.',
  COMPILATION_ERROR: 'Use Run Code to view the compiler error output and line number.',
  RUNTIME_ERROR: 'Use Run Code to inspect standard error for exceptions, out-of-bounds access, or bad input parsing.',
  TIME_LIMIT_EXCEEDED: 'Your solution exceeded the execution time limit. Consider a faster algorithm or more efficient I/O.',
  MEMORY_LIMIT_EXCEEDED: 'Your solution used more memory than allowed. Reduce extra allocations or large data structures.',
  SERVER_BUSY: 'The hosted execution service is temporarily busy. Wait a moment and submit again.',
  SERVER_ERROR: 'A temporary execution service error occurred. Your solution was not marked wrong — please try again.',
  MISSING_TOOLCHAIN: 'The runtime for this language is temporarily unavailable. Try again later or use another language.',
  PENDING: 'Your submission is queued for evaluation.',
  RUNNING: 'Your submission is currently being evaluated against the problem test cases.'
};

export const SAMPLE_INPUT_PLACEHOLDERS = new Set([
  '', 'no input', 'none', 'n/a', 'na', '-', '—', 'not provided', 'empty'
]);

function normalizeStatusKey(status) {
  if (typeof status !== 'string') return '';
  return status.trim().toUpperCase();
}

/**
 * Formats a backend submission status enum into a readable label.
 */
export function formatVerdict(status) {
  const key = normalizeStatusKey(status);
  if (!key) return 'Unknown';
  return VERDICT_LABELS[key] || key.replace(/_/g, ' ');
}

/**
 * Returns the semantic tone used by SubmissionHistory verdict pills.
 */
export function getVerdictTone(status) {
  const key = normalizeStatusKey(status);
  switch (key) {
    case 'ACCEPTED':
      return 'accepted';
    case 'WRONG_ANSWER':
    case 'COMPILATION_ERROR':
    case 'RUNTIME_ERROR':
    case 'MEMORY_LIMIT_EXCEEDED':
    case 'SERVER_ERROR':
    case 'MISSING_TOOLCHAIN':
      return 'error';
    case 'TIME_LIMIT_EXCEEDED':
    case 'SERVER_BUSY':
      return 'warning';
    case 'PENDING':
    case 'RUNNING':
      return 'active';
    default:
      return 'neutral';
  }
}

/**
 * Maps a submission status to the existing CodingWorkspace run-status pill modifier.
 */
export function getWorkspaceStatusTone(status) {
  const key = normalizeStatusKey(status);
  switch (key) {
    case 'ACCEPTED':
      return 'success';
    case 'WRONG_ANSWER':
    case 'RUNTIME_ERROR':
    case 'MEMORY_LIMIT_EXCEEDED':
      return 'runtime_error';
    case 'COMPILATION_ERROR':
      return 'compile_error';
    case 'TIME_LIMIT_EXCEEDED':
      return 'time_limit_exceeded';
    case 'SERVER_BUSY':
    case 'PENDING':
    case 'RUNNING':
      return 'server_busy';
    case 'MISSING_TOOLCHAIN':
      return 'toolchain_missing';
    case 'SERVER_ERROR':
    default:
      return 'internal_error';
  }
}

/**
 * Returns safe, actionable user-facing guidance for non-accepted verdicts.
 * Never reveals hidden test-case inputs, expected outputs, or internal errors.
 */
export function getVerdictGuidance(status) {
  const key = normalizeStatusKey(status);
  if (!key || key === 'ACCEPTED') return null;
  return VERDICT_GUIDANCE[key] || null;
}

/**
 * Formats memory usage consistently across Dashboard, Submission History, and Workspace.
 * Values under 1024 KB render in KB; 1024 KB and above render in MB (up to 1 decimal).
 */
export function formatMemoryUsage(memoryKb) {
  if (memoryKb === null || memoryKb === undefined || memoryKb === '') return 'N/A';
  const value = Number(memoryKb);
  if (!Number.isFinite(value) || value < 0) return 'N/A';
  if (value < 1024) {
    return `${Math.round(value)} KB`;
  }
  const mb = value / 1024;
  const rounded = Math.round(mb * 10) / 10;
  return `${Number.isInteger(rounded) ? rounded : rounded.toFixed(1)} MB`;
}

/**
 * Computes safe clamped pass progress for a submission's test-case counts.
 */
export function getPassProgress(passedTestCases, totalTestCases) {
  const total = Math.max(0, Number.isFinite(Number(totalTestCases)) ? Math.floor(Number(totalTestCases)) : 0);
  const rawPassed = Math.max(0, Number.isFinite(Number(passedTestCases)) ? Math.floor(Number(passedTestCases)) : 0);
  const passed = total > 0 ? Math.min(rawPassed, total) : rawPassed;
  const percent = total > 0 ? Math.round((passed / total) * 100) : 0;
  return { passed, total, percent };
}

/**
 * Normalizes line endings in stdin strings so CRLF/LF differences never break sample matching.
 */
function normalizeLineEndings(value) {
  return String(value ?? '').replace(/\r\n?/g, '\n');
}

/**
 * Converts placeholder sample inputs (such as "No input") into empty stdin ("").
 */
export function normalizeSampleInput(sampleInput) {
  const text = typeof sampleInput === 'string' ? sampleInput : '';
  if (SAMPLE_INPUT_PLACEHOLDERS.has(text.trim().toLowerCase())) {
    return '';
  }
  return text;
}

/**
 * Normalizes stdout/expected output identically to backend SubmissionService.normalizeOutput().
 */
export function normalizeOutput(output) {
  return normalizeLineEndings(output)
    .split('\n')
    .map((line) => line.replace(/[ \t]+$/, ''))
    .join('\n')
    .replace(/\n+$/, '');
}

/**
 * Compares Run Code execution output against the problem's visible sample output ONLY
 * when the executed stdin matches the normalized sample input (so custom stdin runs
 * are never misleadingly judged against the sample output).
 */
export function getRunOutputComparison(execution, problem) {
  const hasSampleInputField = typeof problem?.sampleInput === 'string';
  const expectedSampleOutput = typeof problem?.sampleOutput === 'string' && problem.sampleOutput.trim()
    ? problem.sampleOutput
    : '';
  const hasSampleOutput = expectedSampleOutput.length > 0;

  const normalizedRunInput = normalizeLineEndings(execution?.input);
  const normalizedProblemSampleInput = hasSampleInputField
    ? normalizeLineEndings(normalizeSampleInput(problem.sampleInput))
    : null;

  const isSampleInput = normalizedProblemSampleInput !== null
    && normalizedRunInput === normalizedProblemSampleInput;

  if (!isSampleInput) {
    return {
      isSampleInput: false,
      showSampleOutput: false,
      label: 'Custom Input Run',
      tone: 'unavailable'
    };
  }

  if (execution?.status !== 'SUCCESS' || !hasSampleOutput) {
    return {
      isSampleInput: true,
      showSampleOutput: hasSampleOutput,
      label: 'Comparison Unavailable',
      tone: 'unavailable'
    };
  }

  const matches = normalizeOutput(execution.stdout) === normalizeOutput(expectedSampleOutput);
  return {
    isSampleInput: true,
    showSampleOutput: true,
    label: matches ? 'Output Matched' : 'Output Mismatch',
    tone: matches ? 'matched' : 'mismatched'
  };
}

const DIFFICULTY_DISPLAY = {
  EASY: { label: 'Easy', tone: 'easy' },
  MEDIUM: { label: 'Medium', tone: 'medium' },
  HARD: { label: 'Hard', tone: 'hard' }
};

/**
 * Safely extracts compact display metadata for a submission's problem difficulty and topic.
 * Missing, blank, or unrecognized values return null so no broken/empty badges are rendered.
 */
export function getSubmissionProblemBadges(submission) {
  const rawDifficulty = typeof submission?.difficulty === 'string'
    ? submission.difficulty.trim().toUpperCase()
    : '';
  const diffMeta = Object.prototype.hasOwnProperty.call(DIFFICULTY_DISPLAY, rawDifficulty)
    ? DIFFICULTY_DISPLAY[rawDifficulty]
    : null;

  const rawTopic = typeof submission?.topic === 'string' ? submission.topic.trim() : '';

  return {
    difficultyLabel: diffMeta ? diffMeta.label : null,
    difficultyTone: diffMeta ? diffMeta.tone : null,
    topicLabel: rawTopic || null
  };
}

/**
 * Filters a student's submission history list to the given problem ID and sorts
 * newest-first (by submittedAt timestamp, breaking ties by descending ID).
 */
export function filterSubmissionsByProblemId(submissions, problemId) {
  if (!Array.isArray(submissions)) return [];
  const targetId = Number(problemId);
  if (!Number.isInteger(targetId) || targetId <= 0) return [];

  return submissions
    .filter((item) => item && Number(item.problemId) === targetId)
    .sort((a, b) => {
      const timeA = a.submittedAt ? new Date(a.submittedAt).getTime() : 0;
      const timeB = b.submittedAt ? new Date(b.submittedAt).getTime() : 0;
      const validA = Number.isNaN(timeA) ? 0 : timeA;
      const validB = Number.isNaN(timeB) ? 0 : timeB;
      if (validA !== validB) {
        return validB - validA;
      }
      return (Number(b.id) || 0) - (Number(a.id) || 0);
    });
}

const SAMPLE_STATUS_META = {
  PASSED: { label: 'Passed', tone: 'accepted' },
  WRONG_ANSWER: { label: 'Wrong Answer', tone: 'error' },
  COMPILE_ERROR: { label: 'Compile Error', tone: 'error' },
  RUNTIME_ERROR: { label: 'Runtime Error', tone: 'error' },
  TIME_LIMIT_EXCEEDED: { label: 'Time Limit Exceeded', tone: 'warning' },
  SERVER_BUSY: { label: 'Server Busy', tone: 'warning' },
  INTERNAL_ERROR: { label: 'Server Error', tone: 'error' },
  TOOLCHAIN_MISSING: { label: 'Missing Toolchain', tone: 'error' },
  NO_SAMPLES: { label: 'No Samples', tone: 'neutral' },
  SKIPPED: { label: 'Skipped', tone: 'neutral' }
};

/**
 * Maps a sample execution status string to a display label and badge tone.
 */
export function getSampleStatusMeta(status) {
  const key = String(status || '').trim().toUpperCase();
  if (Object.prototype.hasOwnProperty.call(SAMPLE_STATUS_META, key)) {
    return SAMPLE_STATUS_META[key];
  }
  return { label: formatVerdict(key), tone: 'neutral' };
}

/**
 * Sorts visible sample test cases by sortOrder ascending, then id ascending.
 */
export function sortSampleTestCases(samples) {
  if (!Array.isArray(samples)) return [];
  return [...samples]
    .filter((item) => item && typeof item === 'object' && item.hidden !== true)
    .sort((a, b) => {
      const orderA = Number.isFinite(Number(a.sortOrder)) ? Number(a.sortOrder) : Number.MAX_SAFE_INTEGER;
      const orderB = Number.isFinite(Number(b.sortOrder)) ? Number(b.sortOrder) : Number.MAX_SAFE_INTEGER;
      if (orderA !== orderB) {
        return orderA - orderB;
      }
      return (Number(a.id) || 0) - (Number(b.id) || 0);
    });
}

/**
 * Resolves the sample cases to display in the Description tab.
 * Uses API visible samples when returned; falls back to problem.sampleInput / sampleOutput
 * when the API returns an empty list or fails.
 */
export function resolveDisplayedSamples(samples, samplesStatus, problem) {
  if (samplesStatus === 'success') {
    const sorted = sortSampleTestCases(samples);
    if (sorted.length > 0) {
      return { source: 'api', samples: sorted };
    }
  }

  const hasFallbackInput = typeof problem?.sampleInput === 'string' && problem.sampleInput.length > 0;
  const hasFallbackOutput = typeof problem?.sampleOutput === 'string' && problem.sampleOutput.length > 0;
  if (hasFallbackInput || hasFallbackOutput) {
    return {
      source: 'fallback',
      samples: [
        {
          id: 'fallback-1',
          sortOrder: 1,
          inputData: problem?.sampleInput ?? '',
          expectedOutput: problem?.sampleOutput ?? ''
        }
      ]
    };
  }

  return { source: 'empty', samples: [] };
}

/**
 * Normalizes a POST /api/problems/{id}/run-samples response into a safe UI view model,
 * computing skipped case numbers whenever execution short-circuits.
 */
export function summarizeSampleRun(result) {
  if (!result || typeof result !== 'object') {
    return null;
  }

  const overallStatus = String(result.overallStatus || 'INTERNAL_ERROR').trim().toUpperCase();
  const overallMeta = getSampleStatusMeta(overallStatus);
  const rawCases = Array.isArray(result.cases) ? result.cases : [];
  const totalCount = Math.max(0, Number.isFinite(Number(result.totalCount)) ? Number(result.totalCount) : rawCases.length);
  const evaluatedCount = Math.max(
    0,
    Math.min(
      totalCount || rawCases.length,
      Number.isFinite(Number(result.evaluatedCount)) ? Number(result.evaluatedCount) : rawCases.length
    )
  );
  const passedCount = Math.max(
    0,
    Math.min(
      evaluatedCount,
      Number.isFinite(Number(result.passedCount)) ? Number(result.passedCount) : 0
    )
  );

  const cases = rawCases.map((entry, idx) => {
    const status = String(entry?.status || 'INTERNAL_ERROR').trim().toUpperCase();
    const caseNumber = Number.isInteger(Number(entry?.caseNumber)) && Number(entry.caseNumber) > 0
      ? Number(entry.caseNumber)
      : idx + 1;
    const allowStderr = status === 'RUNTIME_ERROR' || status === 'TIME_LIMIT_EXCEEDED';

    return {
      caseNumber,
      sortOrder: entry?.sortOrder ?? caseNumber,
      status,
      meta: getSampleStatusMeta(status),
      passed: Boolean(entry?.passed) && status === 'PASSED',
      inputData: typeof entry?.inputData === 'string' ? entry.inputData : '',
      expectedOutput: typeof entry?.expectedOutput === 'string' ? entry.expectedOutput : '',
      actualOutput: typeof entry?.actualOutput === 'string' ? entry.actualOutput : null,
      executionTimeMs: entry?.executionTimeMs != null ? Number(entry.executionTimeMs) : null,
      memoryKb: entry?.memoryKb != null ? Number(entry.memoryKb) : null,
      stderr: allowStderr && typeof entry?.stderr === 'string' && entry.stderr.length > 0
        ? entry.stderr
        : null
    };
  });

  const evaluatedNumbers = new Set(cases.map((item) => item.caseNumber));
  const skippedCaseNumbers = [];
  if (totalCount > evaluatedCount) {
    for (let num = 1; num <= totalCount; num += 1) {
      if (!evaluatedNumbers.has(num)) {
        skippedCaseNumbers.push(num);
      }
    }
  }

  return {
    overallStatus,
    overallMeta,
    passedCount,
    totalCount,
    evaluatedCount,
    skippedCount: skippedCaseNumbers.length,
    skippedCaseNumbers,
    compileOutput: overallStatus === 'COMPILE_ERROR' && typeof result.compileOutput === 'string' && result.compileOutput.length > 0
      ? result.compileOutput
      : null,
    diagnosticMessage: typeof result.diagnosticMessage === 'string' && result.diagnosticMessage.trim()
      ? result.diagnosticMessage.trim()
      : null,
    cases
  };
}

/**
 * Builds safe submission failure diagnostics for the Submission console.
 * Strictly guards hidden test cases so hidden input, expected output, actual output,
 * and stderr are NEVER surfaced even if unexpectedly present.
 */
export function getSubmissionDiagnosticsView(submission) {
  if (!submission || typeof submission !== 'object') {
    return null;
  }

  const status = String(submission.status || '').trim().toUpperCase();
  const failedNumberRaw = Number(submission.failedTestCaseNumber);
  const failedTestCaseNumber = Number.isInteger(failedNumberRaw) && failedNumberRaw > 0
    ? failedNumberRaw
    : null;
  const totalRaw = Number(submission.totalTestCases);
  const totalTestCases = Number.isInteger(totalRaw) && totalRaw > 0 ? totalRaw : null;
  const isHidden = submission.failedTestCaseIsHidden === true;
  const isExplicitlyVisible = submission.failedTestCaseIsHidden === false;

  const failureLabel = failedTestCaseNumber != null
    ? (totalTestCases != null
      ? `Failed on test case ${failedTestCaseNumber} of ${totalTestCases}`
      : `Failed on test case ${failedTestCaseNumber}`)
    : null;

  const compileOutput = status === 'COMPILATION_ERROR'
    && typeof submission.compileOutput === 'string'
    && submission.compileOutput.length > 0
    ? submission.compileOutput
    : null;

  const stderr = status === 'RUNTIME_ERROR'
    && isExplicitlyVisible
    && !isHidden
    && typeof submission.stderr === 'string'
    && submission.stderr.length > 0
    ? submission.stderr
    : null;

  const hasVisibleMismatch = status === 'WRONG_ANSWER'
    && isExplicitlyVisible
    && !isHidden
    && (
      typeof submission.failedInput === 'string'
      || typeof submission.failedExpectedOutput === 'string'
      || typeof submission.failedActualOutput === 'string'
    );

  const visibleMismatch = hasVisibleMismatch
    ? {
        input: typeof submission.failedInput === 'string' ? submission.failedInput : '',
        expectedOutput: typeof submission.failedExpectedOutput === 'string' ? submission.failedExpectedOutput : '',
        actualOutput: typeof submission.failedActualOutput === 'string' ? submission.failedActualOutput : ''
      }
    : null;

  const diagnosticMessage = typeof submission.diagnosticMessage === 'string' && submission.diagnosticMessage.trim()
    ? submission.diagnosticMessage.trim()
    : null;

  return {
    failureLabel,
    failedTestCaseNumber,
    isHidden,
    visibilityLabel: submission.failedTestCaseIsHidden === true
      ? 'Hidden test case'
      : (submission.failedTestCaseIsHidden === false ? 'Sample test case' : null),
    compileOutput,
    stderr,
    visibleMismatch,
    diagnosticMessage,
    hasAnyDiagnostics: Boolean(
      failureLabel || compileOutput || stderr || visibleMismatch || diagnosticMessage
    )
  };
}
