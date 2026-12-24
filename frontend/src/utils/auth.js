/**
 * Authentication and Role Normalization Utilities
 * 
 * Provides centralized, consistent role normalization and role checking
 * across the CodeClimb frontend application.
 */

/**
 * Normalizes a user role string.
 * Trims leading/trailing whitespace and converts to uppercase.
 * Returns an empty string if the role is null, undefined, or not a string.
 *
 * @param {string|null|undefined} role - Raw role string from API or user state.
 * @returns {string} Normalized uppercase role string.
 */
export function normalizeRole(role) {
  if (!role || typeof role !== 'string') {
    return '';
  }
  return role.trim().toUpperCase();
}

/**
 * Checks whether a given role represents an administrator.
 * Recognizes both 'ADMIN' and 'ROLE_ADMIN' (case-insensitive and trimmed).
 *
 * @param {string|null|undefined} role - Role to check.
 * @returns {boolean} True if the role represents an administrator, false otherwise.
 */
export function isAdminRole(role) {
  const normalized = normalizeRole(role);
  return normalized === 'ADMIN' || normalized === 'ROLE_ADMIN';
}

/**
 * Checks whether a given role represents a student.
 * Recognizes both 'STUDENT' and 'ROLE_STUDENT' (case-insensitive and trimmed).
 *
 * @param {string|null|undefined} role - Role to check.
 * @returns {boolean} True if the role represents a student, false otherwise.
 */
export function isStudentRole(role) {
  const normalized = normalizeRole(role);
  return normalized === 'STUDENT' || normalized === 'ROLE_STUDENT';
}

