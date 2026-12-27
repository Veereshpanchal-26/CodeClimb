import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { validateTestCaseForm } from '../src/utils/testCaseValidation.js';

describe('Admin Test Case Form Validation', () => {
  it('accepts empty string inputData for no-input problems like Hello World', () => {
    const errors = validateTestCaseForm({
      inputData: '',
      expectedOutput: 'Hello World',
      hidden: false,
      sortOrder: 0
    });
    assert.deepEqual(errors, {});
  });

  it('accepts whitespace-only inputData', () => {
    const errors = validateTestCaseForm({
      inputData: '   \n\t ',
      expectedOutput: 'Hello World',
      hidden: true,
      sortOrder: 1
    });
    assert.deepEqual(errors, {});
  });

  it('rejects null or missing inputData safely', () => {
    assert.equal(
      validateTestCaseForm({ inputData: null, expectedOutput: '8', hidden: false, sortOrder: 0 }).inputData,
      'Input data is required.'
    );
    assert.equal(
      validateTestCaseForm({ expectedOutput: '8', hidden: false, sortOrder: 0 }).inputData,
      'Input data is required.'
    );
  });

  it('accepts normal non-empty input and expected output', () => {
    const errors = validateTestCaseForm({
      inputData: '3 5',
      expectedOutput: '8',
      hidden: false,
      sortOrder: 0
    });
    assert.deepEqual(errors, {});
  });

  it('keeps expectedOutput required and non-blank', () => {
    assert.equal(
      validateTestCaseForm({ inputData: '', expectedOutput: '', hidden: false, sortOrder: 0 }).expectedOutput,
      'Expected output is required.'
    );
    assert.equal(
      validateTestCaseForm({ inputData: '3 5', expectedOutput: '   \n', hidden: false, sortOrder: 0 }).expectedOutput,
      'Expected output is required.'
    );
    assert.equal(
      validateTestCaseForm({ inputData: '3 5', expectedOutput: null, hidden: false, sortOrder: 0 }).expectedOutput,
      'Expected output is required.'
    );
  });

  it('keeps sortOrder validation rules intact', () => {
    assert.equal(
      validateTestCaseForm({ inputData: '', expectedOutput: 'Hello World', hidden: false, sortOrder: '' }).sortOrder,
      'Sort order is required.'
    );
    assert.equal(
      validateTestCaseForm({ inputData: '', expectedOutput: 'Hello World', hidden: false, sortOrder: -1 }).sortOrder,
      'Sort order must be a non-negative integer (>= 0).'
    );
    assert.equal(
      validateTestCaseForm({ inputData: '', expectedOutput: 'Hello World', hidden: false, sortOrder: 1.5 }).sortOrder,
      'Sort order must be a non-negative integer (>= 0).'
    );
  });
});
