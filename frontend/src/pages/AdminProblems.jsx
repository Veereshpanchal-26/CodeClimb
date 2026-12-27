import { useState, useEffect, useCallback, useMemo, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import TestCaseManager from '../components/admin/TestCaseManager';
import {
  DEFAULT_PROBLEM_TOPIC,
  PROBLEM_TOPICS,
  normalizeTopic
} from '../utils/problemTopics';
import {
  getAdminProblems,
  getAdminProblemById,
  createAdminProblem,
  updateAdminProblem,
  deleteAdminProblem
} from '../services/api';

const VALID_DIFFICULTIES = ['EASY', 'MEDIUM', 'HARD'];

function normalizeDifficulty(value) {
  if (typeof value !== 'string') return '';
  return value.trim().toUpperCase();
}

const EMPTY_FORM = {
  title: '',
  difficulty: 'EASY',
  topic: DEFAULT_PROBLEM_TOPIC,
  description: '',
  inputDescription: '',
  outputDescription: '',
  sampleInput: '',
  sampleOutput: '',
  constraints: ''
};

function formatDate(dateValue) {
  if (!dateValue) return '—';
  try {
    let d;
    if (Array.isArray(dateValue)) {
      d = new Date(
        dateValue[0],
        (dateValue[1] || 1) - 1,
        dateValue[2] || 1,
        dateValue[3] || 0,
        dateValue[4] || 0
      );
    } else {
      d = new Date(dateValue);
    }
    if (Number.isNaN(d.getTime())) return String(dateValue);
    return d.toLocaleDateString('en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric'
    });
  } catch {
    return String(dateValue);
  }
}

function validateProblemForm(data) {
  const errors = {};
  if (!data.title || !data.title.trim()) {
    errors.title = 'Title is required.';
  } else if (data.title.trim().length > 200) {
    errors.title = 'Title must not exceed 200 characters.';
  }

  const normalizedDifficulty = normalizeDifficulty(data.difficulty);
  if (!normalizedDifficulty || !VALID_DIFFICULTIES.includes(normalizedDifficulty)) {
    errors.difficulty = 'Difficulty must be EASY, MEDIUM, or HARD.';
  }

  const normalizedTopic = normalizeTopic(data.topic);
  if (!normalizedTopic) {
    errors.topic = 'Please select a valid topic.';
  }

  if (!data.description || !data.description.trim()) {
    errors.description = 'Description is required.';
  } else if (data.description.length > 5000) {
    errors.description = 'Description must not exceed 5000 characters.';
  }

  if (!data.inputDescription || !data.inputDescription.trim()) {
    errors.inputDescription = 'Input description is required.';
  } else if (data.inputDescription.length > 2000) {
    errors.inputDescription = 'Input description must not exceed 2000 characters.';
  }

  if (!data.outputDescription || !data.outputDescription.trim()) {
    errors.outputDescription = 'Output description is required.';
  } else if (data.outputDescription.length > 2000) {
    errors.outputDescription = 'Output description must not exceed 2000 characters.';
  }

  if (!data.sampleInput || !data.sampleInput.trim()) {
    errors.sampleInput = 'Sample input is required.';
  } else if (data.sampleInput.length > 2000) {
    errors.sampleInput = 'Sample input must not exceed 2000 characters.';
  }

  if (!data.sampleOutput || !data.sampleOutput.trim()) {
    errors.sampleOutput = 'Sample output is required.';
  } else if (data.sampleOutput.length > 2000) {
    errors.sampleOutput = 'Sample output must not exceed 2000 characters.';
  }

  if (!data.constraints || !data.constraints.trim()) {
    errors.constraints = 'Constraints are required.';
  } else if (data.constraints.length > 1000) {
    errors.constraints = 'Constraints must not exceed 1000 characters.';
  }

  return errors;
}

export default function AdminProblems({ onNavigateDashboard, onNavigateProblem, onNavigateAdminContests }) {
  const { authFetch } = useAuth();

  // Problem list state
  const [problems, setProblems] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  // Filters & Search
  const [searchQuery, setSearchQuery] = useState('');
  const [difficultyFilter, setDifficultyFilter] = useState('ALL');

  // Modals & Active state: null | 'create' | 'edit' | 'view' | 'delete'
  const [activeModal, setActiveModal] = useState(null);
  const [selectedProblem, setSelectedProblem] = useState(null);
  const [isLoadingDetails, setIsLoadingDetails] = useState(false);

  // Form state
  const [formData, setFormData] = useState(EMPTY_FORM);
  const [formErrors, setFormErrors] = useState({});
  const [formGeneralError, setFormGeneralError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Delete state
  const [deleteError, setDeleteError] = useState('');
  const [isDeleting, setIsDeleting] = useState(false);

  // Toast / Feedback banner
  const [feedback, setFeedback] = useState(null);
  const feedbackTimeoutRef = useRef(null);

  const showFeedback = useCallback((type, message) => {
    if (feedbackTimeoutRef.current) {
      clearTimeout(feedbackTimeoutRef.current);
    }
    setFeedback({ type, message });
    feedbackTimeoutRef.current = setTimeout(() => {
      setFeedback(null);
    }, 6000);
  }, []);

  useEffect(() => {
    return () => {
      if (feedbackTimeoutRef.current) {
        clearTimeout(feedbackTimeoutRef.current);
      }
    };
  }, []);

  const refreshProblems = useCallback(() => {
    setIsLoading(true);
    setLoadError('');
    setReloadKey((prev) => prev + 1);
  }, []);

  // Fetch problems list
  useEffect(() => {
    let active = true;

    getAdminProblems(authFetch)
      .then((data) => {
        if (!active) return;
        if (!Array.isArray(data)) {
          throw new Error('The problem service returned an unexpected response format.');
        }
        setProblems(data);
        setLoadError('');
      })
      .catch((err) => {
        if (!active) return;
        setLoadError(err.message || 'Failed to load problems. Please check your connection and try again.');
      })
      .finally(() => {
        if (active) {
          setIsLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [authFetch, reloadKey]);

  // Modal close handler
  const closeModal = useCallback(() => {
    setActiveModal(null);
    setSelectedProblem(null);
    setFormData(EMPTY_FORM);
    setFormErrors({});
    setFormGeneralError('');
    setDeleteError('');
    setIsLoadingDetails(false);
  }, []);

  // Modal keyboard accessibility: Escape key closes active modal
  useEffect(() => {
    if (!activeModal) return undefined;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && !isSubmitting && !isDeleting) {
        closeModal();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [activeModal, isSubmitting, isDeleting, closeModal]);

  // Dynamic statistics
  const stats = useMemo(() => {
    const total = problems.length;
    let easy = 0;
    let medium = 0;
    let hard = 0;
    for (const p of problems) {
      const normalized = normalizeDifficulty(p?.difficulty);
      if (normalized === 'EASY') easy += 1;
      else if (normalized === 'MEDIUM') medium += 1;
      else if (normalized === 'HARD') hard += 1;
    }
    return { total, easy, medium, hard };
  }, [problems]);

  // Filtered problems
  const filteredProblems = useMemo(() => {
    const query = searchQuery.trim().toLowerCase();
    return problems.filter((p) => {
      const matchesDifficulty =
        difficultyFilter === 'ALL' ||
        normalizeDifficulty(p?.difficulty) === normalizeDifficulty(difficultyFilter);
      const matchesSearch = !query || (p.title && p.title.toLowerCase().includes(query));
      return matchesDifficulty && matchesSearch;
    });
  }, [problems, searchQuery, difficultyFilter]);

  const openCreateModal = () => {
    setFormData(EMPTY_FORM);
    setFormErrors({});
    setFormGeneralError('');
    setActiveModal('create');
  };

  const openEditModal = async (problem) => {
    setSelectedProblem(problem);
    setFormData({
      title: problem.title || '',
      difficulty: normalizeDifficulty(problem.difficulty) || 'EASY',
      topic: normalizeTopic(problem.topic) || DEFAULT_PROBLEM_TOPIC,
      description: problem.description || '',
      inputDescription: problem.inputDescription || '',
      outputDescription: problem.outputDescription || '',
      sampleInput: problem.sampleInput || '',
      sampleOutput: problem.sampleOutput || '',
      constraints: problem.constraints || ''
    });
    setFormErrors({});
    setFormGeneralError('');
    setActiveModal('edit');
    setIsLoadingDetails(true);

    try {
      const freshProblem = await getAdminProblemById(authFetch, problem.id);
      if (freshProblem && typeof freshProblem === 'object') {
        setSelectedProblem(freshProblem);
        setFormData({
          title: freshProblem.title || '',
          difficulty: normalizeDifficulty(freshProblem.difficulty) || 'EASY',
          topic: normalizeTopic(freshProblem.topic) || DEFAULT_PROBLEM_TOPIC,
          description: freshProblem.description || '',
          inputDescription: freshProblem.inputDescription || '',
          outputDescription: freshProblem.outputDescription || '',
          sampleInput: freshProblem.sampleInput || '',
          sampleOutput: freshProblem.sampleOutput || '',
          constraints: freshProblem.constraints || ''
        });
      }
    } catch (err) {
      setFormGeneralError(err.message || 'Failed to fetch the latest problem details from the server.');
    } finally {
      setIsLoadingDetails(false);
    }
  };

  const openViewModal = async (problem) => {
    setSelectedProblem(problem);
    setActiveModal('view');
    setIsLoadingDetails(true);

    try {
      const freshProblem = await getAdminProblemById(authFetch, problem.id);
      if (freshProblem && typeof freshProblem === 'object') {
        setSelectedProblem(freshProblem);
      }
    } catch {
      // Keep existing row problem if fresh fetch fails
    } finally {
      setIsLoadingDetails(false);
    }
  };

  const openDeleteModal = (problem) => {
    setSelectedProblem(problem);
    setDeleteError('');
    setActiveModal('delete');
  };

  const openTestCasesModal = (problem) => {
    setSelectedProblem(problem);
    setActiveModal('testcases');
  };

  // Form input change handler
  const handleInputChange = (field, value) => {
    setFormData((prev) => ({ ...prev, [field]: value }));
    if (formErrors[field]) {
      setFormErrors((prev) => {
        const next = { ...prev };
        delete next[field];
        return next;
      });
    }
    if (formGeneralError) {
      setFormGeneralError('');
    }
  };

  // Submit Create Problem
  const handleCreateSubmit = async (e) => {
    e.preventDefault();
    const errors = validateProblemForm(formData);
    if (Object.keys(errors).length > 0) {
      setFormErrors(errors);
      setFormGeneralError('Please correct the highlighted fields before saving.');
      return;
    }

    setIsSubmitting(true);
    setFormGeneralError('');
    try {
      const payload = {
        title: formData.title.trim(),
        difficulty: formData.difficulty,
        topic: normalizeTopic(formData.topic) || DEFAULT_PROBLEM_TOPIC,
        description: formData.description.trim(),
        inputDescription: formData.inputDescription.trim(),
        outputDescription: formData.outputDescription.trim(),
        sampleInput: formData.sampleInput.trim(),
        sampleOutput: formData.sampleOutput.trim(),
        constraints: formData.constraints.trim()
      };
      const created = await createAdminProblem(authFetch, payload);
      closeModal();
      showFeedback('success', `Problem "${created.title || payload.title}" was created successfully.`);
      refreshProblems();
    } catch (err) {
      if (err.data && err.data.fieldErrors && typeof err.data.fieldErrors === 'object') {
        setFormErrors(err.data.fieldErrors);
      }
      const msg = err.data?.message || err.message || 'Failed to create problem. Please check your input.';
      setFormGeneralError(msg);
    } finally {
      setIsSubmitting(false);
    }
  };

  // Submit Edit Problem
  const handleEditSubmit = async (e) => {
    e.preventDefault();
    if (!selectedProblem) return;

    const errors = validateProblemForm(formData);
    if (Object.keys(errors).length > 0) {
      setFormErrors(errors);
      setFormGeneralError('Please correct the highlighted fields before saving.');
      return;
    }

    setIsSubmitting(true);
    setFormGeneralError('');
    try {
      const payload = {
        title: formData.title.trim(),
        difficulty: formData.difficulty,
        topic: normalizeTopic(formData.topic) || DEFAULT_PROBLEM_TOPIC,
        description: formData.description.trim(),
        inputDescription: formData.inputDescription.trim(),
        outputDescription: formData.outputDescription.trim(),
        sampleInput: formData.sampleInput.trim(),
        sampleOutput: formData.sampleOutput.trim(),
        constraints: formData.constraints.trim()
      };
      const updated = await updateAdminProblem(authFetch, selectedProblem.id, payload);
      closeModal();
      showFeedback('success', `Problem "${updated.title || payload.title}" was updated successfully.`);
      refreshProblems();
    } catch (err) {
      if (err.data && err.data.fieldErrors && typeof err.data.fieldErrors === 'object') {
        setFormErrors(err.data.fieldErrors);
      }
      const msg = err.data?.message || err.message || 'Failed to update problem. Please check your input.';
      setFormGeneralError(msg);
    } finally {
      setIsSubmitting(false);
    }
  };

  // Submit Delete Problem
  const handleDeleteSubmit = async () => {
    if (!selectedProblem) return;

    setIsDeleting(true);
    setDeleteError('');
    try {
      await deleteAdminProblem(authFetch, selectedProblem.id);
      const deletedTitle = selectedProblem.title;
      closeModal();
      showFeedback('success', `Problem "${deletedTitle}" was deleted successfully.`);
      refreshProblems();
    } catch (err) {
      // Backend returns 409 if historical student submissions exist
      const msg = err.data?.message || err.message || 'Unable to delete problem. Server rejected the request.';
      setDeleteError(msg);
    } finally {
      setIsDeleting(false);
    }
  };

  const resetFilters = () => {
    setSearchQuery('');
    setDifficultyFilter('ALL');
  };

  return (
    <div className="admin-problems-wrapper">
      {/* Toast Feedback Notification */}
      {feedback && (
        <aside
          className={`admin-feedback-toast ${feedback.type}`}
          role="status"
          aria-live="polite"
        >
          <span className="feedback-toast-icon">
            {feedback.type === 'success' ? '✓' : '!'}
          </span>
          <span className="feedback-toast-text">{feedback.message}</span>
          <button
            type="button"
            className="feedback-toast-close"
            onClick={() => setFeedback(null)}
            aria-label="Dismiss notification"
          >
            ✕
          </button>
        </aside>
      )}

      <div className="admin-problems-container">
        {/* Header Section */}
        <header className="admin-header-row">
          <div className="admin-header-meta">
            <div className="admin-badge-pill">
              <span className="admin-badge-icon">🛡️</span>
              <span>ADMINISTRATIVE CONSOLE</span>
            </div>
            <h1 className="admin-page-title">Problem Management</h1>
            <p className="admin-page-description">
              Create, organize, and manage coding challenges on CodeClimb.
            </p>
          </div>
          <div className="admin-header-actions">
            {onNavigateAdminContests && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={onNavigateAdminContests}
                title="Manage Coding Contests"
              >
                🏆 Contests
              </button>
            )}
            {onNavigateDashboard && (
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={onNavigateDashboard}
                title="Return to Student Dashboard"
              >
                Dashboard
              </button>
            )}
            <button
              type="button"
              className="btn btn-primary btn-sm admin-create-btn"
              onClick={openCreateModal}
            >
              <span className="btn-icon">+</span>
              <span>Add New Problem</span>
            </button>
          </div>
        </header>

        {/* Dynamic Summary Cards */}
        <section className="dashboard-kpi-grid admin-kpi-grid" aria-label="Problem Statistics">
          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Total Problems</span>
              <div className="kpi-icon icon-violet">∑</div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value">{stats.total}</span>
              <span className="kpi-value-target">published</span>
            </div>
          </div>

          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Easy Problems</span>
              <div className="kpi-icon icon-emerald">🟢</div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value">{stats.easy}</span>
              <span className="kpi-value-target">
                {stats.total > 0 ? `${Math.round((stats.easy / stats.total) * 100)}%` : '0%'}
              </span>
            </div>
          </div>

          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Medium Problems</span>
              <div className="kpi-icon icon-amber">🟡</div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value">{stats.medium}</span>
              <span className="kpi-value-target">
                {stats.total > 0 ? `${Math.round((stats.medium / stats.total) * 100)}%` : '0%'}
              </span>
            </div>
          </div>

          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Hard Problems</span>
              <div className="kpi-icon icon-rose">🔴</div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value">{stats.hard}</span>
              <span className="kpi-value-target">
                {stats.total > 0 ? `${Math.round((stats.hard / stats.total) * 100)}%` : '0%'}
              </span>
            </div>
          </div>
        </section>

        {/* Filter and Search Bar */}
        <section className="admin-filter-bar">
          <div className="admin-search-wrapper">
            <span className="admin-search-icon" aria-hidden="true">🔍</span>
            <input
              type="text"
              className="admin-search-input"
              placeholder="Search problems by title..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              aria-label="Search problems by title"
            />
            {searchQuery && (
              <button
                type="button"
                className="admin-search-clear"
                onClick={() => setSearchQuery('')}
                aria-label="Clear search"
              >
                ✕
              </button>
            )}
          </div>

          <div className="admin-difficulty-pills" role="radiogroup" aria-label="Filter by difficulty">
            {['ALL', 'EASY', 'MEDIUM', 'HARD'].map((diff) => (
              <button
                key={diff}
                type="button"
                className={`admin-diff-filter-btn ${difficultyFilter === diff ? 'active' : ''}`}
                onClick={() => setDifficultyFilter(diff)}
                role="radio"
                aria-checked={difficultyFilter === diff}
              >
                {diff === 'ALL' ? 'All Difficulties' : diff}
              </button>
            ))}
          </div>

          <div className="admin-filter-count">
            Showing <strong>{filteredProblems.length}</strong> of <strong>{problems.length}</strong> problems
          </div>
        </section>

        {/* Main Problems Table Card */}
        <section className="admin-table-card">
          {isLoading && (
            <div className="admin-state-message" role="status" aria-live="polite">
              <span className="dashboard-spinner" aria-hidden="true" />
              <span>Loading coding problems from server...</span>
            </div>
          )}

          {loadError && !isLoading && (
            <div className="admin-state-error" role="alert">
              <span className="admin-state-icon">!</span>
              <h3>Unable to Load Problems</h3>
              <p>{loadError}</p>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={refreshProblems}
              >
                Retry Request
              </button>
            </div>
          )}

          {!isLoading && !loadError && problems.length === 0 && (
            <div className="admin-empty-state">
              <span className="admin-empty-icon" aria-hidden="true">📝</span>
              <h3>No Coding Problems Yet</h3>
              <p>Your problem catalog is currently empty. Get started by creating your first challenge.</p>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={openCreateModal}
              >
                + Create First Problem
              </button>
            </div>
          )}

          {!isLoading && !loadError && problems.length > 0 && filteredProblems.length === 0 && (
            <div className="admin-empty-state">
              <span className="admin-empty-icon" aria-hidden="true">🔍</span>
              <h3>No Matching Problems</h3>
              <p>No problems match your current search and difficulty filters.</p>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={resetFilters}
              >
                Reset Filters
              </button>
            </div>
          )}

          {!isLoading && !loadError && filteredProblems.length > 0 && (
            <div className="admin-table-container">
              <table className="admin-problems-table">
                <thead>
                  <tr>
                    <th style={{ width: '80px' }}>ID</th>
                    <th>Problem Title</th>
                    <th style={{ width: '150px' }}>Topic</th>
                    <th style={{ width: '130px' }}>Difficulty</th>
                    <th style={{ width: '150px' }}>Created Date</th>
                    <th style={{ width: '310px', textAlign: 'right' }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredProblems.map((p) => {
                    const diffClass = String(p.difficulty || '').toLowerCase();
                    const topicLabel = p.topic || DEFAULT_PROBLEM_TOPIC;
                    return (
                      <tr key={p.id} className="admin-table-row">
                        <td className="cell-id">
                          <span className="problem-id-tag">#{p.id}</span>
                        </td>
                        <td className="cell-title">
                          <button
                            type="button"
                            className="problem-title-btn"
                            onClick={() => openViewModal(p)}
                            title="Inspect full problem specification"
                          >
                            {p.title}
                          </button>
                        </td>
                        <td className="cell-topic">
                          <span className="topic-pill">{topicLabel}</span>
                        </td>
                        <td className="cell-diff">
                          <span className={`diff-pill ${diffClass}`}>
                            {p.difficulty}
                          </span>
                        </td>
                        <td className="cell-date">
                          <time>{formatDate(p.createdAt)}</time>
                        </td>
                        <td className="cell-actions">
                          <div className="admin-action-group">
                            <button
                              type="button"
                              className="admin-action-btn action-testcases"
                              onClick={() => openTestCasesModal(p)}
                              title="Manage test cases for this problem"
                            >
                              Test Cases
                            </button>
                            <button
                              type="button"
                              className="admin-action-btn action-view"
                              onClick={() => openViewModal(p)}
                              title="View full specification"
                            >
                              View
                            </button>
                            <button
                              type="button"
                              className="admin-action-btn action-edit"
                              onClick={() => openEditModal(p)}
                              title="Edit problem details"
                            >
                              Edit
                            </button>
                            <button
                              type="button"
                              className="admin-action-btn action-delete"
                              onClick={() => openDeleteModal(p)}
                              title="Delete this problem"
                            >
                              Delete
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>

      {/* CREATE / EDIT PROBLEM MODAL */}
      {(activeModal === 'create' || activeModal === 'edit') && (
        <div
          className="admin-modal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget && !isSubmitting) closeModal();
          }}
        >
          <div
            className="admin-modal-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="admin-form-modal-title"
          >
            <div className="admin-modal-header">
              <div>
                <span className="admin-modal-subtitle">
                  {activeModal === 'create' ? 'NEW CHALLENGE' : `EDIT PROBLEM #${selectedProblem?.id}`}
                </span>
                <h2 id="admin-form-modal-title" className="admin-modal-title">
                  {activeModal === 'create' ? 'Create Coding Problem' : 'Edit Problem Specification'}
                </h2>
              </div>
              <button
                type="button"
                className="admin-modal-close"
                onClick={closeModal}
                disabled={isSubmitting}
                aria-label="Close dialog"
              >
                ✕
              </button>
            </div>

            {isLoadingDetails && (
              <div className="admin-modal-loading">
                <span className="dashboard-spinner" aria-hidden="true" />
                <span>Loading latest problem values...</span>
              </div>
            )}

            <form
              onSubmit={activeModal === 'create' ? handleCreateSubmit : handleEditSubmit}
              className="admin-modal-form"
              noValidate
            >
              {formGeneralError && (
                <div className="admin-form-alert error" role="alert">
                  <span className="alert-icon">⚠️</span>
                  <span>{formGeneralError}</span>
                </div>
              )}

              {/* Title & Difficulty Row */}
              <div className="form-grid-2">
                <div className="form-group">
                  <label htmlFor="problem-title" className="form-label">
                    Problem Title <span className="required-star">*</span>
                  </label>
                  <input
                    id="problem-title"
                    type="text"
                    className={`form-input ${formErrors.title ? 'input-error' : ''}`}
                    placeholder="e.g. Two Sum, Valid Palindrome"
                    value={formData.title}
                    maxLength={200}
                    disabled={isSubmitting}
                    onChange={(e) => handleInputChange('title', e.target.value)}
                    required
                  />
                  <div className="form-helper-row">
                    {formErrors.title ? (
                      <span className="form-field-error">{formErrors.title}</span>
                    ) : (
                      <span className="form-field-hint">Max 200 characters. Must be unique.</span>
                    )}
                    <span className="char-count">{formData.title.length}/200</span>
                  </div>
                </div>

                <div className="form-group">
                  <label htmlFor="problem-difficulty" className="form-label">
                    Difficulty Level <span className="required-star">*</span>
                  </label>
                  <select
                    id="problem-difficulty"
                    className={`form-input form-select ${formErrors.difficulty ? 'input-error' : ''}`}
                    value={formData.difficulty}
                    disabled={isSubmitting}
                    onChange={(e) => handleInputChange('difficulty', e.target.value)}
                    required
                  >
                    <option value="EASY">EASY (Green)</option>
                    <option value="MEDIUM">MEDIUM (Yellow/Amber)</option>
                    <option value="HARD">HARD (Red)</option>
                  </select>
                  {formErrors.difficulty && (
                    <span className="form-field-error">{formErrors.difficulty}</span>
                  )}
                </div>
              </div>

              {/* Topic Selection */}
              <div className="form-group">
                <label htmlFor="problem-topic" className="form-label">
                  Topic <span className="required-star">*</span>
                </label>
                <select
                  id="problem-topic"
                  className={`form-input form-select ${formErrors.topic ? 'input-error' : ''}`}
                  value={formData.topic}
                  disabled={isSubmitting}
                  onChange={(e) => handleInputChange('topic', e.target.value)}
                  required
                >
                  {PROBLEM_TOPICS.map((topic) => (
                    <option key={topic} value={topic}>{topic}</option>
                  ))}
                </select>
                {formErrors.topic && (
                  <span className="form-field-error">{formErrors.topic}</span>
                )}
              </div>

              {/* Description */}
              <div className="form-group">
                <label htmlFor="problem-description" className="form-label">
                  Problem Description <span className="required-star">*</span>
                </label>
                <textarea
                  id="problem-description"
                  className={`form-input form-textarea ${formErrors.description ? 'input-error' : ''}`}
                  rows={5}
                  placeholder="Clearly describe the problem statement, context, and expectations..."
                  value={formData.description}
                  maxLength={5000}
                  disabled={isSubmitting}
                  onChange={(e) => handleInputChange('description', e.target.value)}
                  required
                />
                <div className="form-helper-row">
                  {formErrors.description ? (
                    <span className="form-field-error">{formErrors.description}</span>
                  ) : (
                    <span className="form-field-hint">Preserves line breaks and markdown format.</span>
                  )}
                  <span className="char-count">{formData.description.length}/5000</span>
                </div>
              </div>

              {/* Input & Output Descriptions */}
              <div className="form-grid-2">
                <div className="form-group">
                  <label htmlFor="problem-input-desc" className="form-label">
                    Input Format <span className="required-star">*</span>
                  </label>
                  <textarea
                    id="problem-input-desc"
                    className={`form-input form-textarea ${formErrors.inputDescription ? 'input-error' : ''}`}
                    rows={3}
                    placeholder="e.g. First line contains integer N..."
                    value={formData.inputDescription}
                    maxLength={2000}
                    disabled={isSubmitting}
                    onChange={(e) => handleInputChange('inputDescription', e.target.value)}
                    required
                  />
                  <div className="form-helper-row">
                    {formErrors.inputDescription ? (
                      <span className="form-field-error">{formErrors.inputDescription}</span>
                    ) : (
                      <span className="form-field-hint">Input specifications.</span>
                    )}
                    <span className="char-count">{formData.inputDescription.length}/2000</span>
                  </div>
                </div>

                <div className="form-group">
                  <label htmlFor="problem-output-desc" className="form-label">
                    Output Format <span className="required-star">*</span>
                  </label>
                  <textarea
                    id="problem-output-desc"
                    className={`form-input form-textarea ${formErrors.outputDescription ? 'input-error' : ''}`}
                    rows={3}
                    placeholder="e.g. Print the calculated sum on a single line..."
                    value={formData.outputDescription}
                    maxLength={2000}
                    disabled={isSubmitting}
                    onChange={(e) => handleInputChange('outputDescription', e.target.value)}
                    required
                  />
                  <div className="form-helper-row">
                    {formErrors.outputDescription ? (
                      <span className="form-field-error">{formErrors.outputDescription}</span>
                    ) : (
                      <span className="form-field-hint">Output specifications.</span>
                    )}
                    <span className="char-count">{formData.outputDescription.length}/2000</span>
                  </div>
                </div>
              </div>

              {/* Sample Input & Sample Output */}
              <div className="form-grid-2">
                <div className="form-group">
                  <label htmlFor="problem-sample-in" className="form-label">
                    Sample Input <span className="required-star">*</span>
                  </label>
                  <textarea
                    id="problem-sample-in"
                    className={`form-input form-textarea font-mono ${formErrors.sampleInput ? 'input-error' : ''}`}
                    rows={4}
                    placeholder="e.g. 4&#10;2 7 11 15&#10;9"
                    value={formData.sampleInput}
                    maxLength={2000}
                    disabled={isSubmitting}
                    onChange={(e) => handleInputChange('sampleInput', e.target.value)}
                    required
                  />
                  <div className="form-helper-row">
                    {formErrors.sampleInput ? (
                      <span className="form-field-error">{formErrors.sampleInput}</span>
                    ) : (
                      <span className="form-field-hint">Raw sample standard input.</span>
                    )}
                    <span className="char-count">{formData.sampleInput.length}/2000</span>
                  </div>
                </div>

                <div className="form-group">
                  <label htmlFor="problem-sample-out" className="form-label">
                    Sample Output <span className="required-star">*</span>
                  </label>
                  <textarea
                    id="problem-sample-out"
                    className={`form-input form-textarea font-mono ${formErrors.sampleOutput ? 'input-error' : ''}`}
                    rows={4}
                    placeholder="e.g. 0 1"
                    value={formData.sampleOutput}
                    maxLength={2000}
                    disabled={isSubmitting}
                    onChange={(e) => handleInputChange('sampleOutput', e.target.value)}
                    required
                  />
                  <div className="form-helper-row">
                    {formErrors.sampleOutput ? (
                      <span className="form-field-error">{formErrors.sampleOutput}</span>
                    ) : (
                      <span className="form-field-hint">Expected sample standard output.</span>
                    )}
                    <span className="char-count">{formData.sampleOutput.length}/2000</span>
                  </div>
                </div>
              </div>

              {/* Constraints */}
              <div className="form-group">
                <label htmlFor="problem-constraints" className="form-label">
                  Constraints <span className="required-star">*</span>
                </label>
                <textarea
                  id="problem-constraints"
                  className={`form-input form-textarea ${formErrors.constraints ? 'input-error' : ''}`}
                  rows={3}
                  placeholder="e.g. 2 <= nums.length <= 10^4&#10;-10^9 <= nums[i] <= 10^9"
                  value={formData.constraints}
                  maxLength={1000}
                  disabled={isSubmitting}
                  onChange={(e) => handleInputChange('constraints', e.target.value)}
                  required
                />
                <div className="form-helper-row">
                  {formErrors.constraints ? (
                    <span className="form-field-error">{formErrors.constraints}</span>
                  ) : (
                    <span className="form-field-hint">Input boundaries, types, and resource limits.</span>
                  )}
                  <span className="char-count">{formData.constraints.length}/1000</span>
                </div>
              </div>

              {/* Modal Footer Actions */}
              <div className="admin-modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={closeModal}
                  disabled={isSubmitting}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn btn-primary btn-sm"
                  disabled={isSubmitting}
                >
                  {isSubmitting ? (
                    <>
                      <span className="dashboard-spinner" aria-hidden="true" />
                      <span>{activeModal === 'create' ? 'Creating...' : 'Saving...'}</span>
                    </>
                  ) : (
                    <span>{activeModal === 'create' ? 'Create Problem' : 'Save Changes'}</span>
                  )}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* VIEW PROBLEM DETAILS MODAL */}
      {activeModal === 'view' && selectedProblem && (
        <div
          className="admin-modal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget) closeModal();
          }}
        >
          <div
            className="admin-modal-dialog admin-view-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="admin-view-modal-title"
          >
            <div className="admin-modal-header">
              <div>
                <div className="admin-view-meta-badges">
                  <span className="problem-id-tag">#{selectedProblem.id}</span>
                  <span className={`diff-pill ${String(selectedProblem.difficulty || '').toLowerCase()}`}>
                    {selectedProblem.difficulty}
                  </span>
                  <span className="topic-pill">
                    {selectedProblem.topic || DEFAULT_PROBLEM_TOPIC}
                  </span>
                  <span className="admin-created-badge">
                    Created: {formatDate(selectedProblem.createdAt)}
                  </span>
                </div>
                <h2 id="admin-view-modal-title" className="admin-modal-title">
                  {selectedProblem.title}
                </h2>
              </div>
              <button
                type="button"
                className="admin-modal-close"
                onClick={closeModal}
                aria-label="Close dialog"
              >
                ✕
              </button>
            </div>

            <div className="admin-view-body">
              {/* Description */}
              <section className="admin-view-section">
                <h4 className="admin-section-subtitle">Description</h4>
                <div className="admin-preformatted-text">
                  {selectedProblem.description || 'No description provided.'}
                </div>
              </section>

              {/* Format Row */}
              <div className="admin-view-grid-2">
                <section className="admin-view-section">
                  <h4 className="admin-section-subtitle">Input Format</h4>
                  <div className="admin-preformatted-text">
                    {selectedProblem.inputDescription || 'None'}
                  </div>
                </section>
                <section className="admin-view-section">
                  <h4 className="admin-section-subtitle">Output Format</h4>
                  <div className="admin-preformatted-text">
                    {selectedProblem.outputDescription || 'None'}
                  </div>
                </section>
              </div>

              {/* Sample In / Out */}
              <div className="admin-view-grid-2">
                <section className="admin-view-section">
                  <h4 className="admin-section-subtitle">Sample Input</h4>
                  <pre className="admin-code-block font-mono">
                    {selectedProblem.sampleInput || 'None'}
                  </pre>
                </section>
                <section className="admin-view-section">
                  <h4 className="admin-section-subtitle">Sample Output</h4>
                  <pre className="admin-code-block font-mono">
                    {selectedProblem.sampleOutput || 'None'}
                  </pre>
                </section>
              </div>

              {/* Constraints */}
              <section className="admin-view-section">
                <h4 className="admin-section-subtitle">Constraints</h4>
                <div className="admin-constraints-box font-mono">
                  {selectedProblem.constraints || 'None'}
                </div>
              </section>
            </div>

            <div className="admin-modal-footer">
              <div className="admin-view-footer-left">
                {onNavigateProblem && (
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    onClick={() => {
                      closeModal();
                      onNavigateProblem(selectedProblem.id);
                    }}
                  >
                    View in Student Catalog →
                  </button>
                )}
              </div>
              <div className="admin-view-footer-right">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={closeModal}
                >
                  Close
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={() => openTestCasesModal(selectedProblem)}
                  title="Manage test cases for this problem"
                >
                  Manage Test Cases
                </button>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={() => openEditModal(selectedProblem)}
                >
                  Edit Problem
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* DELETE CONFIRMATION MODAL */}
      {activeModal === 'delete' && selectedProblem && (
        <div
          className="admin-modal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget && !isDeleting) closeModal();
          }}
        >
          <div
            className="admin-modal-dialog admin-delete-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="admin-delete-modal-title"
          >
            <div className="admin-delete-header">
              <span className="admin-delete-warning-icon">⚠️</span>
              <h2 id="admin-delete-modal-title" className="admin-modal-title">
                Confirm Problem Deletion
              </h2>
            </div>

            <div className="admin-delete-body">
              <p>
                Are you sure you want to permanently delete{' '}
                <strong style={{ color: '#ffffff' }}>"{selectedProblem.title}"</strong> (Problem #{selectedProblem.id})?
              </p>
              <div className="admin-delete-notice">
                <span className="notice-icon">🛡️</span>
                <span>
                  <strong>Safety Constraint:</strong> This action cannot be undone. If historical student submissions exist for this problem, the backend server will reject this deletion to safeguard submission records and student statistics.
                </span>
              </div>

              {deleteError && (
                <div className="admin-form-alert error" role="alert">
                  <span className="alert-icon">🚫</span>
                  <span>{deleteError}</span>
                </div>
              )}
            </div>

            <div className="admin-modal-footer">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={closeModal}
                disabled={isDeleting}
              >
                Cancel
              </button>
              <button
                type="button"
                className="btn btn-sm admin-danger-btn"
                onClick={handleDeleteSubmit}
                disabled={isDeleting}
              >
                {isDeleting ? (
                  <>
                    <span className="dashboard-spinner" aria-hidden="true" />
                    <span>Deleting...</span>
                  </>
                ) : (
                  <span>Delete Problem</span>
                )}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* TEST CASE MANAGEMENT MODAL */}
      {activeModal === 'testcases' && selectedProblem && (
        <TestCaseManager
          problem={selectedProblem}
          onClose={closeModal}
          onFeedback={showFeedback}
        />
      )}
    </div>
  );
}
