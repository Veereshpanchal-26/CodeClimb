import { createContext, useContext, useState, useCallback } from 'react';
import { apiRequest } from '../services/api';
import { apiRequestCache } from '../utils/requestCache';
import { normalizeRole, isAdminRole, isStudentRole } from '../utils/auth';

export { normalizeRole, isAdminRole, isStudentRole };

/**
 * Authentication Context
 * 
 * Manages authenticated student session in memory only.
 * 
 * Security:
 * - JWT token is stored strictly in application memory (React state).
 * - No localStorage or sessionStorage is used.
 * - No plain-text passwords or secrets are retained.
 * - Tokens are never printed to console logs or URL parameters.
 */
const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(null);
  const [sessionEpoch, setSessionEpoch] = useState(0);
  const [sessionExpiredMessage, setSessionExpiredMessage] = useState(null);

  /**
   * Clears the friendly session expired notification.
   */
  const clearSessionExpiredMessage = useCallback(() => {
    setSessionExpiredMessage(null);
  }, []);

  /**
   * Called upon successful authentication from /api/auth/login.
   * 
   * @param {Object} authData - Response from backend { token, tokenType, user, message }
   */
  const login = useCallback((authData) => {
    if (authData && authData.token && authData.user) {
      apiRequestCache.clearAll();
      setSessionEpoch((prev) => prev + 1);
      setToken(authData.token);
      setUser(authData.user);
      setSessionExpiredMessage(null);
    }
  }, []);

  /**
   * Clears in-memory authentication session.
   */
  const logout = useCallback(() => {
    apiRequestCache.clearAll();
    setSessionEpoch((prev) => prev + 1);
    setToken(null);
    setUser(null);
  }, []);

  /**
   * Dispatches an authenticated HTTP request using the current in-memory token.
   * Intercepts HTTP 401 responses centrally, resets the session once, and records
   * a friendly session-expired message.
   * 
   * @param {string} endpoint - API path or full URL.
   * @param {RequestInit} [options={}] - Fetch options.
   * @returns {Promise<any>}
   */
  const authFetch = useCallback(async (endpoint, options = {}) => {
    try {
      return await apiRequest(endpoint, options, token);
    } catch (err) {
      if (err.status === 401) {
        logout();
        setSessionExpiredMessage('Your session has expired. Please log in again to continue.');
      }
      throw err;
    }
  }, [token, logout]);

  /**
   * Fetches the latest student profile from GET /api/student/me and updates context user.
   * Reuses authFetch to ensure centralized token attachment and 401 handling.
   * 
   * @returns {Promise<Object>} The verified student profile.
   */
  const refreshProfile = useCallback(async () => {
    if (!token) {
      throw new Error('Authentication required. No token available.');
    }
    const profile = await authFetch('/api/student/me', { method: 'GET' });
    setUser(profile);
    return profile;
  }, [token, authFetch]);

  const sessionKey = token && user?.id != null ? `${user.id}:${sessionEpoch}` : null;

  const value = {
    user,
    token,
    sessionKey,
    isAuthenticated: Boolean(token && user),
    isAdmin: Boolean(token && user && isAdminRole(user.role)),
    login,
    logout,
    setUser,
    authFetch,
    refreshProfile,
    sessionExpiredMessage,
    clearSessionExpiredMessage
  };

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}

/**
 * Custom hook to consume authentication context safely.
 */
export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
