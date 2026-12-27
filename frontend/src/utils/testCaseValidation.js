/**
 * Client-side validation for Admin test-case creation and editing.
 * Mirrors backend TestCaseRequest rules:
 * - inputData must be a non-null string (empty string "" is allowed for no-input problems like Hello World).
 * - expectedOutput must be non-blank.
 * - sortOrder must be a non-negative integer (>= 0).
 */
export function validateTestCaseForm(formData) {
  const errors = {};
  if (!formData || typeof formData.inputData !== 'string') {
    errors.inputData = 'Input data is required.';
  }
  if (!formData || typeof formData.expectedOutput !== 'string' || !formData.expectedOutput.trim()) {
    errors.expectedOutput = 'Expected output is required.';
  }
  const sortOrder = formData?.sortOrder;
  if (sortOrder === '' || sortOrder === null || sortOrder === undefined) {
    errors.sortOrder = 'Sort order is required.';
  } else {
    const order = Number(sortOrder);
    if (!Number.isInteger(order) || order < 0) {
      errors.sortOrder = 'Sort order must be a non-negative integer (>= 0).';
    }
  }
  return errors;
}
