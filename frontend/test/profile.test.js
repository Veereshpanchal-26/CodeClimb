import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { changeStudentPassword, updateStudentProfile } from '../src/services/api.js';

describe('Student Profile & Password API Helpers', () => {
  it('updateStudentProfile dispatches PUT /api/student/me with only fullName and email', async () => {
    let calledUrl = null;
    let calledOptions = null;

    const mockAuthFetch = async (url, options) => {
      calledUrl = url;
      calledOptions = options;
      return { id: 1, fullName: 'Alice Updated', email: 'alice.new@example.com' };
    };

    const result = await updateStudentProfile(mockAuthFetch, {
      fullName: 'Alice Updated',
      email: 'alice.new@example.com',
      role: 'ADMIN',
      id: 999
    });

    assert.equal(calledUrl, '/api/student/me');
    assert.equal(calledOptions.method, 'PUT');
    assert.deepEqual(JSON.parse(calledOptions.body), {
      fullName: 'Alice Updated',
      email: 'alice.new@example.com'
    });
    assert.equal(result.fullName, 'Alice Updated');
  });

  it('changeStudentPassword dispatches PUT /api/student/me/password with expected payload', async () => {
    let calledUrl = null;
    let calledOptions = null;

    const mockAuthFetch = async (url, options) => {
      calledUrl = url;
      calledOptions = options;
      return { id: 1, message: 'Password updated successfully.' };
    };

    const result = await changeStudentPassword(mockAuthFetch, {
      currentPassword: 'oldPassword1',
      newPassword: 'newPassword2',
      confirmPassword: 'newPassword2'
    });

    assert.equal(calledUrl, '/api/student/me/password');
    assert.equal(calledOptions.method, 'PUT');
    assert.deepEqual(JSON.parse(calledOptions.body), {
      currentPassword: 'oldPassword1',
      newPassword: 'newPassword2',
      confirmPassword: 'newPassword2'
    });
    assert.equal(result.message, 'Password updated successfully.');
  });

  it('changeStudentPassword propagates HTTP 400 and 403 errors from authFetch', async () => {
    const makeErrorFetch = (status, message) => async () => {
      const error = new Error(message);
      error.status = status;
      throw error;
    };

    await assert.rejects(
      () => changeStudentPassword(makeErrorFetch(400, 'Current password is incorrect.'), {
        currentPassword: 'wrong',
        newPassword: 'newPassword2',
        confirmPassword: 'newPassword2'
      }),
      (err) => err.status === 400 && /Current password is incorrect/.test(err.message)
    );

    await assert.rejects(
      () => changeStudentPassword(makeErrorFetch(403, 'Forbidden'), {
        currentPassword: 'oldPassword1',
        newPassword: 'newPassword2',
        confirmPassword: 'newPassword2'
      }),
      (err) => err.status === 403
    );
  });
});
