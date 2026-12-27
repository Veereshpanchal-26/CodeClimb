import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { normalizeRole } from '../utils/auth';

/**
 * Navbar Component
 * 
 * Demonstrates:
 * 1. Functional component definition
 * 2. React useState hook for mobile menu toggle
 * 3. Conditional class rendering based on state
 * 4. Multi-language platform branding badge
 * 5. Authentication-Aware Navigation: Toggles between Login/Register and Student Profile/Logout
 *
 * Note: Platform section links (Tracks, Problems, Battle Arena, Leaderboard)
 * live in the student Dashboard quick actions, not in the public navbar.
 */
function Navbar({ onAuthClick, onNavigateHome, currentView }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const { user, isAuthenticated, isAdmin, logout } = useAuth();

  const toggleMobileMenu = () => {
    setMobileMenuOpen((prev) => !prev);
  };

  const handleLogout = () => {
    logout();
    if (onNavigateHome) {
      onNavigateHome();
    }
    setMobileMenuOpen(false);
  };

  return (
    <header className="navbar-container">
      <div className="navbar-content">
        {/* Brand Logo - Navigates to Landing Page */}
        <a 
          href="#" 
          className="navbar-brand" 
          onClick={(e) => { e.preventDefault(); if (onNavigateHome) onNavigateHome(); }}
          title="Return to CodeClimb Home"
        >
          <div className="brand-icon">
            <span>&lt;/&gt;</span>
          </div>
          <span className="brand-name">
            Code<span className="brand-highlight">Climb</span>
          </span>
          <span className="brand-badge brand-badge-multi">MULTI-LANGUAGE</span>
        </a>

        {/* Desktop Action Buttons */}
        <div className="navbar-actions">
          {isAuthenticated ? (
            <>
              <button 
                type="button" 
                className={`nav-user-chip ${!isAdmin && currentView === 'profile' ? 'btn-active-auth' : ''}`}
                onClick={() => onAuthClick(isAdmin ? 'admin' : 'profile')}
                title={isAdmin ? "Admin Portal" : "View Student Profile"}
              >
                <span className="user-chip-icon">{isAdmin ? '🛡️' : '👤'}</span>
                <span className="user-chip-name">{user?.fullName || user?.username}</span>
                {isAdmin && <span className="nav-admin-badge">ADMIN</span>}
              </button>
              {isAdmin && (
                <button 
                  type="button" 
                  className={`btn btn-secondary btn-sm nav-admin-btn ${currentView === 'admin' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('admin')}
                  title="CodeClimb Admin Portal"
                >
                  Admin
                </button>
              )}
              {isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'admin-contests' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('admin-contests')}
                  title="Manage Coding Contests"
                >
                  Contests
                </button>
              )}
              {!isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'contests' || currentView === 'contest-workspace' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('contests')}
                  title="Coding Contests"
                >
                  Contests
                </button>
              )}
              {!isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'roadmap' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('roadmap')}
                  title="DSA Learning Roadmap"
                >
                  Roadmap
                </button>
              )}
              {!isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'leaderboard' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('leaderboard')}
                  title="Student Leaderboard"
                >
                  Leaderboard
                </button>
              )}
              {!isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'notes' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('notes')}
                  title="Personal Study Notes"
                >
                  Notes
                </button>
              )}
              {!isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'achievements' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('achievements')}
                  title="Achievements and Badges"
                >
                  Badges
                </button>
              )}
              {!isAdmin && (
                <button
                  type="button"
                  className={`btn btn-ghost btn-sm ${currentView === 'bookmarks' ? 'btn-active-auth' : ''}`}
                  onClick={() => onAuthClick('bookmarks')}
                  title="View Saved Problems"
                >
                  Bookmarks
                </button>
              )}
              <button 
                type="button" 
                className={`btn btn-secondary btn-sm ${currentView === 'dashboard' ? 'btn-active-auth' : ''}`}
                onClick={() => onAuthClick('dashboard')}
              >
                Dashboard
              </button>
              <button 
                type="button" 
                className="btn btn-ghost btn-sm nav-logout-btn" 
                onClick={handleLogout}
              >
                Log Out
              </button>
            </>
          ) : (
            <>
              <button 
                type="button" 
                className={`btn btn-ghost ${currentView === 'login' ? 'btn-active-auth' : ''}`} 
                onClick={() => onAuthClick('login')}
              >
                Log In
              </button>
              <button 
                type="button" 
                className={`btn btn-primary ${currentView === 'register' ? 'btn-active-auth' : ''}`} 
                onClick={() => onAuthClick('register')}
              >
                Register
              </button>
            </>
          )}
        </div>

        {/* Mobile Hamburger Toggle Button */}
        <button 
          type="button" 
          className="mobile-toggle"
          aria-label="Toggle navigation menu"
          onClick={toggleMobileMenu}
        >
          <span className={`hamburger-bar ${mobileMenuOpen ? 'open' : ''}`}></span>
        </button>
      </div>

      {/* Mobile Menu Dropdown */}
      {mobileMenuOpen && (
        <div className="mobile-menu">
          <div className="mobile-actions">
            {isAuthenticated ? (
              <>
                <div className="mobile-user-info">
                  <span className="user-chip-icon">{isAdmin ? '🛡️' : '👤'}</span>
                  <span className="mobile-user-name">{user?.fullName || user?.username}</span>
                  <span className={`user-role-badge ${isAdmin ? 'user-role-badge-admin' : ''}`}>
                    {normalizeRole(user?.role) || 'STUDENT'}
                  </span>
                </div>
                {isAdmin && (
                  <button 
                    type="button" 
                    className={`btn btn-secondary btn-full nav-admin-btn ${currentView === 'admin' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('admin'); }}
                  >
                    🛡️ Admin Portal
                  </button>
                )}
                {!isAdmin && (
                  <button 
                    type="button" 
                    className={`btn btn-secondary btn-full ${currentView === 'profile' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('profile'); }}
                  >
                    Profile
                  </button>
                )}
                {isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'admin-contests' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('admin-contests'); }}
                  >
                    🏆 Manage Contests
                  </button>
                )}
                {!isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'contests' || currentView === 'contest-workspace' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('contests'); }}
                  >
                    Contests
                  </button>
                )}
                {!isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'roadmap' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('roadmap'); }}
                  >
                    Roadmap
                  </button>
                )}
                {!isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'leaderboard' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('leaderboard'); }}
                  >
                    Leaderboard
                  </button>
                )}
                {!isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'notes' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('notes'); }}
                  >
                    Notes
                  </button>
                )}
                {!isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'achievements' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('achievements'); }}
                  >
                    Badges
                  </button>
                )}
                {!isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full ${currentView === 'bookmarks' ? 'btn-active-auth' : ''}`}
                    onClick={() => { setMobileMenuOpen(false); onAuthClick('bookmarks'); }}
                  >
                    Bookmarks
                  </button>
                )}
                <button 
                  type="button" 
                  className="btn btn-secondary btn-full" 
                  onClick={() => { setMobileMenuOpen(false); onAuthClick('dashboard'); }}
                >
                  Dashboard
                </button>
                <button 
                  type="button" 
                  className="btn btn-ghost btn-full" 
                  onClick={handleLogout}
                >
                  Log Out
                </button>
              </>
            ) : (
              <>
                <button 
                  type="button" 
                  className="btn btn-ghost btn-full" 
                  onClick={() => { setMobileMenuOpen(false); onAuthClick('login'); }}
                >
                  Log In
                </button>
                <button 
                  type="button" 
                  className="btn btn-primary btn-full" 
                  onClick={() => { setMobileMenuOpen(false); onAuthClick('register'); }}
                >
                  Register Free
                </button>
              </>
            )}
          </div>
        </div>
      )}
    </header>
  );
}

export default Navbar;
