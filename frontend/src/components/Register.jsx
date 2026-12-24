import { useState } from 'react';
import { registerStudent } from '../services/api';

/**
 * Student Registration Component
 *
 * Demonstrates:
 * 1. Multi-field Form State       – fullName, email, username, password, confirmPassword
 * 2. Client-side Validation       – email regex, username regex, password match, min-length
 * 3. Async API Call (fetch)       – POST /api/auth/register with JSON body
 * 4. Loading / Disabled State     – prevents double-submit; spins the button
 * 5. Backend Error Handling       – shows 400 (validation) and 409 (duplicate) messages
 * 6. Success State                – displays welcome message with a link to Login
 * 7. Dual Password Visibility     – toggle between text / password inputs
 * 8. Responsive Layout            – works on mobile and desktop
 *
 * Props:
 *   onNavigateHome  – () => void  called when "← Back to CodeClimb" is clicked
 *   onNavigateLogin – () => void  called when "Log in here" or "Proceed to Log In" is clicked
 */
function Register({ onNavigateHome, onNavigateLogin }) {

  // -------------------------------------------------------------------------
  // 1. FORM DATA STATE
  //    One object holds all five input values so a single handleChange
  //    function can update any field by name.
  // -------------------------------------------------------------------------
  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    username: '',
    password: '',
    confirmPassword: ''
  });

  // -------------------------------------------------------------------------
  // 2. CLIENT-SIDE VALIDATION ERRORS
  //    Keys match formData field names so we can pair each error with its input.
  // -------------------------------------------------------------------------
  const [errors, setErrors] = useState({});

  // -------------------------------------------------------------------------
  // 3. API / ASYNC STATE
  //    isLoading  – true while the fetch is in-flight (disables button & inputs)
  //    apiError   – string message received from the backend on 400 / 409 / 500
  //                 or a network-failure message when the backend is unreachable
  //    regSuccess – the UserResponse JSON returned by a successful HTTP 201;
  //                 when this is set, we hide the form and show a success banner
  // -------------------------------------------------------------------------
  const [isLoading, setIsLoading] = useState(false);
  const [apiError, setApiError] = useState(null);
  const [regSuccess, setRegSuccess] = useState(null);

  // -------------------------------------------------------------------------
  // 4. PASSWORD VISIBILITY TOGGLES
  //    Independent booleans for the two password inputs.
  // -------------------------------------------------------------------------
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  // Reusable regexes
  const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
  const usernameRegex = /^[a-zA-Z0-9_]{3,20}$/;

  // -------------------------------------------------------------------------
  // 5. handleChange
  //    Updates formData for whichever input changed, identified by its `name`
  //    attribute.  Also clears any existing error for that field so the user
  //    gets immediate positive feedback as they type.
  // -------------------------------------------------------------------------
  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));

    // Clear the per-field error as soon as the user starts correcting it
    if (errors[name]) {
      setErrors((prev) => ({ ...prev, [name]: '' }));
    }

    // Also clear any API error; user has started editing so previous message
    // is no longer relevant.
    if (apiError) setApiError(null);
  };

  // -------------------------------------------------------------------------
  // 6. validate()
  //    Pure client-side checks run BEFORE the network request.
  //    Returns true only when every field is valid.
  //    Populating `errors` triggers red border + inline message per field.
  // -------------------------------------------------------------------------
  const validate = () => {
    const newErrors = {};

    // Full Name: required, min 2 chars
    if (!formData.fullName.trim()) {
      newErrors.fullName = 'Full name is required';
    } else if (formData.fullName.trim().length < 2) {
      newErrors.fullName = 'Full name must be at least 2 characters';
    }

    // Email: required, valid format
    if (!formData.email.trim()) {
      newErrors.email = 'Email address is required';
    } else if (!emailRegex.test(formData.email.trim())) {
      newErrors.email = 'Please enter a valid email address (e.g. user@example.com)';
    }

    // Username: required, 3-20 chars, letters/numbers/underscores
    if (!formData.username.trim()) {
      newErrors.username = 'Username is required';
    } else if (!usernameRegex.test(formData.username.trim())) {
      newErrors.username = 'Username must be 3–20 characters (letters, numbers, or underscores only)';
    }

    // Password: required, min 6 chars
    if (!formData.password) {
      newErrors.password = 'Password is required';
    } else if (formData.password.length < 6) {
      newErrors.password = 'Password must be at least 6 characters long';
    }

    // Confirm Password: required, must match
    if (!formData.confirmPassword) {
      newErrors.confirmPassword = 'Please confirm your password';
    } else if (formData.password !== formData.confirmPassword) {
      newErrors.confirmPassword = 'Passwords do not match';
    }

    setErrors(newErrors);
    return Object.keys(newErrors).length === 0;
  };

  // -------------------------------------------------------------------------
  // 7. handleSubmit  (async)
  //    Flow:
  //      a) prevent browser default form POST
  //      b) run client-side validate() — stop here if anything is wrong
  //      c) set isLoading = true  → button shows spinner and is disabled
  //      d) fetch POST to backend
  //      e) parse JSON response
  //      f) HTTP 2xx  → setRegSuccess(data)  — shows success banner
  //         HTTP 4xx/5xx → setApiError(data.message) — shows red banner
  //         Network error → setApiError("Unable to connect ...")
  //      g) always setIsLoading(false) in finally so button re-enables
  //
  //    Security notes:
  //      • Passwords are sent over HTTP only while developing on localhost.
  //        Production MUST use HTTPS.
  //      • No password or token is ever stored in localStorage / sessionStorage.
  //      • The backend receives and stores only the BCrypt hash — never plaintext.
  // -------------------------------------------------------------------------
  const handleSubmit = async (e) => {
    e.preventDefault();

    // Step 1: client-side validation guard
    if (!validate()) return;

    // Step 2: start loading; clear any previous API error
    setIsLoading(true);
    setApiError(null);

    try {
      // Step 3: call the Spring Boot registration endpoint via centralized api.js
      const data = await registerStudent({
        fullName: formData.fullName,
        email: formData.email,
        username: formData.username,
        password: formData.password,
        confirmPassword: formData.confirmPassword
      });

      // HTTP 201 Created — registration succeeded
      // data = { id, fullName, email, username, role, createdAt, message }
      setRegSuccess(data);

      // Clear form data from memory — passwords never linger in state
      setFormData({
        fullName: '', email: '', username: '', password: '', confirmPassword: ''
      });

    } catch (err) {
      if (err.isNetworkError) {
        setApiError(
          'Unable to connect to the server. ' +
          'Please make sure the Spring Boot backend is running on port 8080.'
        );
      } else {
        setApiError(err.message || 'Registration failed. Please try again.');
      }
    } finally {
      // Always re-enable the button, whether we succeeded or failed
      setIsLoading(false);
    }
  };

  // -------------------------------------------------------------------------
  // 8. JSX — the visual output of this component
  //    React converts this XML-like syntax into real DOM elements.
  //    className = CSS class (can't use `class` because it's a JS reserved word).
  //    Curly braces {} embed live JavaScript expressions inside JSX.
  // -------------------------------------------------------------------------
  return (
    <div className="auth-wrapper">
      <div className="auth-card register-card">

        {/* ── Back Navigation ─────────────────────────────────────── */}
        <button
          type="button"
          className="back-link-btn"
          onClick={onNavigateHome}
        >
          ← Back to CodeClimb
        </button>

        {/* ── Card Header ─────────────────────────────────────────── */}
        <div className="auth-header">
          <div className="auth-badge-icon">
            <span>&lt;/&gt;</span>
          </div>
          <h2 className="auth-title">Create Student Account</h2>
          <p className="auth-subtitle">
            Join CodeClimb to solve problems, track your progress, and compete in coding battles.
          </p>
        </div>

        {/* ── API Error Banner ────────────────────────────────────────
              Shown when the backend returns 400 (validation), 409 (duplicate),
              500 (server error), or when the network request fails entirely.
              The red `.error-alert` modifier class changes colours.           */}
        {apiError && (
          <div className="auth-alert error-alert" role="alert">
            <span className="alert-icon">⚠</span>
            <div>
              <strong>Registration Failed</strong>
              <p>{apiError}</p>
            </div>
          </div>
        )}

        {/* ── Success Banner ──────────────────────────────────────────
              Shown after a successful HTTP 201 response.
              The form is replaced with a welcome message so the user
              knows exactly what to do next (proceed to login).             */}
        {regSuccess && (
          <div className="auth-alert success-alert" role="status">
            <span className="alert-icon">✓</span>
            <div>
              <strong>Welcome to CodeClimb, {regSuccess.username}!</strong>
              <p>
                Your student account has been created successfully.
                You can now log in and start coding.
              </p>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                style={{ marginTop: '0.75rem' }}
                onClick={onNavigateLogin}
              >
                Proceed to Log In →
              </button>
            </div>
          </div>
        )}

        {/* ── Registration Form ───────────────────────────────────────
              Hidden after success so the user cannot re-submit.
              noValidate disables the browser's built-in HTML5 validation
              popups — we show our own styled error messages instead.        */}
        {!regSuccess && (
          <form onSubmit={handleSubmit} className="auth-form" noValidate>

            {/* Full Name */}
            <div className="form-group">
              <label htmlFor="fullName" className="form-label">
                Full Name <span className="required-star">*</span>
              </label>
              <input
                type="text"
                id="fullName"
                name="fullName"
                className={`form-input ${errors.fullName ? 'input-error' : ''}`}
                placeholder="e.g. Alex Johnson"
                value={formData.fullName}
                onChange={handleChange}
                disabled={isLoading}
                autoComplete="name"
              />
              {errors.fullName && (
                <span className="form-error-msg">{errors.fullName}</span>
              )}
            </div>

            {/* Email Address */}
            <div className="form-group">
              <label htmlFor="email" className="form-label">
                Email Address <span className="required-star">*</span>
              </label>
              <input
                type="email"
                id="email"
                name="email"
                className={`form-input ${errors.email ? 'input-error' : ''}`}
                placeholder="alex@example.com"
                value={formData.email}
                onChange={handleChange}
                disabled={isLoading}
                autoComplete="email"
              />
              {errors.email && (
                <span className="form-error-msg">{errors.email}</span>
              )}
            </div>

            {/* Username */}
            <div className="form-group">
              <label htmlFor="username" className="form-label">
                Username <span className="required-star">*</span>
              </label>
              <input
                type="text"
                id="username"
                name="username"
                className={`form-input ${errors.username ? 'input-error' : ''}`}
                placeholder="e.g. alex_coder"
                value={formData.username}
                onChange={handleChange}
                disabled={isLoading}
                autoComplete="username"
              />
              {errors.username && (
                <span className="form-error-msg">{errors.username}</span>
              )}
            </div>

            {/* Password & Confirm Password — 2-column grid on desktop */}
            <div className="form-row-grid">

              {/* Password */}
              <div className="form-group">
                <label htmlFor="reg-password" className="form-label">
                  Password <span className="required-star">*</span>
                </label>
                <div className="input-with-action">
                  <input
                    type={showPassword ? 'text' : 'password'}
                    id="reg-password"
                    name="password"
                    className={`form-input ${errors.password ? 'input-error' : ''}`}
                    placeholder="Min. 6 characters"
                    value={formData.password}
                    onChange={handleChange}
                    disabled={isLoading}
                    autoComplete="new-password"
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

              {/* Confirm Password */}
              <div className="form-group">
                <label htmlFor="confirmPassword" className="form-label">
                  Confirm Password <span className="required-star">*</span>
                </label>
                <div className="input-with-action">
                  <input
                    type={showConfirmPassword ? 'text' : 'password'}
                    id="confirmPassword"
                    name="confirmPassword"
                    className={`form-input ${errors.confirmPassword ? 'input-error' : ''}`}
                    placeholder="Re-enter password"
                    value={formData.confirmPassword}
                    onChange={handleChange}
                    disabled={isLoading}
                    autoComplete="new-password"
                  />
                  <button
                    type="button"
                    className="password-toggle-btn"
                    onClick={() => setShowConfirmPassword((prev) => !prev)}
                    aria-label={showConfirmPassword ? 'Hide password' : 'Show password'}
                    tabIndex={-1}
                  >
                    {showConfirmPassword ? '👁️' : '👁️‍🗨️'}
                  </button>
                </div>
                {errors.confirmPassword && (
                  <span className="form-error-msg">{errors.confirmPassword}</span>
                )}
              </div>
            </div>

            {/* ── Submit Button ────────────────────────────────────────
                  disabled={isLoading} → the browser ignores clicks while loading
                  The spinner (.btn-spinner) replaces the arrow icon during the
                  fetch so the user knows something is happening.             */}
            <button
              type="submit"
              className="btn btn-primary btn-full btn-lg auth-submit-btn"
              disabled={isLoading}
            >
              {isLoading ? (
                <>
                  <span className="btn-spinner" aria-hidden="true"></span>
                  Creating Account…
                </>
              ) : (
                <>
                  Create Student Account
                  <span className="btn-icon">→</span>
                </>
              )}
            </button>
          </form>
        )}

        {/* ── Card Footer: Switch to Login ─────────────────────────── */}
        <div className="auth-footer">
          <p className="auth-footer-text">
            Already have an account?{' '}
            <button
              type="button"
              className="auth-switch-link"
              onClick={onNavigateLogin}
            >
              Log in here
            </button>
          </p>
        </div>

      </div>
    </div>
  );
}

export default Register;
