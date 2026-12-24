import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { normalizeRole, isAdminRole, isStudentRole } from '../src/utils/auth.js';

describe('Role Normalization & Role Check Utilities', () => {
  describe('normalizeRole()', () => {
    it('should convert lowercase roles to uppercase', () => {
      assert.equal(normalizeRole('admin'), 'ADMIN');
      assert.equal(normalizeRole('student'), 'STUDENT');
      assert.equal(normalizeRole('role_admin'), 'ROLE_ADMIN');
    });

    it('should trim leading and trailing whitespace', () => {
      assert.equal(normalizeRole('   ADMIN   '), 'ADMIN');
      assert.equal(normalizeRole(' \t STUDENT \n '), 'STUDENT');
      assert.equal(normalizeRole('  ROLE_ADMIN  '), 'ROLE_ADMIN');
    });

    it('should handle null and undefined safely by returning empty string', () => {
      assert.equal(normalizeRole(null), '');
      assert.equal(normalizeRole(undefined), '');
    });

    it('should handle non-string or empty inputs safely', () => {
      assert.equal(normalizeRole(''), '');
      assert.equal(normalizeRole(123), '');
      assert.equal(normalizeRole({}), '');
      assert.equal(normalizeRole([]), '');
      assert.equal(normalizeRole(true), '');
    });
  });

  describe('isAdminRole()', () => {
    it('should recognize ADMIN as admin role', () => {
      assert.equal(isAdminRole('ADMIN'), true);
      assert.equal(isAdminRole('admin'), true);
      assert.equal(isAdminRole('  ADMIN  '), true);
    });

    it('should recognize ROLE_ADMIN as admin role', () => {
      assert.equal(isAdminRole('ROLE_ADMIN'), true);
      assert.equal(isAdminRole('role_admin'), true);
      assert.equal(isAdminRole('  ROLE_ADMIN  '), true);
    });

    it('should reject STUDENT or ROLE_STUDENT as admin role', () => {
      assert.equal(isAdminRole('STUDENT'), false);
      assert.equal(isAdminRole('student'), false);
      assert.equal(isAdminRole('ROLE_STUDENT'), false);
    });

    it('should reject null, undefined, empty, or unexpected roles', () => {
      assert.equal(isAdminRole(null), false);
      assert.equal(isAdminRole(undefined), false);
      assert.equal(isAdminRole(''), false);
      assert.equal(isAdminRole('TEACHER'), false);
      assert.equal(isAdminRole(123), false);
    });
  });

  describe('isStudentRole()', () => {
    it('should recognize STUDENT as student role', () => {
      assert.equal(isStudentRole('STUDENT'), true);
      assert.equal(isStudentRole('student'), true);
      assert.equal(isStudentRole('  STUDENT  '), true);
    });

    it('should recognize ROLE_STUDENT as student role', () => {
      assert.equal(isStudentRole('ROLE_STUDENT'), true);
      assert.equal(isStudentRole('role_student'), true);
      assert.equal(isStudentRole('  ROLE_STUDENT  '), true);
    });

    it('should reject ADMIN or ROLE_ADMIN as student role', () => {
      assert.equal(isStudentRole('ADMIN'), false);
      assert.equal(isStudentRole('ROLE_ADMIN'), false);
    });

    it('should reject null, undefined, or empty inputs', () => {
      assert.equal(isStudentRole(null), false);
      assert.equal(isStudentRole(undefined), false);
      assert.equal(isStudentRole(''), false);
    });
  });

  describe('Login Redirection Logic in App.jsx', () => {
    function resolveLoginRoute(loggedInUser) {
      if (isAdminRole(loggedInUser?.role)) {
        return 'admin';
      }
      return 'dashboard';
    }

    it('redirects ADMIN to admin view', () => {
      assert.equal(resolveLoginRoute({ role: 'ADMIN' }), 'admin');
      assert.equal(resolveLoginRoute({ role: 'admin' }), 'admin');
      assert.equal(resolveLoginRoute({ role: '  admin  ' }), 'admin');
    });

    it('redirects ROLE_ADMIN to admin view', () => {
      assert.equal(resolveLoginRoute({ role: 'ROLE_ADMIN' }), 'admin');
      assert.equal(resolveLoginRoute({ role: 'role_admin' }), 'admin');
    });

    it('redirects STUDENT to dashboard view', () => {
      assert.equal(resolveLoginRoute({ role: 'STUDENT' }), 'dashboard');
      assert.equal(resolveLoginRoute({ role: 'student' }), 'dashboard');
    });

    it('defaults to dashboard for missing or null role', () => {
      assert.equal(resolveLoginRoute(null), 'dashboard');
      assert.equal(resolveLoginRoute({}), 'dashboard');
      assert.equal(resolveLoginRoute({ role: null }), 'dashboard');
    });
  });

  describe('Login Success Banner & Button Copy in Login.jsx', () => {
    function getLoginSuccessContent(user) {
      const isAdmin = isAdminRole(user?.role);
      return {
        message: isAdmin
          ? 'Administrator login successful. Redirecting to Admin Dashboard...'
          : 'You have successfully logged in. Redirecting to your student dashboard...',
        buttonText: isAdmin ? 'Enter Admin Dashboard →' : 'Enter Student Dashboard →'
      };
    }

    it('displays administrator copy when logged in as ADMIN', () => {
      const content = getLoginSuccessContent({ role: 'ADMIN' });
      assert.equal(content.message, 'Administrator login successful. Redirecting to Admin Dashboard...');
      assert.equal(content.buttonText, 'Enter Admin Dashboard →');
    });

    it('displays administrator copy when logged in as ROLE_ADMIN (whitespace/case-tolerant)', () => {
      const content = getLoginSuccessContent({ role: ' role_admin ' });
      assert.equal(content.message, 'Administrator login successful. Redirecting to Admin Dashboard...');
      assert.equal(content.buttonText, 'Enter Admin Dashboard →');
    });

    it('displays student copy when logged in as STUDENT', () => {
      const content = getLoginSuccessContent({ role: 'STUDENT' });
      assert.equal(content.message, 'You have successfully logged in. Redirecting to your student dashboard...');
      assert.equal(content.buttonText, 'Enter Student Dashboard →');
    });

    it('defaults to student copy when role is absent or null', () => {
      const content = getLoginSuccessContent({});
      assert.equal(content.message, 'You have successfully logged in. Redirecting to your student dashboard...');
      assert.equal(content.buttonText, 'Enter Student Dashboard →');
    });
  });

  describe('AdminRoute Protection Logic', () => {
    function evaluateAdminRoute({ isAuthenticated, isAdmin }) {
      if (!isAuthenticated) return 'REDIRECT_LOGIN';
      if (!isAdmin) return 'REDIRECT_UNAUTHORIZED';
      return 'ALLOW';
    }

    it('redirects unauthenticated users to login', () => {
      assert.equal(evaluateAdminRoute({ isAuthenticated: false, isAdmin: false }), 'REDIRECT_LOGIN');
      assert.equal(evaluateAdminRoute({ isAuthenticated: false, isAdmin: true }), 'REDIRECT_LOGIN');
    });

    it('redirects non-admin authenticated users to student dashboard', () => {
      assert.equal(evaluateAdminRoute({ isAuthenticated: true, isAdmin: false }), 'REDIRECT_UNAUTHORIZED');
    });

    it('allows authenticated admin users access', () => {
      assert.equal(evaluateAdminRoute({ isAuthenticated: true, isAdmin: true }), 'ALLOW');
    });
  });
});

