import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useProfilePhoto } from '../hooks/useProfilePhoto';
import { changeStudentPassword, getStudentDashboardStats, updateStudentProfile } from '../services/api';
import { isStudentRole } from '../utils/auth';
import TopicPerformanceSection from '../components/TopicPerformanceSection';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function formatDate(isoString) {
  if (!isoString) return 'Date unavailable';
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return 'Date unavailable';
  return date.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric'
  });
}

function validateProfileForm(fullName, email) {
  const errors = {};
  const trimmedName = String(fullName || '').trim();
  const trimmedEmail = String(email || '').trim();

  if (!trimmedName) {
    errors.fullName = 'Full name is required.';
  } else if (trimmedName.length > 100) {
    errors.fullName = 'Full name must not exceed 100 characters.';
  }

  if (!trimmedEmail) {
    errors.email = 'Email address is required.';
  } else if (trimmedEmail.length > 150) {
    errors.email = 'Email address must not exceed 150 characters.';
  } else if (!EMAIL_PATTERN.test(trimmedEmail)) {
    errors.email = 'Enter a valid email address.';
  }

  return {
    isValid: Object.keys(errors).length === 0,
    errors,
    trimmedName,
    trimmedEmail
  };
}

function validatePasswordForm(currentPassword, newPassword, confirmPassword) {
  const errors = {};

  if (!currentPassword) {
    errors.currentPassword = 'Current password is required.';
  }

  if (!newPassword) {
    errors.newPassword = 'New password is required.';
  } else if (newPassword.length < 8) {
    errors.newPassword = 'Password must be at least 8 characters long.';
  } else if (currentPassword && newPassword === currentPassword) {
    errors.newPassword = 'New password must be different from your current password.';
  }

  if (!confirmPassword) {
    errors.confirmPassword = 'Confirmation password is required.';
  } else if (newPassword && confirmPassword !== newPassword) {
    errors.confirmPassword = 'Passwords do not match.';
  }

  return {
    isValid: Object.keys(errors).length === 0,
    errors
  };
}

function Profile({ onNavigateDashboard, onNavigateProblems, onNavigateLogin }) {
  const { user: authUser, token, setUser, authFetch } = useAuth();

  const [profile, setProfile] = useState(authUser || null);
  const [isLoading, setIsLoading] = useState(!authUser);
  const [loadError, setLoadError] = useState('');
  const [is401, setIs401] = useState(false);
  const [profileRetry, setProfileRetry] = useState(0);

  const [stats, setStats] = useState(null);
  const [isStatsLoading, setIsStatsLoading] = useState(true);
  const [statsError, setStatsError] = useState('');
  const [statsRetry, setStatsRetry] = useState(0);

  const [isEditing, setIsEditing] = useState(false);
  const [formFullName, setFormFullName] = useState(authUser?.fullName || '');
  const [formEmail, setFormEmail] = useState(authUser?.email || '');
  const [fieldErrors, setFieldErrors] = useState({});
  const [isSaving, setIsSaving] = useState(false);
  const [saveError, setSaveError] = useState('');
  const [saveSuccess, setSaveSuccess] = useState('');

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showCurrentPassword, setShowCurrentPassword] = useState(false);
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [passwordErrors, setPasswordErrors] = useState({});
  const [isChangingPassword, setIsChangingPassword] = useState(false);
  const [passwordError, setPasswordError] = useState('');
  const [passwordSuccess, setPasswordSuccess] = useState('');

  const student = profile || authUser;
  const canEditStudentProfile = isStudentRole(student?.role);
  const photoUrl = student?.profilePhotoUrl || null;
  const photoOwner = student?.username || null;

  const handleProfileUpdated = useCallback((updatedProfile) => {
    setProfile(updatedProfile);
    if (setUser) {
      setUser(updatedProfile);
    }
  }, [setUser]);

  const {
    photoInputRef,
    photoFile,
    activePhotoSrc,
    photoError,
    photoSuccess,
    isUploadingPhoto,
    isRemovingPhoto,
    handlePhotoSelection,
    handleCancelPreview,
    handleUploadPhoto,
    handleRemovePhoto
  } = useProfilePhoto({
    authFetch,
    photoUrl,
    photoOwner,
    onProfileUpdated: handleProfileUpdated
  });

  useEffect(() => {
    if (!token) return undefined;

    const controller = new AbortController();

    authFetch('/api/student/me', { method: 'GET', signal: controller.signal })
      .then((data) => {
        if (controller.signal.aborted) return;
        setProfile(data);
        if (setUser) {
          setUser(data);
        }
        setFormFullName(data?.fullName || '');
        setFormEmail(data?.email || '');
        setLoadError('');
        setIs401(false);
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        if (err?.status === 401) {
          setIs401(true);
          setLoadError(err.message || 'Your session has expired. Please sign in again.');
        } else {
          setLoadError(err?.message || 'Unable to load your profile. Please try again.');
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setIsLoading(false);
        }
      });

    return () => controller.abort();
  }, [token, authFetch, setUser, profileRetry]);

  useEffect(() => {
    if (!token) return undefined;

    const controller = new AbortController();

    getStudentDashboardStats((endpoint, options) => authFetch(endpoint, { ...options, signal: controller.signal }))
      .then((data) => {
        if (controller.signal.aborted) return;
        setStats(data);
        setStatsError('');
      })
      .catch((err) => {
        if (controller.signal.aborted) return;
        if (err?.status === 401) {
          setIs401(true);
        }
        setStatsError(err?.message || 'Unable to load coding statistics.');
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setIsStatsLoading(false);
        }
      });

    return () => controller.abort();
  }, [token, authFetch, statsRetry]);

  const handleStartEdit = () => {
    setFormFullName(student?.fullName || '');
    setFormEmail(student?.email || '');
    setFieldErrors({});
    setSaveError('');
    setSaveSuccess('');
    setIsEditing(true);
  };

  const handleCancelEdit = () => {
    setFormFullName(student?.fullName || '');
    setFormEmail(student?.email || '');
    setFieldErrors({});
    setSaveError('');
    setIsEditing(false);
  };

  const handleSubmitProfile = async (event) => {
    event.preventDefault();
    if (isSaving || !canEditStudentProfile) return;

    setSaveError('');
    setSaveSuccess('');

    const validation = validateProfileForm(formFullName, formEmail);
    if (!validation.isValid) {
      setFieldErrors(validation.errors);
      return;
    }

    setFieldErrors({});
    setIsSaving(true);

    try {
      const updated = await updateStudentProfile(authFetch, {
        fullName: validation.trimmedName,
        email: validation.trimmedEmail
      });
      handleProfileUpdated(updated);
      setFormFullName(updated?.fullName || validation.trimmedName);
      setFormEmail(updated?.email || validation.trimmedEmail);
      setSaveSuccess('Your profile has been updated.');
      setIsEditing(false);
    } catch (err) {
      if (err?.status === 409) {
        setSaveError(err.message || 'That email address is already used by another account.');
      } else if (err?.status === 403) {
        setSaveError('Only student accounts can edit this profile.');
      } else if (err?.status === 401) {
        setIs401(true);
        setSaveError(err.message || 'Your session has expired. Please sign in again.');
      } else if (err?.status === 400) {
        setSaveError(err.message || 'Please check your name and email address and try again.');
      } else {
        setSaveError(err?.message || 'Unable to update your profile. Please try again.');
      }
    } finally {
      setIsSaving(false);
    }
  };

  const handleRetryProfile = () => {
    setIsLoading(true);
    setLoadError('');
    setProfileRetry((count) => count + 1);
  };

  const handleRetryStats = () => {
    setIsStatsLoading(true);
    setStatsError('');
    setStatsRetry((count) => count + 1);
  };

  const handleSubmitPassword = async (event) => {
    event.preventDefault();
    if (isChangingPassword || !canEditStudentProfile) return;

    setPasswordError('');
    setPasswordSuccess('');

    const validation = validatePasswordForm(currentPassword, newPassword, confirmPassword);
    if (!validation.isValid) {
      setPasswordErrors(validation.errors);
      return;
    }

    setPasswordErrors({});
    setIsChangingPassword(true);

    try {
      await changeStudentPassword(authFetch, {
        currentPassword,
        newPassword,
        confirmPassword
      });
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setShowCurrentPassword(false);
      setShowNewPassword(false);
      setShowConfirmPassword(false);
      setPasswordSuccess('Your password has been updated successfully.');
    } catch (err) {
      if (err?.status === 403) {
        setPasswordError('Only student accounts can change their password here.');
      } else if (err?.status === 401) {
        setIs401(true);
        setPasswordError(err.message || 'Your session has expired. Please sign in again.');
      } else if (err?.status === 400) {
        setPasswordError(err.message || 'Please check your password entries and try again.');
      } else {
        setPasswordError(err?.message || 'Unable to update your password. Please try again.');
      }
    } finally {
      setIsChangingPassword(false);
    }
  };

  if (isLoading && !student) {
    return (
      <section className="profile-page-wrapper" aria-label="Student profile">
        <div className="profile-page-container">
          <div className="profile-page-card profile-state-card" role="status" aria-live="polite">
            <span className="dashboard-spinner" aria-hidden="true" />
            <h2>Loading your profile…</h2>
            <p>Retrieving your verified account details.</p>
          </div>
        </div>
      </section>
    );
  }

  if (loadError && !student) {
    return (
      <section className="profile-page-wrapper" aria-label="Student profile">
        <div className="profile-page-container">
          <div className="profile-page-card profile-state-card" role="alert">
            <h2>{is401 ? 'Session expired' : 'Unable to load profile'}</h2>
            <p>{loadError}</p>
            <div className="profile-state-actions">
              {is401 ? (
                <button type="button" className="btn btn-primary btn-sm" onClick={onNavigateLogin}>
                  Sign in again
                </button>
              ) : (
                <button type="button" className="btn btn-primary btn-sm" onClick={handleRetryProfile}>
                  Try again
                </button>
              )}
              <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateDashboard}>
                Back to dashboard
              </button>
            </div>
          </div>
        </div>
      </section>
    );
  }

  const displayName = student?.fullName || student?.username || 'Student';
  const initials = displayName
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('') || 'S';

  return (
    <section className="profile-page-wrapper" aria-label="Student profile">
      <div className="profile-page-container">
        <nav className="profile-top-nav" aria-label="Profile navigation">
          <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateDashboard}>
            ← Back to Dashboard
          </button>
          <button type="button" className="btn btn-ghost btn-sm" onClick={onNavigateProblems}>
            Explore Problems
          </button>
        </nav>

        {loadError && student && (
          <div className="auth-alert error-alert" role="alert">
            <div>
              <strong>Profile refresh notice</strong>
              <p>{loadError}</p>
            </div>
            <button type="button" className="btn btn-secondary btn-sm" onClick={handleRetryProfile}>
              Retry
            </button>
          </div>
        )}

        <header className="profile-page-hero">
          <div className="profile-hero-identity">
            <div className="profile-page-avatar" aria-label={`${displayName} profile photo`}>
              {activePhotoSrc ? (
                <img className="profile-avatar-image" src={activePhotoSrc} alt={`${displayName} profile`} />
              ) : (
                <span>{initials}</span>
              )}
            </div>
            <div className="profile-hero-text">
              <span className="profile-eyebrow">STUDENT PROFILE</span>
              <h1 className="profile-page-title">{displayName}</h1>
              <p className="profile-hero-subtitle">@{student?.username || 'student'} · {student?.email || 'No email'}</p>
              <div className="profile-hero-meta">
                <span className="user-role-badge">{student?.role || 'STUDENT'}</span>
                <span className="profile-meta-text">Member since {formatDate(student?.createdAt)}</span>
              </div>
            </div>
          </div>

          {canEditStudentProfile && (
            <div className="profile-hero-photo-controls">
              <label className="btn btn-secondary btn-sm photo-select-btn" htmlFor="profile-page-photo-upload">
                {student?.profilePhotoUrl || activePhotoSrc ? 'Change photo' : 'Upload photo'}
                <input
                  ref={photoInputRef}
                  id="profile-page-photo-upload"
                  className="profile-photo-input"
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={handlePhotoSelection}
                  disabled={isUploadingPhoto || isRemovingPhoto}
                  aria-label="Choose a profile photo (JPG, PNG, or WEBP up to 5 MB)"
                />
              </label>

              {photoFile && (
                <>
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    onClick={handleUploadPhoto}
                    disabled={isUploadingPhoto}
                  >
                    {isUploadingPhoto ? 'Saving…' : 'Save photo'}
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    onClick={handleCancelPreview}
                    disabled={isUploadingPhoto}
                  >
                    Cancel
                  </button>
                </>
              )}

              {student?.profilePhotoUrl && !photoFile && (
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={handleRemovePhoto}
                  disabled={isRemovingPhoto}
                >
                  {isRemovingPhoto ? 'Removing…' : 'Remove photo'}
                </button>
              )}

              <p className="profile-photo-hint">JPG, PNG, or WEBP · Max 5 MB</p>
              {photoError && <p className="profile-photo-error" role="alert">{photoError}</p>}
              {photoSuccess && <p className="profile-photo-success" role="status">{photoSuccess}</p>}
            </div>
          )}
        </header>

        <div className="profile-page-grid">
          <section className="profile-page-card" aria-labelledby="profile-account-heading">
            <div className="profile-card-heading-row">
              <div>
                <span className="profile-eyebrow">ACCOUNT</span>
                <h2 id="profile-account-heading" className="profile-card-title">Personal Information</h2>
              </div>
              {canEditStudentProfile && !isEditing && (
                <button type="button" className="btn btn-secondary btn-sm" onClick={handleStartEdit}>
                  Edit Profile
                </button>
              )}
            </div>

            {saveSuccess && (
              <div className="profile-inline-alert success" role="status">
                {saveSuccess}
              </div>
            )}
            {saveError && (
              <div className="profile-inline-alert error" role="alert">
                {saveError}
              </div>
            )}

            {isEditing && canEditStudentProfile ? (
              <form className="profile-edit-form" onSubmit={handleSubmitProfile} noValidate>
                <div className="profile-form-field">
                  <label htmlFor="profile-full-name">Full name</label>
                  <input
                    id="profile-full-name"
                    type="text"
                    className={`profile-input${fieldErrors.fullName ? ' has-error' : ''}`}
                    value={formFullName}
                    onChange={(event) => {
                      setFormFullName(event.target.value);
                      if (fieldErrors.fullName) {
                        setFieldErrors((prev) => ({ ...prev, fullName: '' }));
                      }
                    }}
                    maxLength={100}
                    disabled={isSaving}
                    autoComplete="name"
                    required
                  />
                  {fieldErrors.fullName && (
                    <span className="profile-field-error" role="alert">{fieldErrors.fullName}</span>
                  )}
                </div>

                <div className="profile-form-field">
                  <label htmlFor="profile-email">Email address</label>
                  <input
                    id="profile-email"
                    type="email"
                    className={`profile-input${fieldErrors.email ? ' has-error' : ''}`}
                    value={formEmail}
                    onChange={(event) => {
                      setFormEmail(event.target.value);
                      if (fieldErrors.email) {
                        setFieldErrors((prev) => ({ ...prev, email: '' }));
                      }
                    }}
                    maxLength={150}
                    disabled={isSaving}
                    autoComplete="email"
                    required
                  />
                  {fieldErrors.email && (
                    <span className="profile-field-error" role="alert">{fieldErrors.email}</span>
                  )}
                </div>

                <div className="profile-readonly-grid">
                  <div className="profile-detail-item">
                    <span className="detail-label">Username (read-only)</span>
                    <span className="detail-value">@{student?.username || 'N/A'}</span>
                  </div>
                  <div className="profile-detail-item">
                    <span className="detail-label">Role (read-only)</span>
                    <span className="detail-value">{student?.role || 'STUDENT'}</span>
                  </div>
                </div>

                <div className="profile-form-actions">
                  <button type="submit" className="btn btn-primary btn-sm" disabled={isSaving}>
                    {isSaving ? 'Saving changes…' : 'Save changes'}
                  </button>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={handleCancelEdit} disabled={isSaving}>
                    Cancel
                  </button>
                </div>
              </form>
            ) : (
              <div className="profile-details-list">
                <div className="profile-detail-item">
                  <span className="detail-label">Full Name</span>
                  <span className="detail-value">{student?.fullName || 'N/A'}</span>
                </div>
                <div className="profile-detail-item">
                  <span className="detail-label">Email Address</span>
                  <span className="detail-value">{student?.email || 'N/A'}</span>
                </div>
                <div className="profile-detail-item">
                  <span className="detail-label">Username</span>
                  <span className="detail-value">@{student?.username || 'N/A'}</span>
                </div>
                <div className="profile-detail-item">
                  <span className="detail-label">Role</span>
                  <span className="detail-value">{student?.role || 'STUDENT'}</span>
                </div>
                <div className="profile-detail-item">
                  <span className="detail-label">Registration Date</span>
                  <span className="detail-value">{formatDate(student?.createdAt)}</span>
                </div>
              </div>
            )}

            {!canEditStudentProfile && (
              <p className="profile-readonly-note">
                Profile editing and photo management are restricted to student accounts.
              </p>
            )}
          </section>

          <section className="profile-page-card" aria-labelledby="profile-stats-heading">
            <div className="profile-card-heading-row">
              <div>
                <span className="profile-eyebrow">PROGRESS</span>
                <h2 id="profile-stats-heading" className="profile-card-title">Coding Statistics</h2>
              </div>
              {statsError && (
                <button type="button" className="btn btn-secondary btn-sm" onClick={handleRetryStats}>
                  Retry
                </button>
              )}
            </div>

            {isStatsLoading && (
              <div className="profile-stats-state" role="status" aria-live="polite">
                <span className="dashboard-spinner" aria-hidden="true" />
                <span>Loading your statistics…</span>
              </div>
            )}

            {!isStatsLoading && statsError && (
              <div className="profile-inline-alert error" role="alert">
                {statsError}
              </div>
            )}

            {!isStatsLoading && !statsError && stats && (
              <>
                <div className="profile-stats-grid">
                  <div className="profile-stat-tile">
                    <span className="profile-stat-label">Problems Solved</span>
                    <strong className="profile-stat-value">
                      {stats.distinctProblemsSolved ?? 0}
                      <span className="profile-stat-total"> / {stats.totalProblems ?? 0}</span>
                    </strong>
                  </div>
                  <div className="profile-stat-tile">
                    <span className="profile-stat-label">Total Submissions</span>
                    <strong className="profile-stat-value">{stats.totalSubmissions ?? 0}</strong>
                  </div>
                  <div className="profile-stat-tile">
                    <span className="profile-stat-label">Success Rate</span>
                    <strong className="profile-stat-value accent-mint">{stats.successRate ?? 0}%</strong>
                  </div>
                  <div className="profile-stat-tile">
                    <span className="profile-stat-label">Current Streak</span>
                    <strong className="profile-stat-value">
                      {stats.currentStreakDays ?? 0}{' '}
                      <span className="profile-stat-total">
                        {stats.currentStreakDays === 1 ? 'day' : 'days'}
                      </span>
                    </strong>
                  </div>
                </div>

                <div className="profile-difficulty-section">
                  <h3 className="profile-subsection-title">Solved by Difficulty</h3>
                  <div className="profile-difficulty-row">
                    <span className="diff-pill easy">
                      <span className="diff-dot" />
                      Easy: {stats.difficulty?.easySolved ?? 0} / {stats.difficulty?.totalEasy ?? 0}
                    </span>
                    <span className="diff-pill medium">
                      <span className="diff-dot" />
                      Medium: {stats.difficulty?.mediumSolved ?? 0} / {stats.difficulty?.totalMedium ?? 0}
                    </span>
                    <span className="diff-pill hard">
                      <span className="diff-dot" />
                      Hard: {stats.difficulty?.hardSolved ?? 0} / {stats.difficulty?.totalHard ?? 0}
                    </span>
                  </div>
                </div>

                {(stats.totalSubmissions ?? 0) === 0 && (
                  <div className="profile-stats-empty">
                    <p>No submissions yet. Solve your first challenge to start tracking progress.</p>
                    <button type="button" className="btn btn-secondary btn-sm" onClick={onNavigateProblems}>
                      Browse Problems →
                    </button>
                  </div>
                )}
              </>
            )}
          </section>
        </div>

        <TopicPerformanceSection
          stats={stats}
          isLoading={isStatsLoading}
          error={statsError}
          onRetry={handleRetryStats}
          onExploreProblems={onNavigateProblems}
          variant="detailed"
        />

        {canEditStudentProfile && (
          <section className="profile-page-card profile-password-card" aria-labelledby="profile-password-heading">
            <div className="profile-card-heading-row">
              <div>
                <span className="profile-eyebrow">SECURITY</span>
                <h2 id="profile-password-heading" className="profile-card-title">Change Password</h2>
              </div>
            </div>

            {passwordSuccess && (
              <div className="profile-inline-alert success" role="status">
                {passwordSuccess}
              </div>
            )}
            {passwordError && (
              <div className="profile-inline-alert error" role="alert">
                {passwordError}
              </div>
            )}

            <form className="profile-password-form" onSubmit={handleSubmitPassword} noValidate>
              <div className="profile-password-grid">
                <div className="profile-form-field">
                  <label htmlFor="profile-current-password">Current password</label>
                  <div className="profile-password-input-wrap">
                    <input
                      id="profile-current-password"
                      type={showCurrentPassword ? 'text' : 'password'}
                      className={`profile-input profile-password-input${passwordErrors.currentPassword ? ' has-error' : ''}`}
                      value={currentPassword}
                      onChange={(event) => {
                        setCurrentPassword(event.target.value);
                        if (passwordErrors.currentPassword) {
                          setPasswordErrors((prev) => ({ ...prev, currentPassword: '' }));
                        }
                        if (passwordError) setPasswordError('');
                        if (passwordSuccess) setPasswordSuccess('');
                      }}
                      disabled={isChangingPassword}
                      autoComplete="current-password"
                      required
                    />
                    <button
                      type="button"
                      className="profile-password-toggle"
                      onClick={() => setShowCurrentPassword((prev) => !prev)}
                      aria-label={showCurrentPassword ? 'Hide current password' : 'Show current password'}
                      aria-pressed={showCurrentPassword}
                    >
                      {showCurrentPassword ? 'Hide' : 'Show'}
                    </button>
                  </div>
                  {passwordErrors.currentPassword && (
                    <span className="profile-field-error" role="alert">{passwordErrors.currentPassword}</span>
                  )}
                </div>

                <div className="profile-form-field">
                  <label htmlFor="profile-new-password">New password</label>
                  <div className="profile-password-input-wrap">
                    <input
                      id="profile-new-password"
                      type={showNewPassword ? 'text' : 'password'}
                      className={`profile-input profile-password-input${passwordErrors.newPassword ? ' has-error' : ''}`}
                      value={newPassword}
                      onChange={(event) => {
                        setNewPassword(event.target.value);
                        if (passwordErrors.newPassword) {
                          setPasswordErrors((prev) => ({ ...prev, newPassword: '' }));
                        }
                        if (passwordError) setPasswordError('');
                        if (passwordSuccess) setPasswordSuccess('');
                      }}
                      disabled={isChangingPassword}
                      autoComplete="new-password"
                      minLength={8}
                      required
                    />
                    <button
                      type="button"
                      className="profile-password-toggle"
                      onClick={() => setShowNewPassword((prev) => !prev)}
                      aria-label={showNewPassword ? 'Hide new password' : 'Show new password'}
                      aria-pressed={showNewPassword}
                    >
                      {showNewPassword ? 'Hide' : 'Show'}
                    </button>
                  </div>
                  {passwordErrors.newPassword && (
                    <span className="profile-field-error" role="alert">{passwordErrors.newPassword}</span>
                  )}
                </div>

                <div className="profile-form-field">
                  <label htmlFor="profile-confirm-password">Confirm new password</label>
                  <div className="profile-password-input-wrap">
                    <input
                      id="profile-confirm-password"
                      type={showConfirmPassword ? 'text' : 'password'}
                      className={`profile-input profile-password-input${passwordErrors.confirmPassword ? ' has-error' : ''}`}
                      value={confirmPassword}
                      onChange={(event) => {
                        setConfirmPassword(event.target.value);
                        if (passwordErrors.confirmPassword) {
                          setPasswordErrors((prev) => ({ ...prev, confirmPassword: '' }));
                        }
                        if (passwordError) setPasswordError('');
                        if (passwordSuccess) setPasswordSuccess('');
                      }}
                      disabled={isChangingPassword}
                      autoComplete="new-password"
                      minLength={8}
                      required
                    />
                    <button
                      type="button"
                      className="profile-password-toggle"
                      onClick={() => setShowConfirmPassword((prev) => !prev)}
                      aria-label={showConfirmPassword ? 'Hide confirm new password' : 'Show confirm new password'}
                      aria-pressed={showConfirmPassword}
                    >
                      {showConfirmPassword ? 'Hide' : 'Show'}
                    </button>
                  </div>
                  {passwordErrors.confirmPassword && (
                    <span className="profile-field-error" role="alert">{passwordErrors.confirmPassword}</span>
                  )}
                </div>
              </div>

              <p className="profile-photo-hint">Use at least 8 characters and choose a password different from your current one.</p>

              <div className="profile-form-actions">
                <button type="submit" className="btn btn-primary btn-sm" disabled={isChangingPassword}>
                  {isChangingPassword ? 'Updating password…' : 'Update password'}
                </button>
              </div>
            </form>
          </section>
        )}
      </div>
    </section>
  );
}

export default Profile;
