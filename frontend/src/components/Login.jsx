import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { isAdminRole } from '../utils/auth';
import { loginStudent } from '../services/api';

/**
 * Student Login Component
 * 
 * Demonstrates:
 * 1. Controlled Form Inputs: Email/username and password bound to React state.
 * 2. Client-Side Validation: Required fields and minimum length check before API dispatch.
 * 3. Password Visibility Toggle: One-click switch between masked and plain-text display.
 * 4. Spring Boot REST API Integration: POST /api/auth/login with fetch.
 * 5. In-Memory JWT Authentication: Secure session management via AuthContext.
 * 6. Responsive UI & Accessible Feedback: Loading states, error alerts, and welcome banner.
 * 
 * Props:
 *   onNavigateHome     – () => void  Called when "← Back to CodeClimb" is clicked.
 *   onNavigateRegister – () => void  Called when "Register here" is clicked.
 *   onLoginSuccess     – () => void  Called when student clicks "Enter Student Dashboard →".
 */
function Login({ onNavigateHome, onNavigateRegister, onLoginSuccess }) {
  const { login: setAuthSession, sessionExpiredMessage, clearSessionExpiredMessage } = useAuth();

  // Form fields state
  const [formData, setFormData] = useState({
    emailOrUsername: '',
    password: ''
  });

  // Client-side validation errors
  const [errors, setErrors] = useState({});

  // Password visibility toggle & inline reset note
  const [showPassword, setShowPassword] = useState(false);
  const [showResetNotice, setShowResetNotice] = useState(false);

  // Async API states
  const [isLoading, setIsLoading] = useState(false);
  const [apiError, setApiError] = useState(null);
  const [loginSuccess, setLoginSuccess] = useState(null);
  const isLoginAdmin = isAdminRole(loginSuccess?.role);

  // Handle input changes and clear relevant errors on typing
  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({
      ...prev,
      [name]: value
    }));

    if (errors[name]) {
      setErrors((prev) => ({
        ...prev,
        [name]: ''
      }));
    }

    if (apiError) {
      setApiError(null);
    }

    if (sessionExpiredMessage && clearSessionExpiredMessage) {
      clearSessionExpiredMessage();
    }
  };

  // Validate form inputs
  const validate = () => {
    const newErrors = {};

    if (!formData.emailOrUsername.trim()) {
      newErrors.emailOrUsername = 'Email or username is required';
    }

    if (!formData.password) {
      newErrors.password = 'Password is required';
    } else if (formData.password.length < 6) {
      newErrors.password = 'Password must be at least 6 characters';
    }

    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  // Handle form submission to POST /api/auth/login
  const handleSubmit = async (e) => {
    e.preventDefault();

    // 1. Guard with client-side validation
    if (!validate()) return;

    // 2. Set loading state and clear any previous API error
    setIsLoading(true);
    setApiError(null);
    if (sessionExpiredMessage && clearSessionExpiredMessage) {
      clearSessionExpiredMessage();
    }

    try {
      // 3. Dispatch POST request to the backend login API via centralized api.js
      const data = await loginStudent({
        emailOrUsername: formData.emailOrUsername.trim(),
        password: formData.password
      });

      // HTTP 200 OK — Authentication successful
      // Store JWT token and user info strictly in React memory (AuthContext)
      setAuthSession(data);
      setLoginSuccess(data.user);

      // Clear password from local component state immediately
      setFormData({ emailOrUsername: '', password: '' });

      // If an immediate navigation callback is desired, trigger it
      if (onLoginSuccess) {
        // Allow student to see the success message for a moment, or they can click immediately
        setTimeout(() => {
          onLoginSuccess(data.user);
        }, 1200);
      }
    } catch (err) {
      // Handle network failure or backend validation/credential error
      if (err.isNetworkError) {
        setApiError(
          'Unable to connect to the server. ' +
          'Please make sure the Spring Boot backend is running on port 8080.'
        );
      } else {
        setApiError(err.message || 'Invalid email/username or password.');
      }
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="auth-wrapper">
      <div className="auth-card">
        {/* Navigation back to landing page */}
        <button 
          type="button" 
          className="back-link-btn" 
          onClick={onNavigateHome}
        >
          ← Back to CodeClimb
        </button>

        {/* Card Header */}
        <div className="auth-header">
          <div className="auth-badge-icon">
            <span>&lt;/&gt;</span>
          </div>
          <h2 className="auth-title">Welcome Back, Coder</h2>
          <p className="auth-subtitle">
            Sign in to access your coding challenges, review submissions, and track your progress.
          </p>
        </div>

        {/* Session Expired Notice */}
        {sessionExpiredMessage && !apiError && !loginSuccess && (
          <div className="auth-alert error-alert" role="alert">
            <span className="alert-icon">⚠</span>
            <div>
              <strong>Session Expired</strong>
              <p>{sessionExpiredMessage}</p>
            </div>
          </div>
        )}

        {/* API Error Alert Banner */}
        {apiError && (
          <div className="auth-alert error-alert" role="alert">
            <span className="alert-icon">⚠</span>
            <div>
              <strong>Login Failed</strong>
              <p>{apiError}</p>
            </div>
          </div>
        )}

        {/* Authentication Success Notice */}
        {loginSuccess && (
          <div className="auth-alert success-alert" role="status">
            <span className="alert-icon">✓</span>
            <div>
              <strong>Welcome Back, {loginSuccess.fullName}!</strong>
              <p>
                {isLoginAdmin
                  ? 'Administrator login successful. Redirecting to Admin Dashboard...'
                  : 'You have successfully logged in. Redirecting to your student dashboard...'}
              </p>
              <button 
                type="button" 
                className="btn btn-primary btn-sm"
                style={{ marginTop: '0.75rem' }}
                onClick={() => onLoginSuccess && onLoginSuccess(loginSuccess)}
              >
                {isLoginAdmin ? 'Enter Admin Dashboard →' : 'Enter Student Dashboard →'}
              </button>
            </div>
          </div>
        )}

        {/* Login Form (hidden once authenticated) */}
        {!loginSuccess && (
          <form onSubmit={handleSubmit} className="auth-form" noValidate>
            {/* Email or Username */}
            <div className="form-group">
              <label htmlFor="emailOrUsername" className="form-label">
                Email or Username <span className="required-star">*</span>
              </label>
              <input
                type="text"
                id="emailOrUsername"
                name="emailOrUsername"
                className={`form-input ${errors.emailOrUsername ? 'input-error' : ''}`}
                placeholder="e.g. alex@example.com or alex_coder"
                value={formData.emailOrUsername}
                onChange={handleChange}
                disabled={isLoading}
                autoComplete="username"
              />
              {errors.emailOrUsername && (
                <span className="form-error-msg">{errors.emailOrUsername}</span>
              )}
            </div>

            {/* Password */}
            <div className="form-group">
              <div className="label-with-link">
                <label htmlFor="password" className="form-label">
                  Password <span className="required-star">*</span>
                </label>
                <button 
                  type="button" 
                  className="forgot-password-link"
                  onClick={() => setShowResetNotice((prev) => !prev)}
                  aria-expanded={showResetNotice}
                  aria-controls="forgot-password-notice"
                  tabIndex={-1}
                >
                  Forgot password?
                </button>
              </div>
              {showResetNotice && (
                <p
                  id="forgot-password-notice"
                  role="status"
                  style={{
                    margin: '0 0 0.5rem 0',
                    padding: '0.6rem 0.75rem',
                    fontSize: '0.82rem',
                    lineHeight: 1.45,
                    color: '#c7cbe0',
                    backgroundColor: '#202331',
                    border: '1px solid #282C3B',
                    borderRadius: '8px'
                  }}
                >
                  Self-service password reset is not available yet. Signed-in students can change their password from Profile.
                </p>
              )}
              <div className="input-with-action">
                <input
                  type={showPassword ? 'text' : 'password'}
                  id="password"
                  name="password"
                  className={`form-input ${errors.password ? 'input-error' : ''}`}
                  placeholder="Enter your password"
                  value={formData.password}
                  onChange={handleChange}
                  disabled={isLoading}
                  autoComplete="current-password"
                />
                <button
                  type="button"
                  className="password-toggle-btn"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                  tabIndex={-1}
                >
                  {showPassword ? '👁️' : '👁️‍🗨️'}
                </button>
              </div>
              {errors.password && (
                <span className="form-error-msg">{errors.password}</span>
              )}
            </div>

            {/* Submit Button */}
            <button 
              type="submit" 
              className="btn btn-primary btn-full btn-lg auth-submit-btn"
              disabled={isLoading}
            >
              {isLoading ? (
                <>
                  <span className="btn-spinner" aria-hidden="true"></span>
                  Signing In…
                </>
              ) : (
                <>
                  Log In to CodeClimb
                  <span className="btn-icon">→</span>
                </>
              )}
            </button>
          </form>
        )}

        {/* Card Footer: Switch to Register */}
        <div className="auth-footer">
          <p className="auth-footer-text">
            Don't have an account yet?{' '}
            <button 
              type="button" 
              className="auth-switch-link" 
              onClick={onNavigateRegister}
            >
              Register here
            </button>
          </p>
        </div>
      </div>
    </div>
  );
}

export default Login;
