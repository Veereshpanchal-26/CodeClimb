import { useState, useEffect, useCallback, useMemo } from 'react';
import { useAuth } from '../../context/AuthContext';
import {
  getAdminTestCases,
  createAdminTestCase,
  updateAdminTestCase,
  deleteAdminTestCase
} from '../../services/api';

const EMPTY_FORM = {
  inputData: '',
  expectedOutput: '',
  hidden: false,
  sortOrder: 0
};

export default function TestCaseManager({ problem, onClose, onFeedback }) {
  const { authFetch } = useAuth();

  // Test cases data & loading states
  const [testCases, setTestCases] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  // Sub-modal states: null | 'add' | 'edit' | 'delete' | 'inspect'
  const [activeSubModal, setActiveSubModal] = useState(null);
  const [activeTestCase, setActiveTestCase] = useState(null);

  // Form states
  const [formData, setFormData] = useState(EMPTY_FORM);
  const [formErrors, setFormErrors] = useState({});
  const [formGeneralError, setFormGeneralError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Delete state
  const [isDeleting, setIsDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState('');

  // Local feedback banner inside modal
  const [localFeedback, setLocalFeedback] = useState(null);

  // Copy-to-clipboard state
  const [copiedKey, setCopiedKey] = useState(null);

  const showLocalFeedback = useCallback((type, message) => {
    setLocalFeedback({ type, message });
    if (onFeedback) {
      onFeedback(type, message);
    }
  }, [onFeedback]);

  const problemId = problem?.id;

  // Fetch all test cases for current problem
  const fetchTestCases = useCallback(async (isRefresh = false) => {
    if (!problemId) return;
    if (isRefresh) {
      setIsLoading(true);
    }
    setLoadError('');

    try {
      const data = await getAdminTestCases(authFetch, problemId);
      if (Array.isArray(data)) {
        // Sort by sortOrder asc, then id asc
        const sorted = [...data].sort((a, b) => {
          if (a.sortOrder !== b.sortOrder) {
            return (a.sortOrder ?? 0) - (b.sortOrder ?? 0);
          }
          return (a.id ?? 0) - (b.id ?? 0);
        });
        setTestCases(sorted);
      } else {
        setTestCases([]);
      }
    } catch (err) {
      setLoadError(err.message || 'Failed to load test cases for this problem.');
    } finally {
      setIsLoading(false);
    }
  }, [authFetch, problemId]);

  useEffect(() => {
    fetchTestCases(true);
  }, [fetchTestCases]);

  // Statistics calculation
  const stats = useMemo(() => {
    const total = testCases.length;
    const sample = testCases.filter((tc) => !tc.hidden).length;
    const hidden = testCases.filter((tc) => tc.hidden).length;
    return { total, sample, hidden };
  }, [testCases]);

  // Sub-modal openers
  const openAddModal = () => {
    setFormData({
      inputData: '',
      expectedOutput: '',
      hidden: false,
      sortOrder: testCases.length
    });
    setFormErrors({});
    setFormGeneralError('');
    setActiveTestCase(null);
    setActiveSubModal('add');
  };

  const openEditModal = (tc) => {
    setFormData({
      inputData: tc.inputData ?? '',
      expectedOutput: tc.expectedOutput ?? '',
      hidden: Boolean(tc.hidden),
      sortOrder: tc.sortOrder ?? 0
    });
    setFormErrors({});
    setFormGeneralError('');
    setActiveTestCase(tc);
    setActiveSubModal('edit');
  };

  const openDeleteModal = (tc) => {
    setDeleteError('');
    setActiveTestCase(tc);
    setActiveSubModal('delete');
  };

  const openInspectModal = (tc) => {
    setActiveTestCase(tc);
    setActiveSubModal('inspect');
  };

  const closeSubModal = () => {
    if (isSubmitting || isDeleting) return;
    setActiveSubModal(null);
    setActiveTestCase(null);
    setFormErrors({});
    setFormGeneralError('');
    setDeleteError('');
  };

  // Form input validation
  const validateForm = () => {
    const errors = {};
    if (!formData.inputData || !formData.inputData.trim()) {
      errors.inputData = 'Input data is required.';
    }
    if (!formData.expectedOutput || !formData.expectedOutput.trim()) {
      errors.expectedOutput = 'Expected output is required.';
    }
    if (formData.sortOrder === '' || formData.sortOrder === null || formData.sortOrder === undefined) {
      errors.sortOrder = 'Sort order is required.';
    } else {
      const order = Number(formData.sortOrder);
      if (!Number.isInteger(order) || order < 0) {
        errors.sortOrder = 'Sort order must be a non-negative integer (>= 0).';
      }
    }
    return errors;
  };

  // Handle Form Submission (Add or Edit)
  const handleFormSubmit = async (e) => {
    e.preventDefault();
    setFormGeneralError('');

    const errors = validateForm();
    if (Object.keys(errors).length > 0) {
      setFormErrors(errors);
      return;
    }
    setFormErrors({});
    setIsSubmitting(true);

    const payload = {
      inputData: formData.inputData,
      expectedOutput: formData.expectedOutput,
      hidden: Boolean(formData.hidden),
      sortOrder: Number(formData.sortOrder)
    };

    try {
      if (activeSubModal === 'add') {
        const created = await createAdminTestCase(authFetch, problem.id, payload);
        closeSubModal();
        showLocalFeedback('success', `Test case #${created.id} (${created.hidden ? 'Hidden' : 'Sample'}) created successfully.`);
        await fetchTestCases(false);
      } else if (activeSubModal === 'edit' && activeTestCase) {
        const updated = await updateAdminTestCase(authFetch, problem.id, activeTestCase.id, payload);
        closeSubModal();
        showLocalFeedback('success', `Test case #${updated.id} (${updated.hidden ? 'Hidden' : 'Sample'}) updated successfully.`);
        await fetchTestCases(false);
      }
    } catch (err) {
      setFormGeneralError(err.message || 'An error occurred while saving the test case. Please check your inputs.');
    } finally {
      setIsSubmitting(false);
    }
  };

  // Handle Test Case Deletion
  const handleDeleteSubmit = async () => {
    if (!activeTestCase || !problem?.id) return;
    setIsDeleting(true);
    setDeleteError('');

    try {
      await deleteAdminTestCase(authFetch, problem.id, activeTestCase.id);
      const deletedId = activeTestCase.id;
      const wasHidden = activeTestCase.hidden;
      closeSubModal();
      showLocalFeedback('success', `Test case #${deletedId} (${wasHidden ? 'Hidden' : 'Sample'}) deleted successfully.`);
      await fetchTestCases(false);
    } catch (err) {
      setDeleteError(err.message || 'Failed to delete test case. Please try again.');
    } finally {
      setIsDeleting(false);
    }
  };

  const copyToClipboard = async (text, key) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedKey(key);
      setTimeout(() => setCopiedKey(null), 2000);
    } catch {
      // Fallback
      setCopiedKey(null);
    }
  };

  return (
    <div
      className="admin-modal-backdrop"
      onMouseDown={(e) => {
        if (e.target === e.currentTarget && !activeSubModal) {
          onClose();
        }
      }}
    >
      <div
        className="admin-modal-dialog admin-testcase-dialog"
        role="dialog"
        aria-modal="true"
        aria-labelledby="testcase-manager-title"
      >
        {/* Modal Header */}
        <div className="admin-modal-header">
          <div>
            <div className="admin-badge-row">
              <span className="admin-modal-subtitle">
                TEST CASE MANAGEMENT • PROBLEM #{problem.id}
              </span>
              <span className={`diff-pill ${String(problem.difficulty || '').toLowerCase()}`}>
                {problem.difficulty}
              </span>
            </div>
            <h2 id="testcase-manager-title" className="admin-modal-title">
              {problem.title}
            </h2>
          </div>
          <button
            type="button"
            className="admin-modal-close"
            onClick={onClose}
            aria-label="Close test case manager"
          >
            ✕
          </button>
        </div>

        {/* Local Feedback Notice */}
        {localFeedback && (
          <div className={`admin-testcase-feedback ${localFeedback.type}`} role="status">
            <span className="feedback-icon">{localFeedback.type === 'success' ? '✓' : '!'}</span>
            <span className="feedback-text">{localFeedback.message}</span>
            <button
              type="button"
              className="feedback-dismiss"
              onClick={() => setLocalFeedback(null)}
              aria-label="Dismiss message"
            >
              ✕
            </button>
          </div>
        )}

        {/* Action & Stats Toolbar */}
        <div className="admin-testcase-toolbar">
          <div className="testcase-stats-pills">
            <div className="testcase-stat-pill">
              <span className="stat-label">Total Cases:</span>
              <span className="stat-count">{stats.total}</span>
            </div>
            <div className="testcase-stat-pill pill-sample">
              <span className="stat-indicator sample-dot" />
              <span className="stat-label">Sample:</span>
              <span className="stat-count">{stats.sample}</span>
            </div>
            <div className="testcase-stat-pill pill-hidden">
              <span className="stat-indicator hidden-dot" />
              <span className="stat-label">Hidden:</span>
              <span className="stat-count">{stats.hidden}</span>
            </div>
          </div>

          <div className="testcase-toolbar-actions">
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={() => fetchTestCases(true)}
              disabled={isLoading}
              title="Reload test cases from server"
            >
              <span>↻</span>
              <span>Refresh</span>
            </button>
            <button
              type="button"
              className="btn btn-primary btn-sm testcase-add-btn"
              onClick={openAddModal}
            >
              <span className="btn-icon">+</span>
              <span>Add Test Case</span>
            </button>
          </div>
        </div>

        {/* Test Cases Content Area */}
        <div className="admin-testcase-body">
          {isLoading ? (
            <div className="admin-state-message">
              <span className="dashboard-spinner" aria-hidden="true" />
              <span>Loading problem test cases...</span>
            </div>
          ) : loadError ? (
            <div className="admin-state-error">
              <div className="error-icon-box">⚠️</div>
              <h3>Failed to Load Test Cases</h3>
              <p>{loadError}</p>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                onClick={() => fetchTestCases(true)}
              >
                Retry
              </button>
            </div>
          ) : testCases.length === 0 ? (
            <div className="admin-empty-state">
              <div className="admin-empty-icon">🧪</div>
              <h3>No Test Cases Configured</h3>
              <p>
                This problem currently has no test cases. Add sample test cases to guide students, or hidden test cases to validate execution submissions.
              </p>
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={openAddModal}
              >
                + Add First Test Case
              </button>
            </div>
          ) : (
            <div className="admin-testcase-table-wrapper">
              <table className="admin-testcase-table">
                <thead>
                  <tr>
                    <th style={{ width: '70px' }}>ID</th>
                    <th style={{ width: '100px' }}>Type</th>
                    <th style={{ width: '80px' }}>Order</th>
                    <th>Input Data</th>
                    <th>Expected Output</th>
                    <th style={{ width: '170px', textAlign: 'right' }}>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {testCases.map((tc) => (
                    <tr key={tc.id} className="testcase-table-row">
                      <td className="cell-id">
                        <span className="testcase-id-tag">#{tc.id}</span>
                      </td>
                      <td className="cell-type">
                        {tc.hidden ? (
                          <span className="testcase-badge hidden" title="Private test case for submission evaluation">
                            🔒 Hidden
                          </span>
                        ) : (
                          <span className="testcase-badge sample" title="Public sample visible to students">
                            👁️ Sample
                          </span>
                        )}
                      </td>
                      <td className="cell-order">
                        <span className="testcase-order-tag">#{tc.sortOrder}</span>
                      </td>
                      <td className="cell-code">
                        <div className="testcase-snippet-container">
                          <pre className="testcase-code-snippet font-mono">{tc.inputData}</pre>
                          <button
                            type="button"
                            className="testcase-inspect-link"
                            onClick={() => openInspectModal(tc)}
                            title="Inspect full test case content"
                          >
                            Inspect
                          </button>
                        </div>
                      </td>
                      <td className="cell-code">
                        <div className="testcase-snippet-container">
                          <pre className="testcase-code-snippet font-mono">{tc.expectedOutput}</pre>
                          <button
                            type="button"
                            className="testcase-inspect-link"
                            onClick={() => openInspectModal(tc)}
                            title="Inspect full test case content"
                          >
                            Inspect
                          </button>
                        </div>
                      </td>
                      <td className="cell-actions">
                        <div className="admin-action-group">
                          <button
                            type="button"
                            className="admin-action-btn action-view"
                            onClick={() => openInspectModal(tc)}
                            title="View full input and expected output"
                          >
                            View
                          </button>
                          <button
                            type="button"
                            className="admin-action-btn action-edit"
                            onClick={() => openEditModal(tc)}
                            title="Edit test case"
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="admin-action-btn action-delete"
                            onClick={() => openDeleteModal(tc)}
                            title="Delete test case"
                          >
                            Delete
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {/* Modal Footer */}
        <div className="admin-modal-footer">
          <div className="testcase-footer-meta">
            <span className="footer-meta-tip">
              💡 <strong>Tip:</strong> Sample test cases (Sample) are shown in problem statements. Hidden test cases (Hidden) are strictly evaluated during submission grading.
            </span>
          </div>
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            onClick={onClose}
          >
            Close
          </button>
        </div>
      </div>

      {/* SUB-MODAL: ADD / EDIT TEST CASE */}
      {(activeSubModal === 'add' || activeSubModal === 'edit') && (
        <div
          className="admin-submodal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget && !isSubmitting) closeSubModal();
          }}
        >
          <div
            className="admin-modal-dialog admin-testcase-form-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="testcase-form-title"
          >
            <div className="admin-modal-header">
              <div>
                <span className="admin-modal-subtitle">
                  {activeSubModal === 'add' ? 'NEW TEST CASE' : `EDIT TEST CASE #${activeTestCase?.id}`}
                </span>
                <h3 id="testcase-form-title" className="admin-modal-title">
                  {activeSubModal === 'add' ? 'Add Test Case' : `Edit Test Case #${activeTestCase?.id}`}
                </h3>
              </div>
              <button
                type="button"
                className="admin-modal-close"
                onClick={closeSubModal}
                disabled={isSubmitting}
                aria-label="Close form"
              >
                ✕
              </button>
            </div>

            <form onSubmit={handleFormSubmit} className="admin-modal-form" noValidate>
              {formGeneralError && (
                <div className="admin-form-alert error" role="alert">
                  <span className="alert-icon">⚠️</span>
                  <span>{formGeneralError}</span>
                </div>
              )}

              {/* Type and Sort Order Row */}
              <div className="form-grid-2">
                <div className="form-group">
                  <label className="form-label">
                    Visibility / Test Case Type <span className="required-star">*</span>
                  </label>
                  <div className="testcase-type-selector">
                    <label className={`type-option ${!formData.hidden ? 'selected' : ''}`}>
                      <input
                        type="radio"
                        name="testCaseType"
                        checked={!formData.hidden}
                        onChange={() => setFormData((prev) => ({ ...prev, hidden: false }))}
                        disabled={isSubmitting}
                      />
                      <div className="type-option-content">
                        <span className="type-option-title">👁️ Sample Test Case</span>
                        <span className="type-option-desc">Visible to students in the problem description</span>
                      </div>
                    </label>

                    <label className={`type-option ${formData.hidden ? 'selected' : ''}`}>
                      <input
                        type="radio"
                        name="testCaseType"
                        checked={formData.hidden}
                        onChange={() => setFormData((prev) => ({ ...prev, hidden: true }))}
                        disabled={isSubmitting}
                      />
                      <div className="type-option-content">
                        <span className="type-option-title">🔒 Hidden Test Case</span>
                        <span className="type-option-desc">Protected evaluation case; never shown to students</span>
                      </div>
                    </label>
                  </div>
                </div>

                <div className="form-group">
                  <label htmlFor="testcase-sort-order" className="form-label">
                    Execution Sort Order <span className="required-star">*</span>
                  </label>
                  <input
                    id="testcase-sort-order"
                    type="number"
                    min="0"
                    step="1"
                    className={`form-input ${formErrors.sortOrder ? 'input-error' : ''}`}
                    value={formData.sortOrder}
                    disabled={isSubmitting}
                    onChange={(e) => setFormData((prev) => ({ ...prev, sortOrder: e.target.value }))}
                    required
                  />
                  <div className="form-helper-row">
                    {formErrors.sortOrder ? (
                      <span className="form-field-error">{formErrors.sortOrder}</span>
                    ) : (
                      <span className="form-field-hint">Non-negative integer. Evaluated ascending (0, 1, 2...).</span>
                    )}
                  </div>
                </div>
              </div>

              {/* Input Data Textarea */}
              <div className="form-group">
                <div className="form-label-row">
                  <label htmlFor="testcase-input-data" className="form-label">
                    Input Data (stdin) <span className="required-star">*</span>
                  </label>
                  <span className="form-badge-hint">Preserves newlines & whitespace</span>
                </div>
                <textarea
                  id="testcase-input-data"
                  className={`form-input form-textarea font-mono ${formErrors.inputData ? 'input-error' : ''}`}
                  rows={5}
                  placeholder={"e.g. 5\n10 20 30 40 50"}
                  value={formData.inputData}
                  disabled={isSubmitting}
                  onChange={(e) => setFormData((prev) => ({ ...prev, inputData: e.target.value }))}
                  required
                />
                <div className="form-helper-row">
                  {formErrors.inputData ? (
                    <span className="form-field-error">{formErrors.inputData}</span>
                  ) : (
                    <span className="form-field-hint">Exact stdin string passed to the running student code.</span>
                  )}
                  <span className="char-count">{formData.inputData.length} chars</span>
                </div>
              </div>

              {/* Expected Output Textarea */}
              <div className="form-group">
                <div className="form-label-row">
                  <label htmlFor="testcase-expected-output" className="form-label">
                    Expected Output (stdout) <span className="required-star">*</span>
                  </label>
                  <span className="form-badge-hint">Preserves newlines & whitespace</span>
                </div>
                <textarea
                  id="testcase-expected-output"
                  className={`form-input form-textarea font-mono ${formErrors.expectedOutput ? 'input-error' : ''}`}
                  rows={5}
                  placeholder={"e.g. 150"}
                  value={formData.expectedOutput}
                  disabled={isSubmitting}
                  onChange={(e) => setFormData((prev) => ({ ...prev, expectedOutput: e.target.value }))}
                  required
                />
                <div className="form-helper-row">
                  {formErrors.expectedOutput ? (
                    <span className="form-field-error">{formErrors.expectedOutput}</span>
                  ) : (
                    <span className="form-field-hint">Expected stdout to match against student execution output.</span>
                  )}
                  <span className="char-count">{formData.expectedOutput.length} chars</span>
                </div>
              </div>

              <div className="admin-modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={closeSubModal}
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
                      <span>Saving...</span>
                    </>
                  ) : (
                    <span>{activeSubModal === 'add' ? 'Create Test Case' : 'Save Changes'}</span>
                  )}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* SUB-MODAL: INSPECT TEST CASE */}
      {activeSubModal === 'inspect' && activeTestCase && (
        <div
          className="admin-submodal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget) closeSubModal();
          }}
        >
          <div
            className="admin-modal-dialog admin-inspect-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="inspect-dialog-title"
          >
            <div className="admin-modal-header">
              <div>
                <span className="admin-modal-subtitle">
                  TEST CASE #{activeTestCase.id} DETAILS • PROBLEM #{problem.id}
                </span>
                <h3 id="inspect-dialog-title" className="admin-modal-title">
                  {activeTestCase.hidden ? '🔒 Hidden Test Case' : '👁️ Sample Test Case'} (Sort Order: #{activeTestCase.sortOrder})
                </h3>
              </div>
              <button
                type="button"
                className="admin-modal-close"
                onClick={closeSubModal}
                aria-label="Close inspector"
              >
                ✕
              </button>
            </div>

            <div className="admin-inspect-body">
              <section className="inspect-section">
                <div className="inspect-header-row">
                  <h4 className="inspect-title">Input Data (stdin)</h4>
                  <button
                    type="button"
                    className="btn btn-ghost btn-xs"
                    onClick={() => copyToClipboard(activeTestCase.inputData, 'input')}
                  >
                    {copiedKey === 'input' ? '✓ Copied' : 'Copy Input'}
                  </button>
                </div>
                <pre className="inspect-code-block font-mono">
                  {activeTestCase.inputData || '(empty)'}
                </pre>
              </section>

              <section className="inspect-section">
                <div className="inspect-header-row">
                  <h4 className="inspect-title">Expected Output (stdout)</h4>
                  <button
                    type="button"
                    className="btn btn-ghost btn-xs"
                    onClick={() => copyToClipboard(activeTestCase.expectedOutput, 'output')}
                  >
                    {copiedKey === 'output' ? '✓ Copied' : 'Copy Output'}
                  </button>
                </div>
                <pre className="inspect-code-block font-mono">
                  {activeTestCase.expectedOutput || '(empty)'}
                </pre>
              </section>
            </div>

            <div className="admin-modal-footer">
              <div className="inspect-footer-left">
                <span className="inspect-id-hint">ID: #{activeTestCase.id}</span>
              </div>
              <div className="inspect-footer-right">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  onClick={closeSubModal}
                >
                  Close
                </button>
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  onClick={() => openEditModal(activeTestCase)}
                >
                  Edit This Test Case
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* SUB-MODAL: DELETE TEST CASE CONFIRMATION */}
      {activeSubModal === 'delete' && activeTestCase && (
        <div
          className="admin-submodal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget && !isDeleting) closeSubModal();
          }}
        >
          <div
            className="admin-modal-dialog admin-delete-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="delete-tc-modal-title"
          >
            <div className="admin-delete-header">
              <span className="admin-delete-warning-icon">⚠️</span>
              <h3 id="delete-tc-modal-title" className="admin-modal-title">
                Confirm Test Case Deletion
              </h3>
            </div>

            <div className="admin-delete-body">
              <p>
                Are you sure you want to delete Test Case{' '}
                <strong style={{ color: '#ffffff' }}>#{activeTestCase.id}</strong> (
                <span style={{ color: activeTestCase.hidden ? '#F59E0B' : '#10B981' }}>
                  {activeTestCase.hidden ? 'Hidden' : 'Sample'}
                </span>
                ) from Problem #{problem.id} (<strong style={{ color: '#ffffff' }}>"{problem.title}"</strong>)?
              </p>

              <div className="admin-delete-notice">
                <span className="notice-icon">🛡️</span>
                <span>
                  <strong>Safe Deletion:</strong> This test case will no longer be used for student evaluation. The parent problem and existing student submissions will not be affected.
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
                onClick={closeSubModal}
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
                  <span>Delete Test Case</span>
                )}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
