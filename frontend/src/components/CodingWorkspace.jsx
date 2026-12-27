import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Editor from '@monaco-editor/react';
import { useAuth } from '../context/AuthContext';
import {
  getProblemSamples,
  getSubmissionDetails,
  getSubmissionHistory,
  runProblemSamples
} from '../services/api';
import WorkspacePreviousSubmissions from './WorkspacePreviousSubmissions';
import WorkspaceProblemNotes from './WorkspaceProblemNotes';
import BookmarkButton from './BookmarkButton';
import { useBookmarks } from '../hooks/useBookmarks';
import { DEFAULT_PROBLEM_TOPIC } from '../utils/problemTopics';
import { apiRequestCache } from '../utils/requestCache';
import {
  STARTER_CODE,
  canLoadSubmissionIntoEditor,
  clearDraft,
  getWorkspaceProblemStatus,
  loadDraft,
  loadPreferredLanguage,
  normalizeWorkspaceLanguage,
  saveDraft,
  savePreferredLanguage
} from '../utils/workspaceStorage';
import {
  filterSubmissionsByProblemId,
  formatMemoryUsage,
  formatVerdict,
  getRunOutputComparison,
  getSubmissionDiagnosticsView,
  getVerdictGuidance,
  getWorkspaceStatusTone,
  normalizeSampleInput,
  resolveDisplayedSamples,
  summarizeSampleRun
} from '../utils/submissionDisplay';

const LANGUAGES = [
  { id: 'java', name: 'Java', fileName: 'Solution.java' },
  { id: 'python', name: 'Python 3', fileName: 'solution.py' },
  { id: 'c', name: 'C', fileName: 'solution.c' },
  { id: 'cpp', name: 'C++', fileName: 'solution.cpp' },
  { id: 'javascript', name: 'JavaScript', fileName: 'solution.js' }
];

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

/**
 * Derives the default stdin for a freshly loaded problem from its sample input.
 * Placeholder values such as "No input" are ignored so they are never fed to the program.
 */
function defaultStdinForProblem(problem) {
  return normalizeSampleInput(problem?.sampleInput);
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
  onNavigateDashboard,
  onNavigateSubmissionHistory,
  onSubmitOverride = null
}) {
  const { authFetch, user, sessionKey, isAdmin } = useAuth();
  const {
    mutationError: bookmarkMutationError,
    clearMutationError: clearBookmarkMutationError
  } = useBookmarks();
  const studentId = user?.id;
  const [fetchedProblemList, setFetchedProblemList] = useState([]);
  const problemList = Array.isArray(initialProblems) ? initialProblems : fetchedProblemList;
  const [result, setResult] = useState({ key: null, status: 'loading', problem: null, error: '' });
  const [retry, setRetry] = useState(0);
  const [language, setLanguage] = useState(() => loadPreferredLanguage(user?.id));
  const [initialEditorState] = useState(() => {
    const preferred = loadPreferredLanguage(user?.id);
    const initialDraft = loadDraft(user?.id, problemId, preferred);
    return {
      codeByLanguage: {
        [preferred]: initialDraft !== null ? initialDraft : (STARTER_CODE[preferred] ?? '')
      },
      draftSaveStatus: initialDraft !== null ? 'saved' : 'idle'
    };
  });
  const [codeByLanguage, setCodeByLanguage] = useState(initialEditorState.codeByLanguage);
  const [draftSaveStatus, setDraftSaveStatus] = useState(initialEditorState.draftSaveStatus);
  const [mobilePane, setMobilePane] = useState('problem');
  const [stdin, setStdin] = useState('');
  const [stdinTouched, setStdinTouched] = useState(false);
  const [isRunning, setIsRunning] = useState(false);
  const [execution, setExecution] = useState(null);
  const [executionError, setExecutionError] = useState('');
  const [samplesResult, setSamplesResult] = useState({ key: null, status: 'loading', data: [], error: '' });
  const [samplesRetry, setSamplesRetry] = useState(0);
  const [isRunningSamples, setIsRunningSamples] = useState(false);
  const [sampleRun, setSampleRun] = useState(null);
  const [sampleRunError, setSampleRunError] = useState('');
  const [consoleMode, setConsoleMode] = useState('run');
  const runRequestIdRef = useRef(0);
  const sampleRunRequestIdRef = useRef(0);
  const submissionRequestIdRef = useRef(0);
  const runProblemIdRef = useRef(problemId);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submission, setSubmission] = useState(null);
  const [submissionError, setSubmissionError] = useState('');
  const [leftTab, setLeftTab] = useState('description');
  const [allSubmissions, setAllSubmissions] = useState([]);
  const [isLoadingHistory, setIsLoadingHistory] = useState(true);
  const [historyLoaded, setHistoryLoaded] = useState(false);
  const [historyError, setHistoryError] = useState('');
  const [selectedPrevSubmissionId, setSelectedPrevSubmissionId] = useState(null);
  const [prevSubmissionDetails, setPrevSubmissionDetails] = useState(null);
  const [isLoadingPrevDetails, setIsLoadingPrevDetails] = useState(false);
  const [prevDetailsError, setPrevDetailsError] = useState('');
  const historyRequestIdRef = useRef(0);
  const prevDetailsRequestIdRef = useRef(0);
  const forceProblemRef = useRef(false);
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
  const outputComparison = getRunOutputComparison(execution, currentResult.problem);
  const submissionGuidance = submission ? getVerdictGuidance(submission.status) : null;
  const submissionDiagnostics = useMemo(
    () => getSubmissionDiagnosticsView(submission),
    [submission]
  );
  const samplesRequestKey = `${problemId}:${samplesRetry}`;
  const currentSamples = samplesResult.key === samplesRequestKey
    ? samplesResult
    : { status: 'loading', data: [], error: '' };
  const displayedSamples = useMemo(
    () => resolveDisplayedSamples(currentSamples.data, currentSamples.status, currentResult.problem),
    [currentSamples.data, currentSamples.status, currentResult.problem]
  );
  const sampleRunSummary = useMemo(() => summarizeSampleRun(sampleRun), [sampleRun]);
  const firstFailedSampleCase = useMemo(() => {
    if (!sampleRunSummary) return null;
    const match = sampleRunSummary.cases.find((item) => !item.passed);
    return match ? match.caseNumber : null;
  }, [sampleRunSummary]);
  const problemSubmissions = useMemo(
    () => filterSubmissionsByProblemId(allSubmissions, problemId),
    [allSubmissions, problemId]
  );
  const problemStatusMeta = useMemo(
    () => getWorkspaceProblemStatus(problemSubmissions, historyLoaded, historyError),
    [problemSubmissions, historyLoaded, historyError]
  );

  const requestSubmissionHistory = useCallback(async ({ force = false } = {}) => {
    const data = await apiRequestCache.getOrFetch(
      sessionKey,
      'submissions',
      () => getSubmissionHistory(authFetch),
      { force }
    );
    if (!Array.isArray(data)) {
      throw new Error('The submission history service returned an unexpected response.');
    }
    return data;
  }, [authFetch, sessionKey]);

  const fetchSubmissionHistory = useCallback(({ force = false } = {}) => {
    const requestId = historyRequestIdRef.current + 1;
    historyRequestIdRef.current = requestId;
    setIsLoadingHistory(true);
    setHistoryError('');

    requestSubmissionHistory({ force })
      .then((data) => {
        if (requestId === historyRequestIdRef.current) {
          setAllSubmissions(data);
          setHistoryLoaded(true);
        }
      })
      .catch((error) => {
        if (requestId === historyRequestIdRef.current) {
          setHistoryError(error?.message || 'Unable to load previous submissions. Please try again.');
        }
      })
      .finally(() => {
        if (requestId === historyRequestIdRef.current) {
          setIsLoadingHistory(false);
        }
      });
  }, [requestSubmissionHistory]);

  const openPrevSubmissionDetails = useCallback(async (submissionId) => {
    const requestId = prevDetailsRequestIdRef.current + 1;
    prevDetailsRequestIdRef.current = requestId;
    setSelectedPrevSubmissionId(submissionId);
    setPrevSubmissionDetails(null);
    setPrevDetailsError('');
    setIsLoadingPrevDetails(true);

    try {
      const details = await getSubmissionDetails(authFetch, submissionId);
      if (requestId === prevDetailsRequestIdRef.current) {
        setPrevSubmissionDetails(details);
      }
    } catch (error) {
      if (requestId === prevDetailsRequestIdRef.current) {
        setPrevDetailsError(error?.message || 'Unable to load submission details. Please try again.');
      }
    } finally {
      if (requestId === prevDetailsRequestIdRef.current) {
        setIsLoadingPrevDetails(false);
      }
    }
  }, [authFetch]);

  const closePrevSubmissionDetails = useCallback(() => {
    prevDetailsRequestIdRef.current += 1;
    setSelectedPrevSubmissionId(null);
    setPrevSubmissionDetails(null);
    setPrevDetailsError('');
    setIsLoadingPrevDetails(false);
  }, []);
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
    let active = true;
    const force = forceProblemRef.current;
    forceProblemRef.current = false;
    const resourceKey = `problem:${encodeURIComponent(problemId)}`;

    apiRequestCache.getOrFetch(
      sessionKey,
      resourceKey,
      () => authFetch(`/api/problems/${encodeURIComponent(problemId)}`, { method: 'GET' }),
      { force }
    )
      .then((problem) => {
        if (!active) return;
        if (!problem || typeof problem !== 'object' || !('id' in problem)) {
          throw new Error('The problem service returned an unexpected response.');
        }
        setResult({ key: requestKey, status: 'success', problem, error: '' });
      })
      .catch((error) => {
        if (!active) return;
        setResult({
          key: requestKey,
          status: 'error',
          problem: null,
          error: error.message || 'Unable to load this problem. Please try again.'
        });
      });

    return () => {
      active = false;
    };
  }, [authFetch, sessionKey, problemId, requestKey]);

  const handleLanguageChange = (event) => {
    const nextLanguage = normalizeWorkspaceLanguage(event.target.value);
    if (nextLanguage && nextLanguage !== language) {
      const hasInMemory = codeByLanguage[nextLanguage] !== undefined;
      const saved = loadDraft(studentId, problemId, nextLanguage);
      if (!hasInMemory) {
        setCodeByLanguage((previous) => {
          if (previous[nextLanguage] !== undefined) {
            return previous;
          }
          return {
            ...previous,
            [nextLanguage]: saved !== null ? saved : (STARTER_CODE[nextLanguage] ?? '')
          };
        });
      }
      setDraftSaveStatus(saved !== null ? 'saved' : 'idle');
      setLanguage(nextLanguage);
      savePreferredLanguage(studentId, nextLanguage);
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
    const nextSaveStatus = saveDraft(studentId, problemId, language, nextCode) ? 'saved' : 'error';
    setDraftSaveStatus((previous) => (previous === nextSaveStatus ? previous : nextSaveStatus));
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
    const nextSaveStatus = clearDraft(studentId, problemId, language) ? 'idle' : 'error';
    setDraftSaveStatus((previous) => (previous === nextSaveStatus ? previous : nextSaveStatus));
  };

  const handleLoadSubmissionInEditor = useCallback((details) => {
    if (!canLoadSubmissionIntoEditor(details, problemId)) {
      return false;
    }
    const targetLanguage = normalizeWorkspaceLanguage(details.language);
    if (!targetLanguage) {
      return false;
    }

    setCodeByLanguage((previous) => ({
      ...previous,
      [targetLanguage]: details.sourceCode
    }));
    setLanguage(targetLanguage);
    savePreferredLanguage(studentId, targetLanguage);
    const nextSaveStatus = saveDraft(studentId, problemId, targetLanguage, details.sourceCode)
      ? 'saved'
      : 'error';
    setDraftSaveStatus((previous) => (previous === nextSaveStatus ? previous : nextSaveStatus));
    setMobilePane('code');
    return true;
  }, [problemId, studentId]);

  const handleStdinChange = (event) => {
    setStdin(event.target.value);
    setStdinTouched(true);
  };

  useEffect(() => {
    const numericProblemId = Number(problemId);
    if (!Number.isInteger(numericProblemId) || numericProblemId <= 0) {
      return undefined;
    }

    const controller = new AbortController();

    getProblemSamples(authFetch, numericProblemId)
      .then((data) => {
        if (controller.signal.aborted) return;
        if (!Array.isArray(data)) {
          throw new Error('The sample test-case service returned an unexpected response.');
        }
        setSamplesResult({ key: samplesRequestKey, status: 'success', data, error: '' });
      })
      .catch((error) => {
        if (controller.signal.aborted) return;
        setSamplesResult({
          key: samplesRequestKey,
          status: 'error',
          data: [],
          error: error?.message || 'Unable to load sample test cases.'
        });
      });

    return () => controller.abort();
  }, [authFetch, problemId, samplesRequestKey]);

  const handleUseSampleInput = (sampleInputValue) => {
    const targetInput = typeof sampleInputValue === 'string'
      ? sampleInputValue
      : currentResult.problem?.sampleInput;
    setStdin(normalizeSampleInput(targetInput));
    setStdinTouched(true);
  };

  const handleRunSamples = () => {
    if (isRunningSamples || currentResult.status !== 'success' || !currentResult.problem) return;

    const numericProblemId = Number(problemId);
    if (!Number.isInteger(numericProblemId) || numericProblemId <= 0) {
      setSampleRun(null);
      setSampleRunError('A valid problem ID is required to run sample tests.');
      setConsoleMode('samples');
      setMobilePane('output');
      return;
    }
    if (!language || !code || !code.trim()) {
      setSampleRun(null);
      setSampleRunError('Select a programming language and enter your solution before running samples.');
      setConsoleMode('samples');
      setMobilePane('output');
      return;
    }

    const requestId = sampleRunRequestIdRef.current + 1;
    sampleRunRequestIdRef.current = requestId;
    setIsRunningSamples(true);
    setSampleRun(null);
    setSampleRunError('');
    setConsoleMode('samples');
    setMobilePane('output');

    runProblemSamples(authFetch, numericProblemId, { language, sourceCode: code })
      .then((payload) => {
        if (!payload || typeof payload !== 'object' || typeof payload.overallStatus !== 'string') {
          throw new Error('The sample runner returned an unexpected response.');
        }
        if (requestId === sampleRunRequestIdRef.current) {
          setSampleRun(payload);
        }
      })
      .catch((error) => {
        if (requestId === sampleRunRequestIdRef.current) {
          setSampleRunError(error?.message || 'Unable to run sample tests. Please try again.');
        }
      })
      .finally(() => {
        if (requestId === sampleRunRequestIdRef.current) {
          setIsRunningSamples(false);
        }
      });
  };

  const handleRun = () => {
    if (isRunning || currentResult.status !== 'success' || !currentResult.problem) return;
    const requestId = runRequestIdRef.current + 1;
    runRequestIdRef.current = requestId;
    const runInput = stdin;
    setIsRunning(true);
    setExecution(null);
    setExecutionError('');
    setConsoleMode('run');
    setMobilePane('output');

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
    setMobilePane('output');

    try {
      const response = onSubmitOverride
        ? await onSubmitOverride({
            problemId: numericProblemId,
            language,
            sourceCode: code
          })
        : await authFetch('/api/submissions', {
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
        apiRequestCache.invalidate(sessionKey, 'submissions');
        fetchSubmissionHistory({ force: true });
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

  // Fetch submission history once per workspace session/student (never per problem switch).
  useEffect(() => {
    let active = true;
    const requestId = historyRequestIdRef.current + 1;
    historyRequestIdRef.current = requestId;

    requestSubmissionHistory()
      .then((data) => {
        if (active && requestId === historyRequestIdRef.current) {
          setHistoryError('');
          setAllSubmissions(data);
          setHistoryLoaded(true);
        }
      })
      .catch((error) => {
        if (active && requestId === historyRequestIdRef.current) {
          setHistoryError(error?.message || 'Unable to load previous submissions. Please try again.');
        }
      })
      .finally(() => {
        if (active && requestId === historyRequestIdRef.current) {
          setIsLoadingHistory(false);
        }
      });

    return () => {
      active = false;
      historyRequestIdRef.current += 1;
    };
  }, [requestSubmissionHistory, studentId]);

  // Reset the run state and editor drafts when switching to a different problem or student.
  const activeStudentIdRef = useRef(studentId);
  useEffect(() => {
    const isNewProblem = runProblemIdRef.current !== problemId;
    const isNewStudent = activeStudentIdRef.current !== studentId;

    if (isNewProblem || isNewStudent) {
      if (isNewProblem) {
        runRequestIdRef.current += 1;
        sampleRunRequestIdRef.current += 1;
        runProblemIdRef.current = problemId;
        setLeftTab('description');
      }
      submissionRequestIdRef.current += 1;
      prevDetailsRequestIdRef.current += 1;
      activeStudentIdRef.current = studentId;

      setStdin('');
      setStdinTouched(false);
      setIsRunning(false);
      setIsRunningSamples(false);
      setIsSubmitting(false);
      setExecution(null);
      setExecutionError('');
      setSampleRun(null);
      setSampleRunError('');
      setConsoleMode('run');
      setSubmission(null);
      setSubmissionError('');
      setSelectedPrevSubmissionId(null);
      setPrevSubmissionDetails(null);
      setPrevDetailsError('');
      setIsLoadingPrevDetails(false);

      const targetLanguage = isNewStudent ? loadPreferredLanguage(studentId) : language;
      if (isNewStudent) {
        setAllSubmissions([]);
        setHistoryLoaded(false);
        setHistoryError('');
        if (targetLanguage !== language) {
          setLanguage(targetLanguage);
        }
      }

      const saved = loadDraft(studentId, problemId, targetLanguage);
      setCodeByLanguage({
        [targetLanguage]: saved !== null ? saved : (STARTER_CODE[targetLanguage] ?? '')
      });
      setDraftSaveStatus(saved !== null ? 'saved' : 'idle');
      setMobilePane('problem');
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
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => {
                forceProblemRef.current = true;
                setRetry((value) => value + 1);
              }}
            >
              Try again
            </button>
            <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateProblems}>
              Back to problems
            </button>
          </div>
        </div>
      )}

      {currentResult.status === 'success' && currentResult.problem && (
        <>
          <div className="workspace-mobile-tabs" role="tablist" aria-label="Workspace view">
            <button
              type="button"
              role="tab"
              aria-selected={mobilePane === 'problem'}
              className={`workspace-mobile-tab${mobilePane === 'problem' ? ' is-active' : ''}`}
              onClick={() => setMobilePane('problem')}
            >
              Problem
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mobilePane === 'code'}
              className={`workspace-mobile-tab${mobilePane === 'code' ? ' is-active' : ''}`}
              onClick={() => setMobilePane('code')}
            >
              Code
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mobilePane === 'output'}
              className={`workspace-mobile-tab${mobilePane === 'output' ? ' is-active' : ''}`}
              onClick={() => setMobilePane('output')}
            >
              Output
            </button>
          </div>

          <div
            className={`coding-workspace-grid is-mobile-${mobilePane}${activeResize === 'columns' ? ' is-resizing-columns' : ''}`}
            ref={workspaceGridRef}
          style={{
            '--problem-pane-fr': `${problemSplit}fr`,
            '--editor-pane-fr': `${1 - problemSplit}fr`,
            '--code-pane-fr': `${editorSplit}fr`,
            '--lower-pane-fr': `${1 - editorSplit}fr`
          }}
        >
          <aside className="coding-workspace-problem" id="workspace-problem-panel">
            <div className="workspace-left-tabs" role="tablist" aria-label="Problem panel sections">
              <button
                type="button"
                role="tab"
                id="workspace-tab-description"
                aria-selected={leftTab === 'description'}
                aria-controls="workspace-tabpanel-description"
                className={`workspace-left-tab${leftTab === 'description' ? ' is-active' : ''}`}
                onClick={() => setLeftTab('description')}
              >
                Description
              </button>
              <button
                type="button"
                role="tab"
                id="workspace-tab-submissions"
                aria-selected={leftTab === 'submissions'}
                aria-controls="workspace-tabpanel-submissions"
                className={`workspace-left-tab${leftTab === 'submissions' ? ' is-active' : ''}`}
                onClick={() => setLeftTab('submissions')}
              >
                <span>Submissions</span>
                {historyLoaded && !historyError && (
                  <span className="workspace-tab-count">{problemSubmissions.length}</span>
                )}
              </button>
              {!isAdmin && (
                <button
                  type="button"
                  role="tab"
                  id="workspace-tab-notes"
                  aria-selected={leftTab === 'notes'}
                  aria-controls="workspace-tabpanel-notes"
                  className={`workspace-left-tab${leftTab === 'notes' ? ' is-active' : ''}`}
                  onClick={() => setLeftTab('notes')}
                >
                  Notes
                </button>
              )}
            </div>

            {leftTab === 'description' ? (
              <div
                role="tabpanel"
                id="workspace-tabpanel-description"
                aria-labelledby="workspace-tab-description"
              >
                <div className="workspace-problem-header">
                  <div className="workspace-problem-meta-row">
                    <span className={`diff-pill ${String(currentResult.problem.difficulty || '').toLowerCase()}`}>
                      {currentResult.problem.difficulty}
                    </span>
                    <span className="topic-pill">
                      {currentResult.problem.topic || DEFAULT_PROBLEM_TOPIC}
                    </span>
                    {problemStatusMeta && (
                      <span className={`status-pill ${problemStatusMeta.className}`}>
                        {problemStatusMeta.label}
                      </span>
                    )}
                    <BookmarkButton
                      problemId={currentResult.problem.id}
                      problemTitle={currentResult.problem.title}
                      showLabel
                      className="workspace-bookmark-btn"
                    />
                  </div>
                  {bookmarkMutationError && (
                    <div className="catalog-progress-notice bookmark-error-banner" role="alert">
                      <span>{bookmarkMutationError}</span>
                      <button type="button" className="btn btn-ghost btn-sm" onClick={clearBookmarkMutationError}>
                        Dismiss
                      </button>
                    </div>
                  )}
                  <h1>{currentResult.problem.title}</h1>
                  <p className="workspace-problem-id">Problem #{currentResult.problem.id}</p>
                </div>

                <ProblemSection title="Problem description">
                  {currentResult.problem.description}
                </ProblemSection>
                <ProblemSection title="Input">{currentResult.problem.inputDescription}</ProblemSection>
                <ProblemSection title="Output">{currentResult.problem.outputDescription}</ProblemSection>

                <section className="workspace-problem-section" aria-label="Sample test cases">
                  <h2>Examples</h2>
                  {currentSamples.status === 'loading' && (
                    <p className="workspace-samples-status" role="status">
                      Loading sample test cases…
                    </p>
                  )}
                  {currentSamples.status === 'error' && (
                    <div className="workspace-samples-notice" role="status">
                      <span>{currentSamples.error} Showing problem statement sample instead.</span>
                      <button
                        type="button"
                        className="btn btn-ghost btn-sm"
                        onClick={() => setSamplesRetry((count) => count + 1)}
                      >
                        Retry
                      </button>
                    </div>
                  )}
                  {displayedSamples.samples.length === 0 && currentSamples.status !== 'loading' ? (
                    <p>No visible sample test cases provided.</p>
                  ) : (
                    <div className="workspace-samples-list">
                      {displayedSamples.samples.map((sample, index) => (
                        <div key={sample.id ?? `sample-${index + 1}`} className="workspace-sample-card">
                          <div className="workspace-sample-header">
                            <span className="workspace-sample-title">Sample {index + 1}</span>
                            <button
                              type="button"
                              className="btn btn-ghost btn-sm workspace-sample-use-btn"
                              onClick={() => handleUseSampleInput(sample.inputData)}
                            >
                              Use Input
                            </button>
                          </div>
                          <div className="workspace-sample-grid">
                            <div>
                              <span className="workspace-sample-label">Input</span>
                              <pre className="workspace-problem-code">
                                {sample.inputData === '' ? '(empty input)' : sample.inputData}
                              </pre>
                            </div>
                            <div>
                              <span className="workspace-sample-label">Expected Output</span>
                              <pre className="workspace-problem-code">
                                {sample.expectedOutput || '(empty output)'}
                              </pre>
                            </div>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </section>

                <ProblemSection title="Constraints" code>{currentResult.problem.constraints}</ProblemSection>
              </div>
            ) : leftTab === 'submissions' ? (
              <div
                role="tabpanel"
                id="workspace-tabpanel-submissions"
                aria-labelledby="workspace-tab-submissions"
              >
                <WorkspacePreviousSubmissions
                  submissions={problemSubmissions}
                  isLoading={isLoadingHistory}
                  error={historyError}
                  onRetry={() => fetchSubmissionHistory({ force: true })}
                  selectedSubmissionId={selectedPrevSubmissionId}
                  submissionDetails={prevSubmissionDetails}
                  isLoadingDetails={isLoadingPrevDetails}
                  detailsError={prevDetailsError}
                  onOpenDetails={openPrevSubmissionDetails}
                  onRetryDetails={openPrevSubmissionDetails}
                  onCloseDetails={closePrevSubmissionDetails}
                  onLoadInEditor={handleLoadSubmissionInEditor}
                  activeProblemId={problemId}
                  onNavigateSubmissionHistory={onNavigateSubmissionHistory}
                />
              </div>
            ) : (
              <div
                role="tabpanel"
                id="workspace-tabpanel-notes"
                aria-labelledby="workspace-tab-notes"
              >
                <WorkspaceProblemNotes
                  authFetch={authFetch}
                  sessionKey={sessionKey}
                  problemId={problemId}
                />
              </div>
            )}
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
                  className="btn btn-secondary btn-sm workspace-run-button workspace-run-samples-action"
                  onClick={handleRunSamples}
                  disabled={isRunningSamples}
                >
                  {isRunningSamples ? 'Running Samples' : 'Run Samples'}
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
                      onClick={() => handleUseSampleInput()}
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
                    <div className="workspace-console-mode-tabs" role="tablist" aria-label="Execution output mode">
                      <button
                        type="button"
                        role="tab"
                        aria-selected={consoleMode === 'run'}
                        className={`workspace-console-mode-tab${consoleMode === 'run' ? ' is-active' : ''}`}
                        onClick={() => setConsoleMode('run')}
                      >
                        Run Output
                      </button>
                      <button
                        type="button"
                        role="tab"
                        aria-selected={consoleMode === 'samples'}
                        className={`workspace-console-mode-tab${consoleMode === 'samples' ? ' is-active' : ''}`}
                        onClick={() => setConsoleMode('samples')}
                      >
                        Sample Tests
                      </button>
                    </div>
                    {consoleMode === 'run' && execution && (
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
                    {consoleMode === 'run' && execution?.time && (
                      <span className="workspace-console-time">{execution.time}</span>
                    )}
                    {consoleMode === 'run' && execution?.memory != null && (
                      <span className="workspace-console-memory">{formatMemoryUsage(execution.memory)}</span>
                    )}
                    {consoleMode === 'samples' && sampleRunSummary && (
                      <span className={`submission-verdict ${sampleRunSummary.overallMeta.tone}`}>
                        {sampleRunSummary.overallMeta.label}
                      </span>
                    )}
                  </div>
                  <div className="workspace-console-body">
                    {consoleMode === 'samples' ? (
                      <div className="workspace-sample-results">
                        {isRunningSamples && (
                          <p className="workspace-console-hint">
                            <span className="problems-loading-spinner workspace-run-spinner" aria-hidden="true" />
                            Running visible sample test cases…
                          </p>
                        )}
                        {!isRunningSamples && sampleRunError && (
                          <p className="workspace-console-error">{sampleRunError}</p>
                        )}
                        {!isRunningSamples && !sampleRunError && !sampleRunSummary && (
                          <p className="workspace-console-hint">
                            Click &ldquo;Run Samples&rdquo; to test your code against all visible sample test cases without creating a submission.
                          </p>
                        )}
                        {!isRunningSamples && !sampleRunError && sampleRunSummary && (
                          <>
                            <div className="workspace-sample-summary">
                              <span>
                                Passed: {sampleRunSummary.passedCount} / {sampleRunSummary.totalCount}
                              </span>
                              <span>
                                Evaluated: {sampleRunSummary.evaluatedCount} / {sampleRunSummary.totalCount}
                              </span>
                              {sampleRunSummary.skippedCount > 0 && (
                                <span className="workspace-sample-skipped-count">
                                  Skipped: {sampleRunSummary.skippedCount}
                                </span>
                              )}
                            </div>

                            {sampleRunSummary.diagnosticMessage && (
                              <p className="workspace-submission-guidance" role="note">
                                {sampleRunSummary.diagnosticMessage}
                              </p>
                            )}

                            {sampleRunSummary.compileOutput && (
                              <ConsoleOutputBlock
                                label="Compiler output"
                                tone="error"
                                text={sampleRunSummary.compileOutput}
                              />
                            )}

                            {sampleRunSummary.cases.map((sampleCase) => (
                              <details
                                key={`sample-case-${sampleCase.caseNumber}`}
                                className={`workspace-sample-case is-${sampleCase.meta.tone}`}
                                open={sampleCase.caseNumber === firstFailedSampleCase}
                              >
                                <summary className="workspace-sample-case-summary">
                                  <span className="workspace-sample-case-title">
                                    Sample {sampleCase.caseNumber}
                                  </span>
                                  <span className={`submission-verdict ${sampleCase.meta.tone}`}>
                                    {sampleCase.meta.label}
                                  </span>
                                  {sampleCase.executionTimeMs != null && (
                                    <span className="workspace-console-time">
                                      {sampleCase.executionTimeMs} ms
                                    </span>
                                  )}
                                  {sampleCase.memoryKb != null && (
                                    <span className="workspace-console-memory">
                                      {formatMemoryUsage(sampleCase.memoryKb)}
                                    </span>
                                  )}
                                </summary>
                                <div className="workspace-sample-case-body">
                                  <ConsoleOutputBlock
                                    label="Input"
                                    tone="input"
                                    text={sampleCase.inputData === '' ? '(empty input)' : sampleCase.inputData}
                                  />
                                  <div className="workspace-output-comparison-grid">
                                    <ConsoleOutputBlock
                                      label="Expected Output"
                                      tone="expected"
                                      text={sampleCase.expectedOutput || '(empty output)'}
                                    />
                                    {sampleCase.actualOutput !== null && (
                                      <ConsoleOutputBlock
                                        label="Actual Output"
                                        tone={sampleCase.passed ? 'ok' : 'error'}
                                        text={sampleCase.actualOutput || '(No output produced.)'}
                                      />
                                    )}
                                  </div>
                                  {sampleCase.stderr && (
                                    <ConsoleOutputBlock
                                      label="Standard error"
                                      tone="error"
                                      text={sampleCase.stderr}
                                    />
                                  )}
                                </div>
                              </details>
                            ))}

                            {sampleRunSummary.skippedCaseNumbers.map((caseNum) => (
                              <div key={`sample-skipped-${caseNum}`} className="workspace-sample-skipped">
                                <span>Sample {caseNum}</span>
                                <span className="submission-verdict neutral">Skipped — not run</span>
                              </div>
                            ))}
                          </>
                        )}
                      </div>
                    ) : (
                      <>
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
                            {outputComparison.showSampleOutput ? (
                              <div className="workspace-output-comparison-grid">
                                <ConsoleOutputBlock
                                  label="Your Output"
                                  tone="ok"
                                  text={execution.stdout || '(No output produced.)'}
                                />
                                <ConsoleOutputBlock
                                  label="Sample Output"
                                  tone="expected"
                                  text={typeof currentResult.problem?.sampleOutput === 'string'
                                    && currentResult.problem.sampleOutput.trim()
                                    ? currentResult.problem.sampleOutput
                                    : '(No sample output available.)'}
                                />
                              </div>
                            ) : (
                              <ConsoleOutputBlock
                                label="Your Output"
                                tone="ok"
                                text={execution.stdout || '(No output produced.)'}
                              />
                            )}
                            <p
                              className={`workspace-output-verdict ${outputComparison.tone}`}
                              role="status"
                            >
                              {outputComparison.label}
                            </p>
                            {!outputComparison.isSampleInput && (
                              <p className="workspace-console-hint">
                                Sample output comparison is skipped for custom stdin. Click &ldquo;Use sample input&rdquo; to compare against the sample.
                              </p>
                            )}
                          </>
                        )}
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
                      <span className={`run-status-pill ${getWorkspaceStatusTone(submission.status)}`}>
                        {formatVerdict(submission.status)}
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
                          Memory: {formatMemoryUsage(submission.memoryKb)}
                        </span>
                        {submissionDiagnostics?.failureLabel && (
                          <div className="workspace-submission-failure-meta">
                            <span>{submissionDiagnostics.failureLabel}</span>
                            {submissionDiagnostics.visibilityLabel && (
                              <span
                                className={`workspace-visibility-badge${submissionDiagnostics.isHidden ? ' is-hidden' : ' is-sample'}`}
                              >
                                {submissionDiagnostics.visibilityLabel}
                              </span>
                            )}
                          </div>
                        )}
                        {submissionDiagnostics?.diagnosticMessage && (
                          <p className="workspace-submission-guidance" role="note">
                            {submissionDiagnostics.diagnosticMessage}
                          </p>
                        )}
                        {submissionDiagnostics?.compileOutput && (
                          <ConsoleOutputBlock
                            label="Compiler output"
                            tone="error"
                            text={submissionDiagnostics.compileOutput}
                          />
                        )}
                        {submissionDiagnostics?.stderr && (
                          <ConsoleOutputBlock
                            label="Standard error"
                            tone="error"
                            text={submissionDiagnostics.stderr}
                          />
                        )}
                        {submissionDiagnostics?.visibleMismatch && (
                          <div className="workspace-submission-mismatch">
                            <ConsoleOutputBlock
                              label="Input"
                              tone="input"
                              text={submissionDiagnostics.visibleMismatch.input === ''
                                ? '(empty input)'
                                : submissionDiagnostics.visibleMismatch.input}
                            />
                            <div className="workspace-output-comparison-grid">
                              <ConsoleOutputBlock
                                label="Your Output"
                                tone="error"
                                text={submissionDiagnostics.visibleMismatch.actualOutput || '(No output produced.)'}
                              />
                              <ConsoleOutputBlock
                                label="Expected Output"
                                tone="expected"
                                text={submissionDiagnostics.visibleMismatch.expectedOutput || '(empty output)'}
                              />
                            </div>
                          </div>
                        )}
                        {submissionGuidance && (!submissionDiagnostics?.diagnosticMessage || submissionDiagnostics?.isHidden) && (
                          <p className="workspace-submission-guidance" role="note">
                            {submissionGuidance}
                          </p>
                        )}
                        <div className="workspace-submission-actions">
                          <button
                            type="button"
                            className="btn btn-ghost btn-sm workspace-view-attempts"
                            onClick={() => setLeftTab('submissions')}
                          >
                            View attempts →
                          </button>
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
                      </div>
                    )}
                  </div>
                </section>
                </div>
              </div>
            </div>

            <footer className="coding-workspace-editor-footer">
              <div className="workspace-footer-left">
                <span>{selectedLanguage.name}</span>
                {draftSaveStatus === 'saved' && (
                  <span className="workspace-draft-status is-saved" role="status">
                    Saved
                  </span>
                )}
                {draftSaveStatus === 'error' && (
                  <span className="workspace-draft-status is-error" role="status">
                    Not saved
                  </span>
                )}
                {draftSaveStatus === 'idle' && (
                  <span className="workspace-draft-status is-idle">
                    Starter template
                  </span>
                )}
              </div>
              <span>Ctrl + Enter runs your code</span>
            </footer>
          </section>
          </div>
        </>
      )}
    </section>
  );
}

export default CodingWorkspace;
