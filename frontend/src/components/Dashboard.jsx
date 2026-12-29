import { useState, useEffect, useCallback } from 'react';
import { useAuth } from '../context/AuthContext';
import { useProfilePhoto } from '../hooks/useProfilePhoto';
import { getStudentDashboardStats } from '../services/api';
import { formatMemoryUsage, formatVerdict } from '../utils/submissionDisplay';
import SubmissionHistory from './SubmissionHistory';
import TopicPerformanceSection from './TopicPerformanceSection';
import ActivityCalendarSection from './ActivityCalendarSection';
import AchievementSummaryCard from './AchievementSummaryCard';
import Features from './Features';

/**
 * CodeClimb Student Dashboard
 * 
 * Professional, authenticated student workspace powered by the Spring Boot GET /api/student/me endpoint.
 * 
 * Design & Architecture Highlights:
 * 1. Verified Identity: Displays real student information (fullName, email, username, role, createdAt).
 * 2. Clean Welcome Hero: Modern gradient aesthetic without arbitrary technical badges.
 * 3. Honest Statistics: Shows authentic empty states / "Not available yet" labels for metrics awaiting backend support.
 * 4. Recent Activity: Displays actual registration date from createdAt and honest submission placeholders.
 * 5. Functional Navigation: Links to problems catalog, tracks, arena, leaderboard, and in-place profile modal.
 * 6. In-Memory Security: Retains JWT strictly in React memory without localStorage or sessionStorage.
 * 
 * @param {Object} props
 * @param {(anchor?: string) => void} props.onNavigateHome - Callback to navigate to landing page (with optional section anchor).
 * @param {() => void} [props.onNavigateLogin] - Callback to navigate to login view.
 * @param {() => void} [props.onNavigateProblems] - Callback to navigate to problems catalog.
 */
function Dashboard({
  onNavigateHome,
  onNavigateLogin,
  onNavigateProblems,
  onNavigateProfile,
  onNavigateWorkspace,
  onNavigateAchievements,
  onNavigateView
}) {
  const { user: authUser, token, sessionKey, logout, setUser, authFetch } = useAuth();

  // State management
  const [profile, setProfile] = useState(authUser || null);
  const [isLoading, setIsLoading] = useState(!authUser);
  const [error, setError] = useState(null);
  const [is401, setIs401] = useState(false);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [stats, setStats] = useState(null);
  const [isStatsLoading, setIsStatsLoading] = useState(true);
  const [statsError, setStatsError] = useState(null);
  const [activityRefreshSignal, setActivityRefreshSignal] = useState(0);
  const [showProfileDetails, setShowProfileDetails] = useState(false);
  const photoUrl = profile?.profilePhotoUrl || authUser?.profilePhotoUrl;
  const photoOwner = profile?.username || authUser?.username;

  const handlePhotoProfileUpdated = useCallback((updatedProfile) => {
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
    onProfileUpdated: handlePhotoProfileUpdated
  });

  /**
   * Fetches the current authenticated student profile from GET /api/student/me.
   */
  const fetchProfile = useCallback(async (showRefreshing = false) => {
    if (!token) {
      setIsLoading(false);
      setIs401(true);
      setError('No active session token found. Please sign in to access your student dashboard.');
      return;
    }

    if (showRefreshing) {
      setIsRefreshing(true);
    } else {
      setProfile((current) => {
        if (!current) {
          setIsLoading(true);
        }
        return current;
      });
    }
    setError(null);
    setIs401(false);

    try {
      // Dispatch authenticated GET /api/student/me with Bearer token via authFetch
      const data = await authFetch('/api/student/me', { method: 'GET' });
      setProfile(data);
      if (setUser) {
        setUser(data);
      }
    } catch (err) {
      if (err.status === 401) {
        setIs401(true);
        setError(err.message || 'Session expired or invalid credentials. Please sign in again.');
      } else {
        setError(err.message || 'Unable to load student profile. Please verify your connection.');
      }
    } finally {
      setIsLoading(false);
      setIsRefreshing(false);
    }
  }, [token, authFetch, setUser]);

  /**
   * Fetches the dashboard statistics for the authenticated student from GET /api/student/dashboard-stats.
   */
  const fetchStats = useCallback(async () => {
    if (!token) {
      setIsStatsLoading(false);
      return;
    }

    setIsStatsLoading(true);
    setStatsError(null);

    try {
      const data = await getStudentDashboardStats(authFetch);
      setStats(data);
    } catch (err) {
      if (err.status === 401) {
        setIs401(true);
      }
      setStatsError(err.message || 'Unable to load dashboard statistics.');
    } finally {
      setIsStatsLoading(false);
    }
  }, [token, authFetch]);

  // Load profile and dashboard statistics on component mount
  useEffect(() => {
    fetchProfile(false);
    fetchStats();
  }, [fetchProfile, fetchStats]);

  // Refresh both profile and dashboard statistics
  const handleRefresh = useCallback(async () => {
    setActivityRefreshSignal((count) => count + 1);
    await Promise.allSettled([
      fetchProfile(true),
      fetchStats()
    ]);
  }, [fetchProfile, fetchStats]);

  // Handle explicit logout
  const handleLogout = () => {
    logout();
    if (onNavigateHome) {
      onNavigateHome();
    }
  };

  // Helper to safely format ISO registration dates
  const formatDate = (isoString) => {
    if (!isoString) return 'Active Student';
    try {
      const date = new Date(isoString);
      return date.toLocaleDateString('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric'
      });
    } catch {
      return 'Active Student';
    }
  };

  // Helper to format ISO timestamps with date and time
  const formatDateTime = (isoString) => {
    if (!isoString) return 'Date unavailable';
    try {
      const date = new Date(isoString);
      if (Number.isNaN(date.getTime())) return 'Date unavailable';
      return new Intl.DateTimeFormat('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
        hour: 'numeric',
        minute: '2-digit',
        hour12: true
      }).format(date);
    } catch {
      return 'Date unavailable';
    }
  };

  const getVerdictBadgeClass = (status) => {
    switch (status) {
      case 'ACCEPTED':
        return 'diff-pill easy';
      case 'WRONG_ANSWER':
        return 'diff-pill hard';
      case 'COMPILATION_ERROR':
      case 'RUNTIME_ERROR':
      case 'TIME_LIMIT_EXCEEDED':
      case 'MEMORY_LIMIT_EXCEEDED':
        return 'diff-pill medium';
      default:
        return 'diff-pill';
    }
  };

  // Safe navigation to problems view
  const handleGoToProblems = () => {
    if (onNavigateProblems) {
      onNavigateProblems();
    } else if (onNavigateHome) {
      onNavigateHome('problems');
    }
  };

  // Smooth scroll to the Submission History section on this page
  const handleScrollToHistory = () => {
    const el = document.getElementById('submission-history');
    if (el) {
      el.scrollIntoView({ behavior: 'smooth' });
    }
  };

  // Route student feature cards to their existing pages (scroll in-place for Activity Calendar)
  const handleFeatureNavigate = useCallback((view) => {
    if (view === 'dashboard') {
      const el = document.getElementById('activity-calendar');
      if (el) {
        el.scrollIntoView({ behavior: 'smooth' });
      }
      return;
    }
    if (onNavigateView) {
      onNavigateView(view);
      return;
    }
    if (view === 'problems') {
      if (onNavigateProblems) onNavigateProblems();
    } else if (view === 'achievements' && onNavigateAchievements) {
      onNavigateAchievements();
    }
  }, [onNavigateView, onNavigateProblems, onNavigateAchievements]);

  // ---------------------------------------------------------------------------
  // 1. LOADING STATE
  // ---------------------------------------------------------------------------
  if (isLoading && !profile) {
    return (
      <div className="dashboard-wrapper">
        <div className="dashboard-container">
          <div className="dashboard-card dashboard-loading-card">
            <div className="dashboard-spinner" aria-hidden="true"></div>
            <h2 className="profile-name">Connecting to Student Workspace…</h2>
            <p className="dashboard-subtitle">
              Authenticating student session with CodeClimb backend.
            </p>
          </div>
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // 2. ERROR / 401 STATE
  // ---------------------------------------------------------------------------
  if (error && !profile) {
    return (
      <div className="dashboard-wrapper">
        <div className="dashboard-container">
          <div className="dashboard-card dashboard-error-card">
            <div className="auth-alert error-alert" role="alert" style={{ width: '100%', maxWidth: '520px' }}>
              <span className="alert-icon">⚠</span>
              <div>
                <strong>{is401 ? 'Session Expired' : 'Unable to Load Profile'}</strong>
                <p>{error}</p>
              </div>
            </div>
            
            <div className="dashboard-hero-actions" style={{ marginTop: '1.5rem' }}>
              {is401 ? (
                <button 
                  type="button" 
                  className="btn btn-primary"
                  onClick={() => onNavigateLogin && onNavigateLogin()}
                >
                  Sign In Again →
                </button>
              ) : (
                <button 
                  type="button" 
                  className="btn btn-primary"
                  onClick={() => fetchProfile(false)}
                >
                  ↻ Try Again
                </button>
              )}
              <button 
                type="button" 
                className="btn btn-secondary"
                onClick={() => onNavigateHome && onNavigateHome()}
              >
                ← Back to Home
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // 3. AUTHENTICATED PROFILE VIEW
  // ---------------------------------------------------------------------------
  const student = profile || authUser;
  const studentName = student?.fullName || student?.username || 'Student';
  const studentInitials = studentName
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('') || 'S';

  return (
    <div className="dashboard-wrapper">
      <div className="dashboard-container">
        
        {/* Soft error banner if background refresh fails */}
        {error && profile && (
          <div className="auth-alert error-alert" role="alert" style={{ marginBottom: 0 }}>
            <span className="alert-icon">⚠</span>
            <div>
              <strong>Profile Refresh Notice</strong>
              <p>{error}</p>
            </div>
          </div>
        )}

        {/* ==================================================================
            1. REDESIGNED WELCOME HERO
            (Modern gradient, polished typography, technical JWT pill removed)
            ================================================================== */}
        <div className="dashboard-hero">
          <div className="dashboard-hero-content">
            <div className="dashboard-hero-tag">
              <span className="hero-tag-glow"></span>
              <span className="hero-tag-icon">⚡</span>
              <span>STUDENT WORKSPACE</span>
            </div>

            <div className="dashboard-identity">
              <div className="profile-avatar dashboard-hero-avatar" aria-label={`${studentName} profile photo`}>
                {activePhotoSrc ? (
                  <img className="profile-avatar-image" src={activePhotoSrc} alt={`${studentName} profile`} />
                ) : (
                  <span>{studentInitials}</span>
                )}
              </div>
              <h1 className="dashboard-title">
                Welcome back, <span className="text-gradient">{studentName}</span>!
              </h1>
            </div>
            
            {/* Student metadata pills */}
            <div className="dashboard-user-meta">
              <span className="dashboard-meta-pill" title="Verified Account Email">
                <span className="meta-icon">✉</span> {student?.email || 'No email provided'}
              </span>
              <span className="user-role-badge">
                <span className="role-dot"></span> {student?.role || 'STUDENT'}
              </span>
              <span className="dashboard-meta-pill date-pill" title="Enrollment Date">
                <span className="meta-icon">📅</span> Member since {formatDate(student?.createdAt)}
              </span>
            </div>

            <p className="dashboard-subtitle">
              Your CodeClimb workspace is ready. Practice programming fundamentals, solve challenges, and track your growth.
            </p>
            <div className="dashboard-photo-controls">
              <label className="btn btn-secondary btn-sm photo-select-btn" htmlFor="dashboard-photo-upload">
                {student?.profilePhotoUrl || activePhotoSrc ? 'Change photo' : 'Add profile photo'}
                <input
                  ref={photoInputRef}
                  id="dashboard-photo-upload"
                  className="profile-photo-input"
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={handlePhotoSelection}
                  aria-label="Choose a profile photo"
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
              {photoError && <p className="profile-photo-error" role="alert">{photoError}</p>}
            </div>
          </div>

          <div className="dashboard-hero-actions">
            <button 
              type="button" 
              className="btn btn-primary btn-sm hero-action-btn"
              onClick={handleGoToProblems}
              title="Jump into problem challenges"
            >
              <span>🧠</span> Explore Problems
            </button>
            <button 
              type="button" 
              className="btn btn-secondary btn-sm"
              onClick={handleRefresh}
              disabled={isRefreshing || isStatsLoading}
              title="Re-query profile and statistics from backend"
            >
              {isRefreshing || isStatsLoading ? (
                <>
                  <span className="btn-spinner" aria-hidden="true"></span>
                  Syncing…
                </>
              ) : (
                '↻ Refresh Dashboard'
              )}
            </button>
            <button 
              type="button" 
              className="btn btn-ghost btn-sm dashboard-logout-btn"
              onClick={handleLogout}
              title="End active session"
            >
              Log Out
            </button>
          </div>
        </div>

        {/* Soft error banner if background stats fetch fails */}
        {statsError && (
          <div className="auth-alert error-alert" role="alert" style={{ marginBottom: '1rem' }}>
            <span className="alert-icon">⚠</span>
            <div style={{ flex: 1 }}>
              <strong>Statistics Notice</strong>
              <p>{statsError}</p>
            </div>
            <button
              type="button"
              className="btn btn-secondary btn-sm"
              onClick={fetchStats}
              style={{ marginLeft: 'auto' }}
            >
              ↻ Retry
            </button>
          </div>
        )}

        {/* ==================================================================
            2. LEARNING STATISTICS (Real Data from GET /api/student/dashboard-stats)
            ================================================================== */}
        <div className="dashboard-kpi-grid">
          {/* KPI 1: Problems Solved */}
          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Problems Solved</span>
              <div className="kpi-icon icon-violet">
                <span>✓</span>
              </div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value">
                {isStatsLoading ? '…' : (stats?.distinctProblemsSolved ?? 0)}
              </span>
              <span className="kpi-value-target">
                / {isStatsLoading ? '…' : (stats?.totalProblems ?? 0)}
              </span>
            </div>
            <p className="kpi-note">
              {stats
                ? `${stats.distinctProblemsSolved} of ${stats.totalProblems} challenges solved`
                : (isStatsLoading ? 'Connecting to problem metrics…' : 'Problem statistics unavailable')}
            </p>
          </div>

          {/* KPI 2: Difficulty Breakdown */}
          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Difficulty Breakdown</span>
              <div className="kpi-icon icon-cyan">
                <span>📊</span>
              </div>
            </div>
            <div className="kpi-difficulty-pills">
              <span className="diff-pill easy" title="Easy problems solved">
                <span className="diff-dot"></span> Easy: {stats ? `${stats.difficulty?.easySolved ?? 0}/${stats.difficulty?.totalEasy ?? 0}` : (isStatsLoading ? '…' : '0/0')}
              </span>
              <span className="diff-pill medium" title="Medium problems solved">
                <span className="diff-dot"></span> Medium: {stats ? `${stats.difficulty?.mediumSolved ?? 0}/${stats.difficulty?.totalMedium ?? 0}` : (isStatsLoading ? '…' : '0/0')}
              </span>
              <span className="diff-pill hard" title="Hard problems solved">
                <span className="diff-dot"></span> Hard: {stats ? `${stats.difficulty?.hardSolved ?? 0}/${stats.difficulty?.totalHard ?? 0}` : (isStatsLoading ? '…' : '0/0')}
              </span>
            </div>
            <p className="kpi-note">
              {stats
                ? `${(stats.difficulty?.easySolved ?? 0) + (stats.difficulty?.mediumSolved ?? 0) + (stats.difficulty?.hardSolved ?? 0)} distinct challenges completed`
                : (isStatsLoading ? 'Calculating difficulty distribution…' : 'Difficulty metrics unavailable')}
            </p>
          </div>

          {/* KPI 3: Learning Streak */}
          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Learning Streak</span>
              <div className="kpi-icon icon-amber">
                <span>🔥</span>
              </div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value">
                {isStatsLoading ? '…' : (stats?.currentStreakDays ?? 0)}
              </span>
              <span className="kpi-value-target">
                {stats?.currentStreakDays === 1 ? 'Day' : 'Days'}
              </span>
            </div>
            <p className="kpi-note">
              {stats
                ? (stats.currentStreakDays > 0
                    ? '🔥 Active streak! Solve problems today to keep it going.'
                    : 'Submit an accepted solution to start your learning streak!')
                : (isStatsLoading ? 'Calculating streak…' : 'Streak tracking unavailable')}
            </p>
          </div>

          {/* KPI 4: Submissions & Accuracy */}
          <div className="kpi-card">
            <div className="kpi-header">
              <span className="kpi-title">Submissions & Accuracy</span>
              <div className="kpi-icon icon-emerald">
                <span>🎯</span>
              </div>
            </div>
            <div className="kpi-value-row">
              <span className="kpi-value standing-active">
                {isStatsLoading ? '…' : `${stats?.successRate ?? 0}%`}
              </span>
              <span className="kpi-value-target">success rate</span>
            </div>
            <div className="kpi-difficulty-pills" style={{ marginTop: '0.2rem' }}>
              <span className="diff-pill easy" title="Accepted submissions">
                <span className="diff-dot"></span> {stats?.acceptedSubmissions ?? 0} Accepted
              </span>
              <span className="diff-pill medium" title="Wrong answer submissions">
                <span className="diff-dot"></span> {stats?.wrongAnswerSubmissions ?? 0} WA
              </span>
              <span className="diff-pill hard" title="Error submissions">
                <span className="diff-dot"></span> {stats?.otherErrorSubmissions ?? 0} Errors
              </span>
            </div>
            <p className="kpi-note">
              {stats
                ? `${stats.totalSubmissions} total submission${stats.totalSubmissions === 1 ? '' : 's'} recorded`
                : (isStatsLoading ? 'Aggregating submissions…' : 'Submission metrics unavailable')}
            </p>
          </div>
        </div>

        {/* ==================================================================
            2A. STUDENT FEATURE CARDS (ALL 8 FEATURES)
            ================================================================== */}
        <Features variant="dashboard" onNavigateView={handleFeatureNavigate} />

        {/* ==================================================================
            2B. TOPIC-WISE PERFORMANCE ANALYTICS
            ================================================================== */}
        <TopicPerformanceSection
          stats={stats}
          isLoading={isStatsLoading}
          error={statsError}
          onRetry={fetchStats}
          onExploreProblems={handleGoToProblems}
          variant="compact"
        />

        {/* ==================================================================
            2C. CODING ACTIVITY CALENDAR
            ================================================================== */}
        <div id="activity-calendar">
          <ActivityCalendarSection
            authFetch={authFetch}
            sessionKey={sessionKey}
            refreshSignal={activityRefreshSignal}
          />
        </div>

        {/* ==================================================================
            2D. ACHIEVEMENTS & BADGES SUMMARY
            ================================================================== */}
        <AchievementSummaryCard
          authFetch={authFetch}
          sessionKey={sessionKey}
          refreshSignal={activityRefreshSignal}
          onViewAchievements={onNavigateAchievements}
        />

        {/* ==================================================================
            3. MAIN BODY: QUICK ACTIONS, PROFILE & RECENT ACTIVITY
            ================================================================== */}
        <div className="dashboard-main-layout">

          {/* Quick Actions Hub & Recent Activity */}
          <div className="dashboard-column">
            
            {/* Redesigned Quick Actions Hub */}
            <div className="dashboard-card">
              <div className="dashboard-section-header">
                <span className="dashboard-section-eyebrow">QUICK ACTIONS</span>
                <h3 className="dashboard-section-title">Next Steps</h3>
                <p className="dashboard-section-desc">
                  Jump directly to your coding challenges, submission history, and profile.
                </p>
              </div>

              <div className="dashboard-actions-grid">
                <div 
                  className="action-tile action-tile-primary" 
                  onClick={handleGoToProblems}
                  role="button" 
                  tabIndex={0}
                  onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') handleGoToProblems(); }}
                  title="Explore coding challenges"
                >
                  <div className="action-tile-icon icon-violet">🧠</div>
                  <div className="action-tile-body">
                    <h4>Explore Problems</h4>
                    <p>Browse available coding challenges, filter by difficulty, and view your solved status.</p>
                  </div>
                  <span className="action-arrow">→</span>
                </div>

                <div 
                  className="action-tile" 
                  onClick={handleScrollToHistory}
                  role="button" 
                  tabIndex={0}
                  onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') handleScrollToHistory(); }}
                  title="Scroll to submission history"
                >
                  <div className="action-tile-icon icon-cyan">📜</div>
                  <div className="action-tile-body">
                    <h4>Submission History</h4>
                    <p>Review past verdicts, execution time, memory usage, and submitted code.</p>
                  </div>
                  <span className="action-arrow">↓</span>
                </div>

                {onNavigateProfile && (
                  <div 
                    className="action-tile" 
                    onClick={onNavigateProfile}
                    role="button" 
                    tabIndex={0}
                    onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') onNavigateProfile(); }}
                    title="Open student profile settings"
                  >
                    <div className="action-tile-icon icon-amber">⚙️</div>
                    <div className="action-tile-body">
                      <h4>Manage Profile</h4>
                      <p>Edit your name and email, upload a photo, or update your password.</p>
                    </div>
                    <span className="action-arrow">→</span>
                  </div>
                )}

                <div 
                  className="action-tile" 
                  onClick={() => setShowProfileDetails(prev => !prev)} 
                  role="button" 
                  tabIndex={0}
                  onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') setShowProfileDetails(prev => !prev); }}
                  title="Toggle student account details"
                >
                  <div className="action-tile-icon icon-emerald">👤</div>
                  <div className="action-tile-body">
                    <h4>{showProfileDetails ? 'Hide Profile Details' : 'View Profile Details'}</h4>
                    <p>Inspect verified student metadata returned by Spring Boot.</p>
                  </div>
                  <span className="action-arrow">{showProfileDetails ? '▲' : '▼'}</span>
                </div>
              </div>
            </div>

            {/* Toggleable Profile Details Card */}
            {showProfileDetails && (
              <div className="dashboard-card profile-card" style={{ animation: 'fadeIn 0.25s ease' }}>
                <div className="dashboard-card-header">
                  <div className="profile-avatar">
                    {activePhotoSrc ? (
                      <img className="profile-avatar-image" src={activePhotoSrc} alt={`${studentName} profile`} />
                    ) : (
                      <span>{studentInitials}</span>
                    )}
                  </div>
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <h3 className="profile-name">{student?.fullName || 'Student'}</h3>
                    <span className="profile-username">@{student?.username || 'coder'}</span>
                  </div>
                  <span className="user-role-badge">{student?.role || 'STUDENT'}</span>
                </div>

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
                    <span className="detail-value">{student?.username || 'N/A'}</span>
                  </div>
                  <div className="profile-detail-item">
                    <span className="detail-label">Account Role</span>
                    <span className="detail-value">{student?.role || 'STUDENT'}</span>
                  </div>
                  <div className="profile-detail-item">
                    <span className="detail-label">Registration Date</span>
                    <span className="detail-value">{formatDate(student?.createdAt)}</span>
                  </div>
                </div>
                {onNavigateProfile && (
                  <div style={{ marginTop: '1rem' }}>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      onClick={onNavigateProfile}
                    >
                      Manage Profile →
                    </button>
                  </div>
                )}
              </div>
            )}

            {/* Redesigned Recent Activity Timeline */}
            <div className="dashboard-card">
              <div className="dashboard-section-header">
                <span className="dashboard-section-eyebrow">STUDENT TIMELINE</span>
                <h3 className="dashboard-section-title">Recent Activity</h3>
                <p className="dashboard-section-desc">
                  Your platform milestones and recent activity history.
                </p>
              </div>

              <div className="activity-timeline">
                {/* Loading state for recent submissions */}
                {isStatsLoading && (
                  <div className="activity-card" style={{ opacity: 0.75 }}>
                    <div className="activity-card-icon">
                      <span className="btn-spinner" aria-hidden="true"></span>
                    </div>
                    <div className="activity-card-body">
                      <h4 className="activity-card-title">Loading recent submissions…</h4>
                      <p className="activity-card-detail">Fetching your latest submission activity from the backend.</p>
                    </div>
                  </div>
                )}

                {/* Real Recent Submissions from GET /api/student/dashboard-stats */}
                {!isStatsLoading && stats?.recentSubmissions && stats.recentSubmissions.length > 0 && (
                  stats.recentSubmissions.map((sub) => (
                    <div key={sub.id} className="activity-card submission-recent-card">
                      <div className={`activity-card-icon ${sub.status === 'ACCEPTED' ? 'milestone' : ''}`}>
                        <span>{sub.status === 'ACCEPTED' ? '✓' : sub.status === 'WRONG_ANSWER' ? '✗' : '⚠'}</span>
                      </div>
                      <div className="activity-card-body">
                        <div className="activity-title-row">
                          <h4 className="activity-card-title">{sub.problemTitle || `Problem #${sub.problemId}`}</h4>
                          <span className={getVerdictBadgeClass(sub.status)}>{formatVerdict(sub.status)}</span>
                          {sub.difficulty && (
                            <span className={`diff-pill ${sub.difficulty.toLowerCase()}`}>
                              {sub.difficulty}
                            </span>
                          )}
                        </div>
                        <p className="activity-card-detail">
                          Submitted in <code>{sub.language}</code>
                          {sub.executionTimeMs != null && ` • ${sub.executionTimeMs} ms`}
                          {sub.memoryKb != null && ` • ${formatMemoryUsage(sub.memoryKb)}`}
                        </p>
                        <span className="activity-card-meta">
                          {formatDateTime(sub.submittedAt)}
                        </span>
                      </div>
                    </div>
                  ))
                )}

                {/* Empty State when student has 0 submissions */}
                {!isStatsLoading && (!stats?.recentSubmissions || stats.recentSubmissions.length === 0) && (
                  <div className="activity-card empty-activity-card">
                    <div className="activity-card-icon empty-icon-wrap">
                      <span>📝</span>
                    </div>
                    <div className="activity-card-body">
                      <div className="activity-title-row">
                        <h4 className="activity-card-title">No submissions yet</h4>
                      </div>
                      <p className="activity-card-detail">
                        You haven&apos;t submitted any solutions yet. Jump into the problems catalog to practice and build your learning streak!
                      </p>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm activity-cta-btn"
                        onClick={handleGoToProblems}
                      >
                        <span>🧠</span> Explore Problems →
                      </button>
                    </div>
                  </div>
                )}

                {/* Milestone: Registration Date from createdAt */}
                <div className="activity-card milestone-card">
                  <div className="activity-card-icon milestone">
                    <span>🎉</span>
                  </div>
                  <div className="activity-card-body">
                    <div className="activity-title-row">
                      <h4 className="activity-card-title">Enrolled on CodeClimb</h4>
                      <span className="activity-tag-verified">VERIFIED</span>
                    </div>
                    <p className="activity-card-detail">
                      Student account successfully created with role <code>{student?.role || 'STUDENT'}</code>.
                    </p>
                    <span className="activity-card-meta">
                      Joined on {formatDate(student?.createdAt)}
                    </span>
                  </div>
                </div>

              </div>
            </div>

            <div id="submission-history">
              <SubmissionHistory onNavigateWorkspace={onNavigateWorkspace} />
            </div>
          </div>
        </div>

      </div>
    </div>
  );
}

export default Dashboard;
