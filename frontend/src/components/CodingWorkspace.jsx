import { useEffect, useRef, useState } from 'react';
import Editor from '@monaco-editor/react';
import { useAuth } from '../context/AuthContext';

const LANGUAGES = [
  { id: 'java', name: 'Java', fileName: 'Solution.java' },
  { id: 'python', name: 'Python 3', fileName: 'solution.py' },
  { id: 'c', name: 'C', fileName: 'solution.c' },
  { id: 'cpp', name: 'C++', fileName: 'solution.cpp' },
  { id: 'javascript', name: 'JavaScript', fileName: 'solution.js' }
];

const STARTER_CODE = {
  java: `import java.util.*;

class Solution {
    public static void main(String[] args) {
        // Write your solution here
    }
}`,
  python: `def solve():
    # Write your solution here
    pass


if __name__ == "__main__":
    solve()`,
  c: `#include <stdio.h>

int main(void) {
    /* Write your solution here */
    return 0;
}`,
  cpp: `#include <iostream>
using namespace std;

int main() {
    // Write your solution here
    return 0;
}`,
  javascript: `function solve(input) {
  // Write your solution here
}

// Read input and call solve(input) when ready`
};

const MONACO_LANGUAGES = {
  java: 'java',
  python: 'python',
  c: 'c',
  cpp: 'cpp',
  javascript: 'javascript'
};

const RESIZER_SIZE = 16;

const EXECUTION_STATUS_LABELS = {
  SUCCESS: 'Success',
  COMPILE_ERROR: 'Compile error',
  RUNTIME_ERROR: 'Runtime error',
  TIME_LIMIT_EXCEEDED: 'Time limit exceeded',
  TOOLCHAIN_MISSING: 'Toolchain missing',
  SERVER_BUSY: 'Server busy',
  INTERNAL_ERROR: 'Server error'
};

const SUBMISSION_STATUS_LABELS = {
  ACCEPTED: 'Accepted',
  WRONG_ANSWER: 'Wrong answer',
  COMPILATION_ERROR: 'Compilation error',
  RUNTIME_ERROR: 'Runtime error',
  TIME_LIMIT_EXCEEDED: 'Time limit exceeded',
  SERVER_BUSY: 'Server busy',
  SERVER_ERROR: 'Server error',
  MISSING_TOOLCHAIN: 'Missing toolchain'
};

const SUBMISSION_STATUS_TONES = {
  ACCEPTED: 'success',
  WRONG_ANSWER: 'runtime_error',
  COMPILATION_ERROR: 'compile_error',
  RUNTIME_ERROR: 'runtime_error',
  TIME_LIMIT_EXCEEDED: 'time_limit_exceeded',
  SERVER_BUSY: 'server_busy',
  SERVER_ERROR: 'internal_error',
  MISSING_TOOLCHAIN: 'toolchain_missing'
};

const SAMPLE_INPUT_PLACEHOLDERS = new Set([
  '', 'no input', 'none', 'n/a', 'na', '-', '—', 'not provided', 'empty'
]);

/**
 * Derives the default stdin for a freshly loaded problem from its sample input.
 * Placeholder values such as "No input" are ignored so they are never fed to the program.
 */
function defaultStdinForProblem(problem) {
  const sampleInput = typeof problem?.sampleInput === 'string' ? problem.sampleInput : '';
  if (SAMPLE_INPUT_PLACEHOLDERS.has(sampleInput.trim().toLowerCase())) {
    return '';
  }
  return sampleInput;
}

function normalizeOutput(output) {
  return String(output ?? '')
    .replace(/\r\n?/g, '\n')
    .split('\n')
    .map((line) => line.replace(/[ \t]+$/, ''))
    .join('\n')
    .replace(/\n+$/, '');
}

function getOutputComparison(execution, problem) {
  const sampleInput = problem?.sampleInput;
  const sampleOutput = problem?.sampleOutput;
  if (
    execution?.status !== 'SUCCESS'
    || typeof sampleInput !== 'string'
    || execution.input !== sampleInput
    || typeof sampleOutput !== 'string'
    || !sampleOutput.trim()
  ) {
    return { label: 'Comparison Unavailable', tone: 'unavailable' };
  }

  const matches = normalizeOutput(execution.stdout) === normalizeOutput(sampleOutput);
  return matches
    ? { label: 'Output Matched', tone: 'matched' }
    : { label: 'Output Mismatch', tone: 'mismatched' };
}

/**
 * Constructs the scoped localStorage key for a student's problem draft.
 * Format: cc:draft:u${studentId}:p${problemId}:${language}
 */
function getDraftStorageKey(studentId, problemId, language) {
  const sId = studentId != null ? String(studentId) : 'anon';
  const pId = problemId != null ? String(problemId) : 'unknown';
  const lang = language != null ? String(language).toLowerCase() : 'java';
  return `cc:draft:u${sId}:p${pId}:${lang}`;
}

/**
 * Loads a saved code draft from localStorage.
 * Returns the exact draft string if present (even if empty), or null if no draft exists.
 */
function loadDraft(studentId, problemId, language) {
  try {
    if (typeof window === 'undefined' || !window.localStorage) {
      return null;
    }
    const key = getDraftStorageKey(studentId, problemId, language);
    const value = window.localStorage.getItem(key);
    return typeof value === 'string' ? value : null;
  } catch {
    return null;
  }
}

/**
 * Persists a code draft to localStorage.
 * Never throws on storage quota or access errors.
 */
function saveDraft(studentId, problemId, language, sourceCode) {
  try {
    if (typeof window === 'undefined' || !window.localStorage) {
      return;
    }
    const key = getDraftStorageKey(studentId, problemId, language);
    if (typeof sourceCode === 'string') {
      window.localStorage.setItem(key, sourceCode);
    }
  } catch {
    // Continue seamlessly if storage is full or restricted
  }
}

function ProblemSection({ title, children, code = false }) {
  return (
    <section className="workspace-problem-section">
      <h2>{title}</h2>
      {code
        ? <pre className="workspace-problem-code">{children || 'Not provided.'}</pre>
        : <p>{children || 'Not provided.'}</p>}
    </section>
  );
}

function ConsoleOutputBlock({ label, text, tone }) {
  return (
    <div className={`workspace-console-block ${tone}`}>
      <span className="workspace-console-block-label">{label}</span>
      <pre className="workspace-console-text">{text}</pre>
    </div>
  );
}

function CodingWorkspace({
  problemId,
  initialProblems = null,
  onNavigateDetails,
  onNavigateWorkspace,
  onNavigateProblems,
  onNavigateDashboard
}) {
  const { authFetch, user } = useAuth();
  const studentId = user?.id;
  const [fetchedProblemList, setFetchedProblemList] = useState([]);
  const problemList = Array.isArray(initialProblems) ? initialProblems : fetchedProblemList;
  const [result, setResult] = useState({ key: null, status: 'loading', problem: null, error: '' });
  const [retry, setRetry] = useState(0);
  const [language, setLanguage] = useState('java');
  const [codeByLanguage, setCodeByLanguage] = useState(() => {
    const initialDraft = loadDraft(user?.id, problemId, 'java');
    return {
      java: initialDraft !== null ? initialDraft : (STARTER_CODE.java ?? '')
    };
  });
  const [stdin, setStdin] = useState('');
  const [stdinTouched, setStdinTouched] = useState(false);
  const [isRunning, setIsRunning] = useState(false);
  const [execution, setExecution] = useState(null);
  const [executionError, setExecutionError] = useState('');
  const runRequestIdRef = useRef(0);
  const submissionRequestIdRef = useRef(0);
  const runProblemIdRef = useRef(problemId);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submission, setSubmission] = useState(null);
  const [submissionError, setSubmissionError] = useState('');
  const [problemSplit, setProblemSplit] = useState(0.42);
  const [editorSplit, setEditorSplit] = useState(0.38);
  const [activeResize, setActiveResize] = useState(null);
  const workspaceGridRef = useRef(null);
  const workAreaRef = useRef(null);
  const resizePointerRef = useRef(null);
  const requestKey = `${problemId}:${retry}`;
  const currentResult = result.key === requestKey
    ? result
    : { status: 'loading', problem: null, error: '' };
  const selectedLanguage = LANGUAGES.find((item) => item.id === language) || LANGUAGES[0];
  const code = codeByLanguage[language] ?? STARTER_CODE[language];
  const outputComparison = getOutputComparison(execution, currentResult.problem);
  const hasKnownExecutionStatus = Boolean(execution)
    && Object.prototype.hasOwnProperty.call(EXECUTION_STATUS_LABELS, execution.status);

  const getColumnSplitBounds = () => {
    const element = workspaceGridRef.current;
    if (!element) return { min: 0.25, max: 0.6 };
    const style = window.getComputedStyle(element);
    const available = element.getBoundingClientRect().width
      - parseFloat(style.paddingLeft)
      - parseFloat(style.paddingRight)
      - parseFloat(style.borderLeftWidth)
      - parseFloat(style.borderRightWidth)
      - RESIZER_SIZE;
    if (!Number.isFinite(available) || available <= 0) {
      return { min: 0.25, max: 0.6 };
    }
    const min = Math.max(0.25, 280 / available);
    const max = Math.min(0.6, 1 - (360 / available));
    return max >= min ? { min, max } : { min: 0.25, max: 0.6 };
  };

  const getRowSplitBounds = () => {
    const element = workAreaRef.current;
    if (!element) return { min: 0.3, max: 0.65 };
    const available = element.clientHeight - RESIZER_SIZE;
    if (available <= 0) return { min: 0.3, max: 0.65 };
    const min = Math.min(140, available * 0.25) / available;
    const max = 1 - (Math.min(300, available * 0.64) / available);
    return max >= min ? { min, max } : { min: 0.3, max: 0.65 };
  };

  const startResize = (axis, event) => {
    if (event.button !== 0 || resizePointerRef.current) return;
    event.preventDefault();
    event.currentTarget.setPointerCapture(event.pointerId);
    resizePointerRef.current = { axis, pointerId: event.pointerId };
    setActiveResize(axis);
  };

  const moveResize = (axis, event) => {
    const activePointer = resizePointerRef.current;
    if (!activePointer || activePointer.axis !== axis || activePointer.pointerId !== event.pointerId) {
      return;
    }

    if (axis === 'columns' && workspaceGridRef.current) {
      const element = workspaceGridRef.current;
      const rect = element.getBoundingClientRect();
      const style = window.getComputedStyle(element);
      const left = rect.left + parseFloat(style.borderLeftWidth) + parseFloat(style.paddingLeft);
      const available = rect.width
        - parseFloat(style.paddingLeft)
        - parseFloat(style.paddingRight)
        - parseFloat(style.borderLeftWidth)
        - parseFloat(style.borderRightWidth)
        - RESIZER_SIZE;
      const bounds = getColumnSplitBounds();
      const ratio = (event.clientX - left - (RESIZER_SIZE / 2)) / available;
      setProblemSplit(Math.max(bounds.min, Math.min(bounds.max, ratio)));
    } else if (axis === 'rows' && workAreaRef.current) {
      const element = workAreaRef.current;
      const rect = element.getBoundingClientRect();
      const available = element.clientHeight - RESIZER_SIZE;
      const bounds = getRowSplitBounds();
      const ratio = (event.clientY - rect.top - (RESIZER_SIZE / 2)) / available;
      setEditorSplit(Math.max(bounds.min, Math.min(bounds.max, ratio)));
    }
  };

  const finishResize = (event) => {
    const activePointer = resizePointerRef.current;
    if (!activePointer || activePointer.pointerId !== event.pointerId) return;
    resizePointerRef.current = null;
    setActiveResize(null);
    if (event.currentTarget.hasPointerCapture(event.pointerId)) {
      event.currentTarget.releasePointerCapture(event.pointerId);
    }
  };

  const handleResizeKeyDown = (axis, event) => {
    const bounds = axis === 'columns' ? getColumnSplitBounds() : getRowSplitBounds();
    const current = axis === 'columns' ? problemSplit : editorSplit;
    const step = event.shiftKey ? 0.05 : 0.02;
    let next;

    if (axis === 'columns' && event.key === 'ArrowLeft') next = current - step;
    else if (axis === 'columns' && event.key === 'ArrowRight') next = current + step;
    else if (axis === 'rows' && event.key === 'ArrowUp') next = current - step;
    else if (axis === 'rows' && event.key === 'ArrowDown') next = current + step;
    else if (event.key === 'Home') next = bounds.min;
    else if (event.key === 'End') next = bounds.max;
    else return;

    event.preventDefault();
    const value = Math.max(bounds.min, Math.min(bounds.max, next));
    if (axis === 'columns') setProblemSplit(value);
    else setEditorSplit(value);
  };

  const currentProblemIndex = problemList.findIndex((item) => Number(item.id) === Number(problemId));
  const prevProblem = currentProblemIndex > 0 ? problemList[currentProblemIndex - 1] : null;
  const nextProblem = currentProblemIndex >= 0 && currentProblemIndex < problemList.length - 1
    ? problemList[currentProblemIndex + 1]
    : null;
  const showAdjacentNavigation = currentProblemIndex !== -1
    && problemList.length > 1
    && typeof onNavigateWorkspace === 'function';

  useEffect(() => {
    if (Array.isArray(initialProblems)) return undefined;

    const controller = new AbortController();
    authFetch('/api/problems', { method: 'GET', signal: controller.signal })
      .then((data) => {
        if (Array.isArray(data)) {
          setFetchedProblemList(data);
        }
      })
      .catch(() => {
        // Keep workspace functional if problem ordering list fails to load.
      });

    return () => controller.abort();
  }, [authFetch, initialProblems]);

  useEffect(() => {
    const controller = new AbortController();

    authFetch(`/api/problems/${encodeURIComponent(problemId)}`, {
      method: 'GET',
      signal: controller.signal
    })
      .then((problem) => {
        if (!problem || typeof problem !== 'object' || !('id' in problem)) {
          throw new Error('The problem service returned an unexpected response.');
        }
        setResult({ key: requestKey, status: 'success', problem, error: '' });
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        setResult({
          key: requestKey,
          status: 'error',
          problem: null,
          error: error.message || 'Unable to load this problem. Please try again.'
        });
      });

    return () => controller.abort();
  }, [authFetch, problemId, requestKey]);

  const handleLanguageChange = (event) => {
    const nextLanguage = event.target.value;
    if (nextLanguage !== language) {
      setCodeByLanguage((previous) => {
        if (previous[nextLanguage] !== undefined) {
          return previous;
        }
        const saved = loadDraft(studentId, problemId, nextLanguage);
        return {
          ...previous,
          [nextLanguage]: saved !== null ? saved : (STARTER_CODE[nextLanguage] ?? '')
        };
      });
      setLanguage(nextLanguage);
    }
  };

  const handleEditorChange = (value) => {
    const nextCode = value ?? '';
    setCodeByLanguage((previous) => {
      if (previous[language] === nextCode) {
        return previous;
      }
      return {
        ...previous,
        [language]: nextCode
      };
    });
    saveDraft(studentId, problemId, language, nextCode);
  };

  const handleResetCode = () => {
    const confirmed = window.confirm(
      `Reset your ${selectedLanguage.name} code to the starter template? Any unsaved edits for this language will be discarded.`
    );
    if (!confirmed) {
      return;
    }

    const starter = STARTER_CODE[language] ?? '';
    setCodeByLanguage((previous) => ({
      ...previous,
      [language]: starter
    }));
    saveDraft(studentId, problemId, language, starter);
  };

  const handleStdinChange = (event) => {
    setStdin(event.target.value);
    setStdinTouched(true);
  };

  const handleUseSampleInput = () => {
    const sampleInput = currentResult.problem?.sampleInput;
    setStdin(typeof sampleInput === 'string' ? sampleInput : '');
    setStdinTouched(true);
  };

  const handleRun = () => {
    if (isRunning) return;
    const requestId = runRequestIdRef.current + 1;
    runRequestIdRef.current = requestId;
    const runInput = stdin;
    setIsRunning(true);
    setExecution(null);
    setExecutionError('');

    authFetch('/api/execute', {
      method: 'POST',
      body: JSON.stringify({ sourceCode: code, language, stdin: runInput })
    })
      .then((resultPayload) => {
        if (
          !resultPayload
          || typeof resultPayload !== 'object'
          || typeof resultPayload.status !== 'string'
          || ['stdout', 'stderr', 'compileOutput', 'time'].some((field) => (
            resultPayload[field] != null && typeof resultPayload[field] !== 'string'
          ))
        ) {
          throw new Error('The execution service returned an unexpected response.');
        }
        if (requestId === runRequestIdRef.current) {
          setExecution({ ...resultPayload, input: runInput });
        }
      })
      .catch((error) => {
        if (requestId === runRequestIdRef.current) {
          setExecutionError(error.message || 'Unable to run your code. Please try again.');
        }
      })
      .finally(() => {
        if (requestId === runRequestIdRef.current) {
          setIsRunning(false);
        }
      });
  };

  const handleSubmit = async () => {
    if (isSubmitting) return;

    const numericProblemId = Number(problemId);
    if (!Number.isInteger(numericProblemId) || numericProblemId <= 0) {
      setSubmission(null);
      setSubmissionError('A valid problem ID is required to submit.');
      return;
    }
    if (!language || !code || !code.trim()) {
      setSubmission(null);
      setSubmissionError('Select a programming language and enter your solution before submitting.');
      return;
    }

    const requestId = submissionRequestIdRef.current + 1;
    submissionRequestIdRef.current = requestId;
    setIsSubmitting(true);
    setSubmission(null);
    setSubmissionError('');

    try {
      const response = await authFetch('/api/submissions', {
        method: 'POST',
        body: JSON.stringify({
          problemId: numericProblemId,
          language,
          sourceCode: code
        })
      });
      if (!response || typeof response !== 'object' || !('status' in response)) {
        throw new Error('The submission service returned an unexpected response.');
      }
      if (requestId === submissionRequestIdRef.current) {
        setSubmission(response);
      }
    } catch (error) {
      if (requestId === submissionRequestIdRef.current) {
        const isNoTestCases = error?.status === 400
          && typeof error.message === 'string'
          && /no test cases configured|does not have any test cases/i.test(error.message);
        setSubmissionError(
          isNoTestCases
            ? "Grading isn't available for this problem yet because no test cases have been added. You can still use Run Code to test your solution with custom input."
            : (error.message || 'Unable to submit your solution. Please try again.')
        );
      }
    } finally {
      if (requestId === submissionRequestIdRef.current) {
        setIsSubmitting(false);
      }
    }
  };

  // Keep the latest run handler available to listeners registered once
  // (the editor keybinding and the global Ctrl + Enter shortcut).
  const handleRunRef = useRef(() => {});
  useEffect(() => {
    handleRunRef.current = handleRun;
  });

  // Ctrl + Enter runs the code from anywhere on the workspace.
  useEffect(() => {
    const handleKeyDown = (event) => {
      if ((event.ctrlKey || event.metaKey) && event.key === 'Enter') {
        if (event.defaultPrevented) return; // Already handled by the editor's own keybinding.
        event.preventDefault();
        handleRunRef.current();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, []);

  // Prefill stdin with the problem's sample input unless the user has typed their own.
  useEffect(() => {
    if (currentResult.status === 'success' && !stdinTouched) {
      setStdin(defaultStdinForProblem(currentResult.problem));
    }
  }, [currentResult.status, currentResult.problem, stdinTouched]);

  // Reset the run state and editor drafts when switching to a different problem or student.
  const activeStudentIdRef = useRef(studentId);
  useEffect(() => {
    const isNewProblem = runProblemIdRef.current !== problemId;
    const isNewStudent = activeStudentIdRef.current !== studentId;

    if (isNewProblem || isNewStudent) {
      if (isNewProblem) {
        runRequestIdRef.current += 1;
        runProblemIdRef.current = problemId;
      }
      submissionRequestIdRef.current += 1;
      activeStudentIdRef.current = studentId;

      setStdin('');
      setStdinTouched(false);
      setIsRunning(false);
      setIsSubmitting(false);
      setExecution(null);
      setExecutionError('');
      setSubmission(null);
      setSubmissionError('');

      const saved = loadDraft(studentId, problemId, language);
      setCodeByLanguage({
        [language]: saved !== null ? saved : (STARTER_CODE[language] ?? '')
      });
    }
  }, [problemId, studentId, language]);

  const handleEditorMount = (editor, monaco) => {
    monaco.editor.defineTheme('codeclimb-midnight', {
      base: 'vs-dark',
      inherit: true,
      rules: [],
      colors: {
        'editor.background': '#151821',
        'editor.foreground': '#F5F5FA',
        'editorLineNumber.foreground': '#777D91',
        'editorLineNumber.activeForeground': '#B9B7FF',
        'editorCursor.foreground': '#B9B7FF',
        'editor.selectionBackground': '#45446A',
        'editor.lineHighlightBackground': '#202331'
      }
    });
    monaco.editor.setTheme('codeclimb-midnight');

    editor.addAction({
      id: 'codeclimb-run-code',
      label: 'Run Code',
      keybindings: [monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter],
      run: () => handleRunRef.current()
    });
  };

  return (
    <section className="coding-workspace" aria-label="Coding workspace">
      <header className="coding-workspace-toolbar">
        <div className="workspace-toolbar-navigation">
          <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateDetails}>
            ← Problem details
          </button>
          <button type="button" className="btn btn-ghost btn-sm workspace-back-list" onClick={onNavigateProblems}>
            All problems
          </button>
          {showAdjacentNavigation && (
            <>
              <button
                type="button"
                className="btn btn-ghost btn-sm workspace-nav-btn"
                onClick={() => prevProblem && onNavigateWorkspace(prevProblem.id)}
                disabled={!prevProblem}
                title={prevProblem ? `Previous: ${prevProblem.title}` : 'No previous problem'}
                aria-label={prevProblem ? `Previous problem: ${prevProblem.title}` : 'No previous problem'}
              >
                ← Prev
              </button>
              <button
                type="button"
                className="btn btn-ghost btn-sm workspace-nav-btn"
                onClick={() => nextProblem && onNavigateWorkspace(nextProblem.id)}
                disabled={!nextProblem}
                title={nextProblem ? `Next: ${nextProblem.title}` : 'No next problem'}
                aria-label={nextProblem ? `Next problem: ${nextProblem.title}` : 'No next problem'}
              >
                Next →
              </button>
            </>
          )}
        </div>
        <div className="workspace-toolbar-problem">
          <span className="workspace-toolbar-label">SOLVING</span>
          <span className="workspace-toolbar-title">
            {currentResult.problem?.title || `Problem #${problemId}`}
          </span>
        </div>
        <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateDashboard}>
          Dashboard
        </button>
      </header>

      {currentResult.status === 'loading' && (
        <div className="problems-state-card workspace-load-state" role="status" aria-live="polite">
          <span className="problems-loading-spinner" aria-hidden="true" />
          <h2>Loading your workspace…</h2>
          <p>Retrieving the problem statement.</p>
        </div>
      )}

      {currentResult.status === 'error' && (
        <div className="problems-state-card workspace-load-state" role="alert">
          <span className="problems-state-icon" aria-hidden="true">!</span>
          <h2>Unable to open this problem</h2>
          <p>{currentResult.error}</p>
          <div className="workspace-error-actions">
            <button type="button" className="btn btn-primary btn-sm" onClick={() => setRetry((value) => value + 1)}>
              Try again
            </button>
            <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateProblems}>
              Back to problems
            </button>
          </div>
        </div>
      )}

      {currentResult.status === 'success' && currentResult.problem && (
        <div
          className={`coding-workspace-grid${activeResize === 'columns' ? ' is-resizing-columns' : ''}`}
          ref={workspaceGridRef}
          style={{
            '--problem-pane-fr': `${problemSplit}fr`,
            '--editor-pane-fr': `${1 - problemSplit}fr`,
            '--code-pane-fr': `${editorSplit}fr`,
            '--lower-pane-fr': `${1 - editorSplit}fr`
          }}
        >
          <aside className="coding-workspace-problem" id="workspace-problem-panel">
            <div className="workspace-problem-header">
              <span className={`diff-pill ${String(currentResult.problem.difficulty || '').toLowerCase()}`}>
                {currentResult.problem.difficulty}
              </span>
              <h1>{currentResult.problem.title}</h1>
              <p className="workspace-problem-id">Problem #{currentResult.problem.id}</p>
            </div>

            <ProblemSection title="Problem description">
              {currentResult.problem.description}
            </ProblemSection>
            <ProblemSection title="Input">{currentResult.problem.inputDescription}</ProblemSection>
            <ProblemSection title="Output">{currentResult.problem.outputDescription}</ProblemSection>
            <ProblemSection title="Sample input" code>{currentResult.problem.sampleInput}</ProblemSection>
            <ProblemSection title="Sample output" code>{currentResult.problem.sampleOutput}</ProblemSection>
            <ProblemSection title="Constraints" code>{currentResult.problem.constraints}</ProblemSection>
          </aside>

          <div
            className={`workspace-resizer workspace-column-resizer${activeResize === 'columns' ? ' is-active' : ''}`}
            role="separator"
            aria-label="Resize problem description and code editor panels"
            aria-orientation="vertical"
            aria-controls="workspace-problem-panel workspace-editor-panel"
            aria-valuemin={25}
            aria-valuemax={60}
            aria-valuenow={Math.round(problemSplit * 100)}
            aria-valuetext={`${Math.round(problemSplit * 100)}% problem panel width`}
            tabIndex={0}
            onPointerDown={(event) => startResize('columns', event)}
            onPointerMove={(event) => moveResize('columns', event)}
            onPointerUp={finishResize}
            onPointerCancel={finishResize}
            onLostPointerCapture={finishResize}
            onKeyDown={(event) => handleResizeKeyDown('columns', event)}
          >
            <span className="workspace-resizer-grip" aria-hidden="true" />
          </div>

          <section
            className="coding-workspace-editor-panel"
            id="workspace-editor-panel"
            aria-label="Code editor panel"
          >
            <div className="coding-workspace-editor-toolbar">
              <div className="workspace-editor-file">
                <span className="workspace-editor-file-dot" aria-hidden="true" />
                <span>{selectedLanguage.fileName}</span>
              </div>
              <div className="workspace-editor-toolbar-actions">
                <label className="workspace-language-control">
                  <span>Language</span>
                  <select value={language} onChange={handleLanguageChange} aria-label="Programming language">
                    {LANGUAGES.map((item) => (
                      <option key={item.id} value={item.id}>{item.name}</option>
                    ))}
                  </select>
                </label>
                <button
                  type="button"
                  className="btn btn-ghost btn-sm workspace-reset-button"
                  onClick={handleResetCode}
                  title="Reset code to starter template"
                >
                  Reset Code
                </button>
                <button
                  type="button"
                  className="btn btn-primary btn-sm workspace-run-button workspace-run-action"
                  onClick={handleRun}
                  disabled={isRunning}
                >
                  {isRunning ? 'Running' : 'Run Code'}
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm workspace-run-button workspace-submit-action"
                  onClick={handleSubmit}
                  disabled={isSubmitting}
                >
                  {isSubmitting ? 'Submitting' : 'Submit solution'}
                </button>
              </div>
            </div>

            <div
              className={`coding-workspace-work-area${activeResize === 'rows' ? ' is-resizing-rows' : ''}`}
              ref={workAreaRef}
            >
              <div className="coding-workspace-editor" id="workspace-monaco-editor">
                <Editor
                  height="100%"
                  language={MONACO_LANGUAGES[language]}
                  theme="codeclimb-midnight"
                  value={code}
                  onChange={handleEditorChange}
                  onMount={handleEditorMount}
                  options={{
                    automaticLayout: true,
                    minimap: { enabled: false },
                    fontSize: 14,
                    lineNumbers: 'on',
                    roundedSelection: false,
                    scrollBeyondLastLine: false,
                    tabSize: 4,
                    wordWrap: 'on',
                    padding: { top: 16, bottom: 16 },
                    renderLineHighlight: 'line'
                  }}
                  loading={<div className="editor-loading">Preparing code editor…</div>}
                />
              </div>

              <div
                className={`workspace-resizer workspace-row-resizer${activeResize === 'rows' ? ' is-active' : ''}`}
                role="separator"
                aria-label="Resize code editor and input/output panels"
                aria-orientation="horizontal"
                aria-controls="workspace-monaco-editor workspace-lower-panel"
                aria-valuemin={30}
                aria-valuemax={65}
                aria-valuenow={Math.round(editorSplit * 100)}
                aria-valuetext={`${Math.round(editorSplit * 100)}% editor height`}
                tabIndex={0}
                onPointerDown={(event) => startResize('rows', event)}
                onPointerMove={(event) => moveResize('rows', event)}
                onPointerUp={finishResize}
                onPointerCancel={finishResize}
                onLostPointerCapture={finishResize}
                onKeyDown={(event) => handleResizeKeyDown('rows', event)}
              >
                <span className="workspace-resizer-grip" aria-hidden="true" />
              </div>

              <div className="workspace-lower-panel" id="workspace-lower-panel">
                <div className="workspace-stdin-panel">
                  <div className="workspace-stdin-header">
                    <label htmlFor="workspace-stdin-input">Input (stdin)</label>
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm workspace-use-sample-button"
                      onClick={handleUseSampleInput}
                    >
                      Use sample input
                    </button>
                  </div>
                  <textarea
                    id="workspace-stdin-input"
                    className="workspace-stdin-input"
                    value={stdin}
                    onChange={handleStdinChange}
                    placeholder="Optional input your program will read from stdin…"
                    spellCheck="false"
                    aria-label="Program input"
                  />
                </div>

                <div className="workspace-results-grid">
                <div className="workspace-console workspace-run-console" aria-live="polite">
                  <div className="workspace-console-header">
                    <span className="workspace-console-title">Run Code Output</span>
                    {execution && (
                      <span className={`run-status-pill ${
                        hasKnownExecutionStatus
                          ? `run-status-${execution.status.toLowerCase()}`
                          : 'run-status-internal_error'
                      }`}>
                        {hasKnownExecutionStatus
                          ? EXECUTION_STATUS_LABELS[execution.status]
                          : 'Unsupported status'}
                      </span>
                    )}
                    {execution?.time && <span className="workspace-console-time">{execution.time}</span>}
                  </div>
                  <div className="workspace-console-body">
                    {isRunning && (
                      <p className="workspace-console-hint">
                        <span className="problems-loading-spinner workspace-run-spinner" aria-hidden="true" />
                        Running your code…
                      </p>
                    )}
                    {!isRunning && executionError && (
                      <p className="workspace-console-error">{executionError}</p>
                    )}
                    {!isRunning && !executionError && !execution && (
                      <p className="workspace-console-hint">
                        Run your code (or press Ctrl + Enter) to see the output here.
                      </p>
                    )}
                    {!isRunning && !executionError && execution && (
                      <>
                        {!hasKnownExecutionStatus && (
                          <div className="workspace-console-error" role="status">
                            The execution service returned an unsupported status.
                            {execution.status && (
                              <details>
                                <summary>Execution status details</summary>
                                <code>{execution.status}</code>
                              </details>
                            )}
                          </div>
                        )}
                        {execution.compileOutput && (
                          <ConsoleOutputBlock label="Compiler output" tone="error" text={execution.compileOutput} />
                        )}
                        {execution.stderr && (
                          <ConsoleOutputBlock label="Standard error" tone="error" text={execution.stderr} />
                        )}
                        <ConsoleOutputBlock
                          label="Input"
                          tone="input"
                          text={execution.input === '' ? '(empty input)' : execution.input}
                        />
                        <div className="workspace-output-comparison-grid">
                          <ConsoleOutputBlock
                            label="Your Output"
                            tone="ok"
                            text={execution.stdout || '(No output produced.)'}
                          />
                          <ConsoleOutputBlock
                            label="Expected Output"
                            tone="expected"
                            text={typeof currentResult.problem?.sampleOutput === 'string'
                              && currentResult.problem.sampleOutput.trim()
                              ? currentResult.problem.sampleOutput
                              : '(No sample output available.)'}
                          />
                        </div>
                        <p
                          className={`workspace-output-verdict ${outputComparison.tone}`}
                          role="status"
                        >
                          {outputComparison.label}
                        </p>
                      </>
                    )}
                  </div>
                </div>

                <section
                  className="workspace-console workspace-submission-console"
                  aria-live="polite"
                  aria-label="Submission result"
                >
                  <div className="workspace-console-header">
                    <span className="workspace-console-title">Submission</span>
                    {submission && (
                      <span className={`run-status-pill ${
                        SUBMISSION_STATUS_TONES[submission.status] || 'server_busy'
                      }`}>
                        {SUBMISSION_STATUS_LABELS[submission.status] || submission.status || 'Unknown'}
                      </span>
                    )}
                  </div>
                  <div className="workspace-console-body">
                    {isSubmitting && (
                      <p className="workspace-console-hint">
                        <span className="problems-loading-spinner workspace-run-spinner" aria-hidden="true" />
                        Checking your solution…
                      </p>
                    )}
                    {!isSubmitting && submissionError && (
                      <p className="workspace-console-error">{submissionError}</p>
                    )}
                    {!isSubmitting && !submissionError && !submission && (
                      <p className="workspace-console-hint">
                        Submit your solution to check it against the problem test cases.
                      </p>
                    )}
                    {!isSubmitting && !submissionError && submission && (
                      <div className="workspace-submission-summary">
                        <span>
                          Test cases: {submission.passedTestCases ?? 0} / {submission.totalTestCases ?? 0} passed
                        </span>
                        <span>
                          Execution time: {submission.executionTimeMs != null
                            ? `${submission.executionTimeMs} ms`
                            : 'N/A'}
                        </span>
                        <span>
                          Memory: {submission.memoryKb != null ? `${submission.memoryKb} KB` : 'N/A'}
                        </span>
                        {submission.status === 'ACCEPTED' && nextProblem && typeof onNavigateWorkspace === 'function' && (
                          <button
                            type="button"
                            className="btn btn-secondary btn-sm workspace-next-after-ac"
                            onClick={() => onNavigateWorkspace(nextProblem.id)}
                          >
                            Next problem →
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </section>
                </div>
              </div>
            </div>

            <footer className="coding-workspace-editor-footer">
              <span>{selectedLanguage.name}</span>
              <span>Ctrl + Enter runs your code</span>
            </footer>
          </section>
        </div>
      )}
    </section>
  );
}

export default CodingWorkspace;
