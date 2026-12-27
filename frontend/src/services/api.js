/**
 * CodeClimb API Service Utility
 * 
 * Centralized, secure HTTP request client for CodeClimb backend REST APIs.
 * 
 * Features:
 * 1. Base URL configuration (defaults to http://localhost:8080).
 * 2. Authenticated request helper: Automatically attaches "Authorization: Bearer <token>"
 *    when an in-memory JWT token is provided.
 * 3. Safe error handling: Normalizes backend validation and authentication error responses
 *    without leaking secrets, raw tokens, or stack traces.
 * 4. Token security: Tokens are kept strictly in memory; never printed to console logs.
 */

export const API_BASE_URL = 
  (typeof import.meta !== 'undefined' && import.meta.env && import.meta.env.VITE_API_BASE_URL) ||
  'http://localhost:8080';

/**
 * Executes an HTTP request against the CodeClimb backend.
 * 
 * @param {string} endpoint - API path (e.g. "/api/student/me") or absolute URL.
 * @param {RequestInit} [options={}] - Standard fetch options (method, body, headers, etc.).
 * @param {string|null} [token=null] - In-memory JWT token (never logged).
 * @returns {Promise<any>} Parsed JSON response from backend.
 * @throws {Error} Structured error containing { status, message, data }.
 */
export async function apiRequest(endpoint, options = {}, token = null) {
  const url = endpoint.startsWith('http://') || endpoint.startsWith('https://')
    ? endpoint
    : `${API_BASE_URL}${endpoint.startsWith('/') ? endpoint : `/${endpoint}`}`;

  // Build request headers safely
  const headers = {
    'Accept': 'application/json',
    ...(options.body && typeof options.body === 'string' ? { 'Content-Type': 'application/json' } : {}),
    ...options.headers
  };

  // Automatically attach Bearer token if provided
  if (token && typeof token === 'string' && token.trim().length > 0) {
    headers['Authorization'] = `Bearer ${token.trim()}`;
  }

  let response;
  try {
    response = await fetch(url, {
      ...options,
      headers
    });
  } catch (networkError) {
    const isAborted = networkError?.name === 'AbortError';
    const error = new Error(isAborted
      ? 'The request was cancelled.'
      : 'Unable to reach the CodeClimb backend. Check your connection and try again.');
    error.status = 0;
    error.isAborted = isAborted;
    error.isNetworkError = !isAborted;
    throw error;
  }

  // Handle HTTP 204 No Content immediately without attempting to parse an empty body
  if (response.status === 204) {
    return null;
  }

  // Parse JSON response if present
  let data = null;
  let invalidJson = false;
  const contentType = response.headers.get('content-type') || '';
  const isJsonResponse = contentType.toLowerCase().includes('json');
  if (isJsonResponse) {
    try {
      data = await response.json();
    } catch {
      invalidJson = true;
    }
  }

  // Handle HTTP error statuses (4xx, 5xx)
  if (!response.ok) {
    let errorMessage = 'An unexpected error occurred. Please try again.';

    if (data && typeof data === 'object') {
      if (typeof data.message === 'string' && data.message.trim().length > 0) {
        errorMessage = data.message;
      } else if (typeof data.error === 'string' && data.error.trim().length > 0) {
        errorMessage = data.error;
      } else if (response.status === 401) {
        errorMessage = 'Authentication required. Your session may have expired.';
      } else if (response.status === 403) {
        errorMessage = 'Access denied. You do not have permission to view this resource.';
      } else if (response.status === 404) {
        errorMessage = 'The requested resource was not found.';
      } else if (response.status >= 500) {
        errorMessage = 'Internal server error. Please try again later.';
      } else if (invalidJson || !isJsonResponse) {
        errorMessage = `The server returned an unexpected response (HTTP ${response.status}). Please try again.`;
      }
    } else if (response.status === 401) {
      errorMessage = 'Authentication required. Your session may have expired.';
    } else if (response.status === 403) {
      errorMessage = 'Access denied. You do not have permission to view this resource.';
    } else if (response.status === 404) {
      errorMessage = 'The requested resource was not found.';
    } else if (response.status >= 500) {
      errorMessage = 'Internal server error. Please try again later.';
    } else if (invalidJson || !isJsonResponse) {
      errorMessage = `The server returned an unexpected response (HTTP ${response.status}). Please try again.`;
    }

    const error = new Error(errorMessage);
    error.status = response.status;
    error.data = data;
    throw error;
  }

  if (contentType.toLowerCase().startsWith('image/')) {
    return response.blob();
  }

  return data;
}

/**
 * Retrieves the currently authenticated student's profile from the backend.
 * 
 * Endpoint: GET /api/student/me
 * Header: Authorization: Bearer <token>
 * 
 * @param {string} token - Current in-memory JWT token.
 * @returns {Promise<Object>} Safe student profile { id, fullName, email, username, role, createdAt }.
 */
export async function getStudentProfile(token) {
  if (!token) {
    const error = new Error('Authentication required. No access token provided.');
    error.status = 401;
    throw error;
  }

  return apiRequest('/api/student/me', {
    method: 'GET'
  }, token);
}

/**
 * Retrieves the authenticated student's dashboard statistics from the backend.
 * 
 * Endpoint: GET /api/student/dashboard-stats
 * Header: Authorization: Bearer <token>
 * 
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @returns {Promise<Object>} StudentDashboardStatsResponse object.
 */
export function getStudentDashboardStats(authFetchOrToken) {
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/student/dashboard-stats', {
    method: 'GET'
  });
}

/**
 * Updates editable profile fields (fullName and email) for the authenticated student.
 *
 * Endpoint: PUT /api/student/me
 *
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {{ fullName: string, email: string }} profileData
 * @returns {Promise<Object>} Updated UserResponse object.
 */
export function updateStudentProfile(authFetchOrToken, profileData) {
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/student/me', {
    method: 'PUT',
    body: JSON.stringify({
      fullName: profileData.fullName,
      email: profileData.email
    })
  });
}

/**
 * Uploads or replaces the authenticated student's profile photo.
 *
 * Endpoint: POST /api/student/me/photo
 *
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {File} file
 * @returns {Promise<Object>} Updated UserResponse object.
 */
export function uploadStudentPhoto(authFetchOrToken, file) {
  const formData = new FormData();
  formData.append('file', file);
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/student/me/photo', {
    method: 'POST',
    body: formData
  });
}

/**
 * Removes the authenticated student's profile photo.
 *
 * Endpoint: DELETE /api/student/me/photo
 *
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @returns {Promise<Object>} Updated UserResponse object.
 */
export function removeStudentPhoto(authFetchOrToken) {
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/student/me/photo', {
    method: 'DELETE'
  });
}

/**
 * Changes the password for the currently authenticated student.
 *
 * Endpoint: PUT /api/student/me/password
 *
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {{ currentPassword: string, newPassword: string, confirmPassword: string }} passwordData
 * @returns {Promise<Object>} Safe UserResponse object (no password hashes).
 */
export function changeStudentPassword(authFetchOrToken, passwordData) {
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/student/me/password', {
    method: 'PUT',
    body: JSON.stringify({
      currentPassword: passwordData.currentPassword,
      newPassword: passwordData.newPassword,
      confirmPassword: passwordData.confirmPassword
    })
  });
}

/**
 * Retrieves the authenticated student's submissions using the existing authFetch
 * wrapper so token attachment and session-expiration handling remain centralized.
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @returns {Promise<Array<Object>>}
 */
export function getSubmissionHistory(authFetch) {
  return authFetch('/api/submissions', { method: 'GET' });
}

/**
 * Retrieves an authenticated student's owned submission details.
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @param {number|string} submissionId
 * @returns {Promise<Object>}
 */
export function getSubmissionDetails(authFetch, submissionId) {
  return authFetch(`/api/submissions/${encodeURIComponent(submissionId)}`, { method: 'GET' });
}

/**
 * Retrieves all problems bookmarked by the currently authenticated student.
 *
 * Endpoint: GET /api/student/bookmarks
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @returns {Promise<Array<Object>>}
 */
export function getStudentBookmarks(authFetch) {
  return authFetch('/api/student/bookmarks', { method: 'GET' });
}

/**
 * Bookmarks a problem for the currently authenticated student (idempotent).
 *
 * Endpoint: POST /api/student/bookmarks/{problemId}
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @param {number|string} problemId
 * @returns {Promise<Object>}
 */
export function addStudentBookmark(authFetch, problemId) {
  return authFetch(`/api/student/bookmarks/${encodeURIComponent(problemId)}`, {
    method: 'POST'
  });
}

/**
 * Removes a bookmarked problem for the currently authenticated student (idempotent).
 *
 * Endpoint: DELETE /api/student/bookmarks/{problemId}
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @param {number|string} problemId
 * @returns {Promise<null>}
 */
export function removeStudentBookmark(authFetch, problemId) {
  return authFetch(`/api/student/bookmarks/${encodeURIComponent(problemId)}`, {
    method: 'DELETE'
  });
}

/**
 * Checks whether a problem is bookmarked by the currently authenticated student.
 *
 * Endpoint: GET /api/student/bookmarks/{problemId}/status
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @param {number|string} problemId
 * @returns {Promise<{ problemId: number, bookmarked: boolean }>}
 */
export function getStudentBookmarkStatus(authFetch, problemId) {
  return authFetch(`/api/student/bookmarks/${encodeURIComponent(problemId)}/status`, {
    method: 'GET'
  });
}

/**
 * Retrieves the full DSA Learning Roadmap and progress for the authenticated student.
 * Endpoint: GET /api/student/roadmap
 */
export function getStudentRoadmap(authFetch) {
  return authFetch('/api/student/roadmap', { method: 'GET' });
}

/**
 * Retrieves only the lightweight roadmap progress summary for the authenticated student.
 * Endpoint: GET /api/student/roadmap/progress
 */
export function getStudentRoadmapProgress(authFetch) {
  return authFetch('/api/student/roadmap/progress', { method: 'GET' });
}

/**
 * Marks a roadmap step complete (idempotent, prerequisite-checked server-side).
 * Endpoint: POST /api/student/roadmap/steps/{stepId}/complete
 */
export function completeRoadmapStep(authFetch, stepId) {
  return authFetch(`/api/student/roadmap/steps/${encodeURIComponent(stepId)}/complete`, {
    method: 'POST'
  });
}

/**
 * Unmarks a roadmap step complete (idempotent).
 * Endpoint: DELETE /api/student/roadmap/steps/{stepId}/complete
 */
export function uncompleteRoadmapStep(authFetch, stepId) {
  return authFetch(`/api/student/roadmap/steps/${encodeURIComponent(stepId)}/complete`, {
    method: 'DELETE'
  });
}

/**
 * Resets all roadmap completion records for the authenticated student (idempotent).
 * Endpoint: DELETE /api/student/roadmap/progress
 */
export function resetRoadmapProgress(authFetch) {
  return authFetch('/api/student/roadmap/progress', { method: 'DELETE' });
}

/**
 * Retrieves the Coding Activity Calendar for the authenticated student and selected year.
 * Endpoint: GET /api/student/activity-calendar?year=2026
 */
export function getStudentActivityCalendar(authFetch, year) {
  const numericYear = Number(year);
  const query = Number.isInteger(numericYear) && numericYear > 0
    ? `?year=${encodeURIComponent(numericYear)}`
    : '';
  return authFetch(`/api/student/activity-calendar${query}`, { method: 'GET' });
}

/**
 * Retrieves the paginated Student Leaderboard (ROLE_STUDENT only, public-safe fields).
 * Endpoint: GET /api/student/leaderboard?page=0&size=20
 */
export function getStudentLeaderboard(authFetch, { page = 0, size = 20 } = {}) {
  const safePage = Number.isInteger(Number(page)) && Number(page) >= 0 ? Number(page) : 0;
  const safeSize = Number.isInteger(Number(size)) && Number(size) >= 1 ? Number(size) : 20;
  return authFetch(`/api/student/leaderboard?page=${safePage}&size=${safeSize}`, { method: 'GET' });
}

/**
 * Retrieves the authenticated student's own rank summary.
 * Endpoint: GET /api/student/leaderboard/me
 */
export function getStudentLeaderboardMe(authFetch) {
  return authFetch('/api/student/leaderboard/me', { method: 'GET' });
}

/**
 * Retrieves all private notes belonging to the authenticated student.
 * Endpoint: GET /api/student/notes
 */
export function getStudentNotes(authFetch) {
  return authFetch('/api/student/notes', { method: 'GET' });
}

/**
 * Retrieves all achievements, earned/locked lists, and summary counts for the authenticated student.
 * Endpoint: GET /api/student/achievements
 */
export function getStudentAchievements(authFetch) {
  return authFetch('/api/student/achievements', { method: 'GET' });
}

/**
 * Retrieves only the lightweight achievement summary counts for the authenticated student.
 * Endpoint: GET /api/student/achievements/summary
 */
export function getStudentAchievementsSummary(authFetch) {
  return authFetch('/api/student/achievements/summary', { method: 'GET' });
}

/**
 * Retrieves achievement progress entries for the authenticated student.
 * Endpoint: GET /api/student/achievements/progress
 */
export function getStudentAchievementsProgress(authFetch) {
  return authFetch('/api/student/achievements/progress', { method: 'GET' });
}

/* ==========================================================================
   CODING CONTESTS — ADMIN & STUDENT API
   ========================================================================== */

export function getAdminContests(authFetch) {
  return authFetch('/api/admin/contests', { method: 'GET' });
}

export function getAdminContestById(authFetch, contestId) {
  return authFetch(`/api/admin/contests/${encodeURIComponent(contestId)}`, { method: 'GET' });
}

export function createAdminContest(authFetch, payload) {
  return authFetch('/api/admin/contests', {
    method: 'POST',
    body: JSON.stringify(payload)
  });
}

export function updateAdminContest(authFetch, contestId, payload) {
  return authFetch(`/api/admin/contests/${encodeURIComponent(contestId)}`, {
    method: 'PUT',
    body: JSON.stringify(payload)
  });
}

export function publishAdminContest(authFetch, contestId) {
  return authFetch(`/api/admin/contests/${encodeURIComponent(contestId)}/publish`, {
    method: 'POST'
  });
}

export function cancelAdminContest(authFetch, contestId) {
  return authFetch(`/api/admin/contests/${encodeURIComponent(contestId)}/cancel`, {
    method: 'POST'
  });
}

export function getAdminContestRegistrations(authFetch, contestId) {
  return authFetch(`/api/admin/contests/${encodeURIComponent(contestId)}/registrations`, {
    method: 'GET'
  });
}

export function getAdminContestLeaderboard(authFetch, contestId) {
  return authFetch(`/api/admin/contests/${encodeURIComponent(contestId)}/leaderboard`, {
    method: 'GET'
  });
}

export function getStudentContests(authFetch) {
  return authFetch('/api/student/contests', { method: 'GET' });
}

export function getStudentContestById(authFetch, contestId) {
  return authFetch(`/api/student/contests/${encodeURIComponent(contestId)}`, { method: 'GET' });
}

export function registerStudentContest(authFetch, contestId) {
  return authFetch(`/api/student/contests/${encodeURIComponent(contestId)}/register`, {
    method: 'POST'
  });
}

export function unregisterStudentContest(authFetch, contestId) {
  return authFetch(`/api/student/contests/${encodeURIComponent(contestId)}/register`, {
    method: 'DELETE'
  });
}

export function submitContestSolution(authFetch, contestId, payload) {
  return authFetch(`/api/student/contests/${encodeURIComponent(contestId)}/submit`, {
    method: 'POST',
    body: JSON.stringify(payload)
  });
}

export function getMyContestSubmissions(authFetch, contestId) {
  return authFetch(`/api/student/contests/${encodeURIComponent(contestId)}/submissions`, {
    method: 'GET'
  });
}

export function getStudentContestLeaderboard(authFetch, contestId) {
  return authFetch(`/api/student/contests/${encodeURIComponent(contestId)}/leaderboard`, {
    method: 'GET'
  });
}

/**
 * Retrieves the authenticated student's private note for a specific problem (null on HTTP 204).
 * Endpoint: GET /api/student/notes/{problemId}
 */
export function getStudentNote(authFetch, problemId) {
  return authFetch(`/api/student/notes/${encodeURIComponent(problemId)}`, { method: 'GET' });
}

/**
 * Creates or updates the authenticated student's private note for a problem.
 * Endpoint: PUT /api/student/notes/{problemId}
 */
export function saveStudentNote(authFetch, problemId, content) {
  return authFetch(`/api/student/notes/${encodeURIComponent(problemId)}`, {
    method: 'PUT',
    body: JSON.stringify({ content })
  });
}

/**
 * Deletes the authenticated student's private note for a problem (idempotent).
 * Endpoint: DELETE /api/student/notes/{problemId}
 */
export function deleteStudentNote(authFetch, problemId) {
  return authFetch(`/api/student/notes/${encodeURIComponent(problemId)}`, {
    method: 'DELETE'
  });
}

/**
 * Retrieves visible sample test cases for a problem (never returns hidden tests).
 *
 * Endpoint: GET /api/problems/{id}/samples
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @param {number|string} problemId
 * @returns {Promise<Array<Object>>}
 */
export function getProblemSamples(authFetch, problemId) {
  return authFetch(`/api/problems/${encodeURIComponent(problemId)}/samples`, { method: 'GET' });
}

/**
 * Executes code sequentially against a problem's visible sample test cases without
 * creating a submission record.
 *
 * Endpoint: POST /api/problems/{id}/run-samples
 *
 * @param {(endpoint: string, options?: RequestInit) => Promise<any>} authFetch
 * @param {number|string} problemId
 * @param {{ language: string, sourceCode: string }} payload
 * @returns {Promise<Object>}
 */
export function runProblemSamples(authFetch, problemId, { language, sourceCode }) {
  return authFetch(`/api/problems/${encodeURIComponent(problemId)}/run-samples`, {
    method: 'POST',
    body: JSON.stringify({ language, sourceCode })
  });
}

/**
 * Authenticates a student via email/username and password.
 * 
 * Endpoint: POST /api/auth/login
 * 
 * @param {Object} credentials - { emailOrUsername, password }
 * @returns {Promise<Object>} Backend login response { token, tokenType, user, message }
 */
export async function loginStudent(credentials) {
  return apiRequest('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(credentials)
  });
}

/**
 * Registers a new student account.
 * 
 * Endpoint: POST /api/auth/register
 * 
 * @param {Object} registrationData - { fullName, email, username, password, confirmPassword }
 * @returns {Promise<Object>} Backend registration response (UserResponse)
 */
export async function registerStudent(registrationData) {
  return apiRequest('/api/auth/register', {
    method: 'POST',
    body: JSON.stringify(registrationData)
  });
}

/**
 * Internal helper to dispatch authenticated requests using either an authFetch
 * function wrapper (from AuthContext) or a raw in-memory JWT token string.
 *
 * @private
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} clientOrToken
 * @param {string} endpoint
 * @param {RequestInit} [options={}]
 * @returns {Promise<any>}
 */
function dispatchAuthenticatedRequest(clientOrToken, endpoint, options = {}) {
  if (typeof clientOrToken === 'function') {
    return clientOrToken(endpoint, options);
  }
  return apiRequest(endpoint, options, clientOrToken);
}

/**
 * Retrieves all coding problems for administrative management.
 * 
 * Endpoint: GET /api/admin/problems
 * 
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @returns {Promise<Array<Object>>} List of ProblemResponse objects.
 */
export function getAdminProblems(authFetchOrToken) {
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/admin/problems', {
    method: 'GET'
  });
}

/**
 * Retrieves a single problem by ID for administrative review or editing.
 * 
 * Endpoint: GET /api/admin/problems/{id}
 * 
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {number|string} id - Problem ID.
 * @returns {Promise<Object>} ProblemResponse object.
 */
export function getAdminProblemById(authFetchOrToken, id) {
  return dispatchAuthenticatedRequest(authFetchOrToken, `/api/admin/problems/${encodeURIComponent(id)}`, {
    method: 'GET'
  });
}

/**
 * Creates a new coding problem via the administrator API.
 * 
 * Endpoint: POST /api/admin/problems
 * 
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {Object} problemData - ProblemRequest payload { title, difficulty, description, inputDescription, outputDescription, sampleInput, sampleOutput, constraints }
 * @returns {Promise<Object>} Created ProblemResponse object.
 */
export function createAdminProblem(authFetchOrToken, problemData) {
  return dispatchAuthenticatedRequest(authFetchOrToken, '/api/admin/problems', {
    method: 'POST',
    body: JSON.stringify(problemData)
  });
}

/**
 * Updates an existing coding problem via the administrator API.
 * 
 * Endpoint: PUT /api/admin/problems/{id}
 * 
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {number|string} id - Problem ID.
 * @param {Object} problemData - ProblemRequest payload with updated fields.
 * @returns {Promise<Object>} Updated ProblemResponse object.
 */
export function updateAdminProblem(authFetchOrToken, id, problemData) {
  return dispatchAuthenticatedRequest(authFetchOrToken, `/api/admin/problems/${encodeURIComponent(id)}`, {
    method: 'PUT',
    body: JSON.stringify(problemData)
  });
}

/**
 * Safely deletes a problem by ID via the administrator API.
 * Handles HTTP 204 No Content without error (returns null).
 * 
 * Endpoint: DELETE /api/admin/problems/{id}
 * 
 * @param {((endpoint: string, options?: RequestInit) => Promise<any>)|string} authFetchOrToken
 * @param {number|string} id - Problem ID.
 * @returns {Promise<null>} Resolves null on successful deletion.
 */
export function deleteAdminProblem(authFetchOrToken, id) {
  return dispatchAuthenticatedRequest(authFetchOrToken, `/api/admin/problems/${encodeURIComponent(id)}`, {
    method: 'DELETE'
  });
}

/**
 * Checks whether an argument represents an authenticated client (e.g. authFetch function)
 * or a raw JWT token string.
 *
 * @private
 * @param {any} val
 * @returns {boolean}
 */
function isAuthClientOrToken(val) {
  return typeof val === 'function' || (typeof val === 'string' && val.includes('.') && !/^\d+$/.test(val));
}

/**
 * Retrieves all test cases (both sample and hidden) for a specific problem.
 * 
 * Endpoint: GET /api/admin/problems/{problemId}/test-cases
 * 
 * Accepts flexible argument ordering:
 * - getAdminTestCases(problemId)
 * - getAdminTestCases(problemId, authFetchOrToken)
 * - getAdminTestCases(authFetchOrToken, problemId)
 * 
 * @param {number|string|Function} arg1 - Problem ID or authFetch/token.
 * @param {Function|string|number} [arg2] - authFetch/token or Problem ID.
 * @returns {Promise<Array<Object>>} List of TestCaseResponse objects.
 */
export function getAdminTestCases(arg1, arg2) {
  let problemId;
  let clientOrToken;

  if (isAuthClientOrToken(arg1)) {
    clientOrToken = arg1;
    problemId = arg2;
  } else {
    problemId = arg1;
    clientOrToken = arg2;
  }

  return dispatchAuthenticatedRequest(
    clientOrToken,
    `/api/admin/problems/${encodeURIComponent(problemId)}/test-cases`,
    { method: 'GET' }
  );
}

/**
 * Retrieves a single test case by ID and problem ID.
 * 
 * Endpoint: GET /api/admin/problems/{problemId}/test-cases/{testCaseId}
 * 
 * Accepts flexible argument ordering:
 * - getAdminTestCaseById(problemId, testCaseId)
 * - getAdminTestCaseById(problemId, testCaseId, authFetchOrToken)
 * - getAdminTestCaseById(authFetchOrToken, problemId, testCaseId)
 * 
 * @param {number|string|Function} arg1 - Problem ID or authFetch/token.
 * @param {number|string} arg2 - TestCase ID (or Problem ID if authFetch is first).
 * @param {Function|string|number} [arg3] - authFetch/token or TestCase ID.
 * @returns {Promise<Object>} TestCaseResponse object.
 */
export function getAdminTestCaseById(arg1, arg2, arg3) {
  let clientOrToken;
  let problemId;
  let testCaseId;

  if (isAuthClientOrToken(arg1)) {
    clientOrToken = arg1;
    problemId = arg2;
    testCaseId = arg3;
  } else {
    problemId = arg1;
    testCaseId = arg2;
    clientOrToken = arg3;
  }

  return dispatchAuthenticatedRequest(
    clientOrToken,
    `/api/admin/problems/${encodeURIComponent(problemId)}/test-cases/${encodeURIComponent(testCaseId)}`,
    { method: 'GET' }
  );
}

/**
 * Creates a new test case for a problem.
 * Preserves multiline input and expected output strings exactly.
 * 
 * Endpoint: POST /api/admin/problems/{problemId}/test-cases
 * 
 * Accepts flexible argument ordering:
 * - createAdminTestCase(problemId, testCaseData)
 * - createAdminTestCase(problemId, testCaseData, authFetchOrToken)
 * - createAdminTestCase(authFetchOrToken, problemId, testCaseData)
 * 
 * @param {number|string|Function} arg1 - Problem ID or authFetch/token.
 * @param {Object|number|string} arg2 - TestCaseRequest payload or Problem ID.
 * @param {Function|string|Object} [arg3] - authFetch/token or TestCaseRequest payload.
 * @returns {Promise<Object>} Created TestCaseResponse object.
 */
export function createAdminTestCase(arg1, arg2, arg3) {
  let clientOrToken;
  let problemId;
  let testCaseData;

  if (isAuthClientOrToken(arg1)) {
    clientOrToken = arg1;
    problemId = arg2;
    testCaseData = arg3;
  } else {
    problemId = arg1;
    testCaseData = arg2;
    clientOrToken = arg3;
  }

  return dispatchAuthenticatedRequest(
    clientOrToken,
    `/api/admin/problems/${encodeURIComponent(problemId)}/test-cases`,
    {
      method: 'POST',
      body: JSON.stringify(testCaseData)
    }
  );
}

/**
 * Updates an existing test case for a problem.
 * Preserves multiline input and expected output strings exactly.
 * 
 * Endpoint: PUT /api/admin/problems/{problemId}/test-cases/{testCaseId}
 * 
 * Accepts flexible argument ordering:
 * - updateAdminTestCase(problemId, testCaseId, testCaseData)
 * - updateAdminTestCase(problemId, testCaseId, testCaseData, authFetchOrToken)
 * - updateAdminTestCase(authFetchOrToken, problemId, testCaseId, testCaseData)
 * 
 * @param {number|string|Function} arg1 - Problem ID or authFetch/token.
 * @param {number|string} arg2 - TestCase ID (or Problem ID if authFetch is first).
 * @param {Object|number|string} arg3 - TestCaseRequest payload (or TestCase ID).
 * @param {Function|string|Object} [arg4] - authFetch/token (or TestCaseRequest payload).
 * @returns {Promise<Object>} Updated TestCaseResponse object.
 */
export function updateAdminTestCase(arg1, arg2, arg3, arg4) {
  let clientOrToken;
  let problemId;
  let testCaseId;
  let testCaseData;

  if (isAuthClientOrToken(arg1)) {
    clientOrToken = arg1;
    problemId = arg2;
    testCaseId = arg3;
    testCaseData = arg4;
  } else {
    problemId = arg1;
    testCaseId = arg2;
    testCaseData = arg3;
    clientOrToken = arg4;
  }

  return dispatchAuthenticatedRequest(
    clientOrToken,
    `/api/admin/problems/${encodeURIComponent(problemId)}/test-cases/${encodeURIComponent(testCaseId)}`,
    {
      method: 'PUT',
      body: JSON.stringify(testCaseData)
    }
  );
}

/**
 * Safely deletes a test case for a problem.
 * Correctly handles HTTP 204 No Content without attempting JSON parsing (resolves null).
 * 
 * Endpoint: DELETE /api/admin/problems/{problemId}/test-cases/{testCaseId}
 * 
 * Accepts flexible argument ordering:
 * - deleteAdminTestCase(problemId, testCaseId)
 * - deleteAdminTestCase(problemId, testCaseId, authFetchOrToken)
 * - deleteAdminTestCase(authFetchOrToken, problemId, testCaseId)
 * 
 * @param {number|string|Function} arg1 - Problem ID or authFetch/token.
 * @param {number|string} arg2 - TestCase ID (or Problem ID if authFetch is first).
 * @param {Function|string|number} [arg3] - authFetch/token or TestCase ID.
 * @returns {Promise<null>} Resolves null on successful deletion.
 */
export function deleteAdminTestCase(arg1, arg2, arg3) {
  let clientOrToken;
  let problemId;
  let testCaseId;

  if (isAuthClientOrToken(arg1)) {
    clientOrToken = arg1;
    problemId = arg2;
    testCaseId = arg3;
  } else {
    problemId = arg1;
    testCaseId = arg2;
    clientOrToken = arg3;
  }

  return dispatchAuthenticatedRequest(
    clientOrToken,
    `/api/admin/problems/${encodeURIComponent(problemId)}/test-cases/${encodeURIComponent(testCaseId)}`,
    {
      method: 'DELETE'
    }
  );
}

