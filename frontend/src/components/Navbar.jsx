import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { normalizeRole } from '../utils/auth';
import CodeClimbLogo from './CodeClimbLogo';

/**
 * Minimal Navigation Bar
 *
 * Keeps only the CodeClimb logo, Home, and role-appropriate account actions:
 * - Guests: Log In, Register
 * - Students: Profile, Log Out
 * - Admins: Admin Portal (preserves admin functionality), Profile, Log Out
 */
function Navbar({ onAuthClick, onNavigateHome, currentView }) {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const { user, isAuthenticated, isAdmin, logout } = useAuth();

  const toggleMobileMenu = () => {
    setMobileMenuOpen((prev) => !prev);
  };

  const handleNavigate = (view) => {
    setMobileMenuOpen(false);
    if (view === 'home') {
      if (onNavigateHome) onNavigateHome();
      return;
    }
    onAuthClick(view);
  };

  const handleLogout = () => {
    logout();
    setMobileMenuOpen(false);
    if (onNavigateHome) {
      onNavigateHome();
    }
  };

  return (
    <header className="navbar-container">
      <div className="navbar-content">
        <a
          href="/"
          className="navbar-brand"
          onClick={(e) => {
            e.preventDefault();
            handleNavigate('home');
          }}
          title="Return to CodeClimb Home"
        >
          <CodeClimbLogo size={36} />
        </a>

        <div className="navbar-actions">
          <button
            type="button"
            className={`btn btn-ghost btn-sm ${currentView === 'home' ? 'btn-active-auth' : ''}`}
            onClick={() => handleNavigate('home')}
          >
            Home
          </button>

          {isAuthenticated ? (
            <>
              {isAdmin && (
                <button
                  type="button"
                  className={`btn btn-secondary btn-sm nav-admin-btn ${currentView === 'admin' || currentView === 'admin-contests' ? 'btn-active-auth' : ''}`}
                  onClick={() => handleNavigate('admin')}
                  title="Open Admin Console"
                >
                  Admin Portal
                </button>
              )}
              <button
                type="button"
                className={`nav-user-chip ${currentView === 'profile' ? 'btn-active-auth' : ''}`}
                onClick={() => handleNavigate('profile')}
                title="View Profile"
              >
                <span className="user-chip-icon" aria-hidden="true">{isAdmin ? '🛡️' : '👤'}</span>
                <span className="user-chip-name">{user?.fullName || user?.username || 'Profile'}</span>
                {isAdmin && <span className="nav-admin-badge">ADMIN</span>}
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
                className={`btn btn-ghost btn-sm ${currentView === 'login' ? 'btn-active-auth' : ''}`}
                onClick={() => handleNavigate('login')}
              >
                Log In
              </button>
              <button
                type="button"
                className={`btn btn-primary btn-sm ${currentView === 'register' ? 'btn-active-auth' : ''}`}
                onClick={() => handleNavigate('register')}
              >
                Register
              </button>
            </>
          )}
        </div>

        <button
          type="button"
          className="mobile-toggle"
          aria-label="Toggle navigation menu"
          aria-expanded={mobileMenuOpen}
          onClick={toggleMobileMenu}
        >
          <span className={`hamburger-bar ${mobileMenuOpen ? 'open' : ''}`} />
        </button>
      </div>

      {mobileMenuOpen && (
        <div className="mobile-menu">
          <div className="mobile-actions">
            <button
              type="button"
              className={`btn btn-secondary btn-full ${currentView === 'home' ? 'btn-active-auth' : ''}`}
              onClick={() => handleNavigate('home')}
            >
              Home
            </button>

            {isAuthenticated ? (
              <>
                <div className="mobile-user-info">
                  <span className="user-chip-icon" aria-hidden="true">{isAdmin ? '🛡️' : '👤'}</span>
                  <span className="mobile-user-name">{user?.fullName || user?.username}</span>
                  <span className={`user-role-badge ${isAdmin ? 'user-role-badge-admin' : ''}`}>
                    {normalizeRole(user?.role) || 'STUDENT'}
                  </span>
                </div>
                {isAdmin && (
                  <button
                    type="button"
                    className={`btn btn-secondary btn-full nav-admin-btn ${currentView === 'admin' || currentView === 'admin-contests' ? 'btn-active-auth' : ''}`}
                    onClick={() => handleNavigate('admin')}
                  >
                    Admin Portal
                  </button>
                )}
                <button
                  type="button"
                  className={`btn btn-secondary btn-full ${currentView === 'profile' ? 'btn-active-auth' : ''}`}
                  onClick={() => handleNavigate('profile')}
                >
                  Profile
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
                  onClick={() => handleNavigate('login')}
                >
                  Log In
                </button>
                <button
                  type="button"
                  className="btn btn-primary btn-full"
                  onClick={() => handleNavigate('register')}
                >
                  Register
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
