import { useState, useCallback, useEffect } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import { BookmarkProvider } from './context/BookmarkContext';
import { isAdminRole } from './utils/auth';
import Navbar from './components/Navbar';
import Hero from './components/Hero';
import {
  HowItWorksSection,
  LanguagesSection,
  TechStackSection
} from './components/LandingSections';
import CtaSection from './components/CtaSection';
import Footer from './components/Footer';
import Login from './components/Login';
import Register from './components/Register';
import Dashboard from './components/Dashboard';
import Problems from './components/Problems';
import BookmarkedProblems from './components/BookmarkedProblems';
import Roadmap from './pages/Roadmap';
import Leaderboard from './pages/Leaderboard';
import Notes from './pages/Notes';
import Achievements from './pages/Achievements';
import Contests from './pages/Contests';
import ContestWorkspace from './components/ContestWorkspace';
import AdminContests from './pages/AdminContests';
import AdminProblems from './pages/AdminProblems';
import Profile from './pages/Profile';
import './App.css';

/**
 * Protected View Guard
 * 
 * Guards private views (like Student Dashboard) from unauthenticated access.
 * If authentication is missing or the token is cleared, redirects to Login.
 * Home, Login, and Register are public views.
 */
function ProtectedView({ children, onRedirectLogin }) {
  const { isAuthenticated } = useAuth();

  useEffect(() => {
    if (!isAuthenticated) onRedirectLogin();
  }, [isAuthenticated, onRedirectLogin]);

  if (!isAuthenticated) return null;

  return children;
}

/**
 * Admin Route Guard
 * 
 * Guards administrative views from unauthenticated and unauthorized access.
 * - If not authenticated: redirects to Login.
 * - If authenticated but role is NOT ADMIN: redirects away to Student Dashboard.
 * - Only authenticated users with ADMIN role can view children.
 */
function AdminRoute({ children, onRedirectLogin, onRedirectUnauthorized }) {
  const { isAuthenticated, isAdmin } = useAuth();

  useEffect(() => {
    if (!isAuthenticated) {
      onRedirectLogin();
    } else if (!isAdmin) {
      onRedirectUnauthorized();
    }
  }, [isAuthenticated, isAdmin, onRedirectLogin, onRedirectUnauthorized]);

  if (!isAuthenticated || !isAdmin) return null;

  return children;
}

function StudentRoute({ children, onRedirectLogin, onRedirectAdmin }) {
  const { isAuthenticated, isAdmin } = useAuth();

  useEffect(() => {
    if (!isAuthenticated) {
      onRedirectLogin();
    } else if (isAdmin) {
      onRedirectAdmin();
    }
  }, [isAuthenticated, isAdmin, onRedirectLogin, onRedirectAdmin]);

  if (!isAuthenticated || isAdmin) return null;

  return children;
}

function getRouteFromPath() {
  const path = window.location.pathname;
  const solveMatch = path.match(/^\/problems\/([^/]+)\/solve\/?$/);
  if (solveMatch) {
    let problemId = solveMatch[1];
    try {
      problemId = decodeURIComponent(problemId);
    } catch {
      // Keep malformed path segments intact so the API can return a validation error.
    }
    return { view: 'problems', problemId, workspace: true };
  }

  const problemMatch = path.match(/^\/problems\/([^/]+)\/?$/);
  if (problemMatch) {
    let problemId = problemMatch[1];
    try {
      problemId = decodeURIComponent(problemId);
    } catch {
      // Keep malformed path segments intact so the API can return a validation error.
    }
    return { view: 'problems', problemId, workspace: false };
  }
  if (path === '/problems' || path === '/problems/') return { view: 'problems', problemId: null, workspace: false };
  if (path === '/bookmarks' || path === '/bookmarks/') return { view: 'bookmarks', problemId: null, workspace: false };
  if (path === '/roadmap' || path === '/roadmap/') return { view: 'roadmap', problemId: null, workspace: false };
  if (path === '/leaderboard' || path === '/leaderboard/') return { view: 'leaderboard', problemId: null, workspace: false };
  if (path === '/notes' || path === '/notes/') return { view: 'notes', problemId: null, workspace: false };
  if (path === '/achievements' || path === '/achievements/') return { view: 'achievements', problemId: null, workspace: false };
  const contestProblemMatch = path.match(/^\/contests\/([^/]+)\/problems\/([^/]+)\/?$/);
  if (contestProblemMatch) {
    return {
      view: 'contest-workspace',
      contestId: decodeURIComponent(contestProblemMatch[1]),
      problemId: decodeURIComponent(contestProblemMatch[2]),
      workspace: true
    };
  }
  const contestDetailMatch = path.match(/^\/contests\/([^/]+)\/?$/);
  if (contestDetailMatch) {
    return {
      view: 'contests',
      contestId: decodeURIComponent(contestDetailMatch[1]),
      problemId: null,
      workspace: false
    };
  }
  if (path === '/contests' || path === '/contests/') return { view: 'contests', contestId: null, problemId: null, workspace: false };
  if (path === '/admin/contests' || path === '/admin/contests/') return { view: 'admin-contests', contestId: null, problemId: null, workspace: false };
  if (path === '/admin' || path === '/admin/') return { view: 'admin', problemId: null, workspace: false };
  if (path === '/profile' || path === '/profile/') return { view: 'profile', problemId: null, workspace: false };
  if (path === '/login') return { view: 'login', problemId: null, workspace: false };
  if (path === '/register') return { view: 'register', problemId: null, workspace: false };
  if (path === '/dashboard') return { view: 'dashboard', problemId: null, workspace: false };
  return { view: 'home', problemId: null, workspace: false };
}

function getPathForView(view, anchor = null) {
  const basePath = {
    home: '/',
    login: '/login',
    register: '/register',
    dashboard: '/dashboard',
    profile: '/profile',
    problems: '/problems',
    bookmarks: '/bookmarks',
    roadmap: '/roadmap',
    leaderboard: '/leaderboard',
    notes: '/notes',
    achievements: '/achievements',
    contests: '/contests',
    'admin-contests': '/admin/contests',
    admin: '/admin'
  }[view] || '/';
  return view === 'home' && anchor ? `${basePath}#${encodeURIComponent(anchor)}` : basePath;
}

/**
 * App Content Component
 * 
 * Houses the application shell and view router within the AuthProvider.
 */
function AppContent() {
  const [initialRoute] = useState(getRouteFromPath);
  const [currentView, setCurrentView] = useState(initialRoute.view);
  const [contestId, setContestId] = useState(initialRoute.contestId || null);
  const [problemId, setProblemId] = useState(initialRoute.problemId);
  const [isWorkspace, setIsWorkspace] = useState(initialRoute.workspace);

  const navigateTo = useCallback((view, anchor = null, replace = false) => {
    setCurrentView(view);
    setContestId(null);
    setProblemId(null);
    setIsWorkspace(false);
    const path = getPathForView(view, anchor);
    window.history[replace ? 'replaceState' : 'pushState']({ view }, '', path);

    if (anchor && view === 'home') {
      setTimeout(() => {
        const el = document.getElementById(anchor);
        if (el) {
          el.scrollIntoView({ behavior: 'smooth' });
        }
      }, 50);
    } else {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }, []);

  const navigateToProblem = useCallback((id) => {
    setCurrentView('problems');
    setProblemId(String(id));
    setIsWorkspace(false);
    window.history.pushState({ view: 'problems', problemId: String(id) }, '', `/problems/${encodeURIComponent(id)}`);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, []);

  const navigateToWorkspace = useCallback((id) => {
    setCurrentView('problems');
    setContestId(null);
    setProblemId(String(id));
    setIsWorkspace(true);
    window.history.pushState(
      { view: 'problems', problemId: String(id), workspace: true },
      '',
      `/problems/${encodeURIComponent(id)}/solve`
    );
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, []);

  const navigateToContest = useCallback((cid) => {
    setCurrentView('contests');
    setContestId(String(cid));
    setProblemId(null);
    setIsWorkspace(false);
    window.history.pushState({ view: 'contests', contestId: String(cid) }, '', `/contests/${encodeURIComponent(cid)}`);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, []);

  const navigateToContestProblem = useCallback((cid, pid) => {
    setCurrentView('contest-workspace');
    setContestId(String(cid));
    setProblemId(String(pid));
    setIsWorkspace(true);
    window.history.pushState(
      { view: 'contest-workspace', contestId: String(cid), problemId: String(pid) },
      '',
      `/contests/${encodeURIComponent(cid)}/problems/${encodeURIComponent(pid)}`
    );
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }, []);

  useEffect(() => {
    const handlePopState = () => {
      const route = getRouteFromPath();
      setCurrentView(route.view);
      setContestId(route.contestId || null);
      setProblemId(route.problemId);
      setIsWorkspace(route.workspace);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    };
    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  return (
    <div className="app-layout">
      {/* Navigation Bar - Stays persistent across all views */}
      <Navbar
        onAuthClick={navigateTo}
        onNavigateHome={(anchor) => navigateTo('home', typeof anchor === 'string' ? anchor : null)}
        currentView={currentView}
      />

      {/* Dynamic Main Content Based on Current View */}
      <main>
        {currentView === 'home' && (
          <>
            <Hero
              onGetStarted={navigateTo}
              onBrowseProblems={() => navigateTo('problems')}
              onExploreFeatures={() => {
                const el = document.getElementById('how-it-works');
                if (el) el.scrollIntoView({ behavior: 'smooth' });
              }}
            />
            <HowItWorksSection />
            <LanguagesSection />
            <TechStackSection />
            <CtaSection onRegister={navigateTo} />
          </>
        )}

        {currentView === 'login' && (
          <Login
            onNavigateHome={() => navigateTo('home')}
            onNavigateRegister={() => navigateTo('register')}
            onLoginSuccess={(loggedInUser) => {
              if (isAdminRole(loggedInUser?.role)) {
                navigateTo('admin');
              } else {
                navigateTo('dashboard');
              }
            }}
          />
        )}

        {currentView === 'register' && (
          <Register
            onNavigateHome={() => navigateTo('home')}
            onNavigateLogin={() => navigateTo('login')}
          />
        )}

        {currentView === 'admin' && (
          <AdminRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectUnauthorized={() => navigateTo('dashboard', null, true)}
          >
            <AdminProblems
              onNavigateDashboard={() => navigateTo('dashboard')}
              onNavigateProblem={navigateToProblem}
              onNavigateAdminContests={() => navigateTo('admin-contests')}
            />
          </AdminRoute>
        )}

        {currentView === 'admin-contests' && (
          <AdminRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectUnauthorized={() => navigateTo('dashboard', null, true)}
          >
            <AdminContests
              onNavigateProblems={() => navigateTo('admin')}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </AdminRoute>
        )}

        {currentView === 'dashboard' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin', null, true)}
          >
            <Dashboard
              onNavigateHome={(anchor) => navigateTo('home', typeof anchor === 'string' ? anchor : null)}
              onNavigateLogin={() => navigateTo('login')}
              onNavigateProblems={() => navigateTo('problems')}
              onNavigateProfile={() => navigateTo('profile')}
              onNavigateWorkspace={navigateToWorkspace}
              onNavigateAchievements={() => navigateTo('achievements')}
              onNavigateView={navigateTo}
            />
          </StudentRoute>
        )}

        {currentView === 'profile' && (
          <ProtectedView onRedirectLogin={() => navigateTo('login', null, true)}>
            <Profile
              onNavigateDashboard={() => navigateTo('dashboard')}
              onNavigateProblems={() => navigateTo('problems')}
              onNavigateLogin={() => navigateTo('login')}
            />
          </ProtectedView>
        )}

        {currentView === 'problems' && (
          <ProtectedView onRedirectLogin={() => navigateTo('login', null, true)}>
            <Problems
              problemId={problemId}
              isWorkspace={isWorkspace}
              onNavigateProblem={navigateToProblem}
              onNavigateWorkspace={navigateToWorkspace}
              onNavigateProblems={() => navigateTo('problems', null, true)}
              onNavigateBookmarks={() => navigateTo('bookmarks')}
              onNavigateDetails={() => {
                if (problemId) navigateToProblem(problemId);
              }}
              onNavigateDashboard={() => navigateTo('dashboard')}
              onNavigateSubmissionHistory={() => navigateTo('dashboard', 'submission-history')}
            />
          </ProtectedView>
        )}

        {currentView === 'bookmarks' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin', null, true)}
          >
            <BookmarkedProblems
              onNavigateProblem={navigateToProblem}
              onNavigateWorkspace={navigateToWorkspace}
              onNavigateProblems={() => navigateTo('problems')}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </StudentRoute>
        )}

        {currentView === 'roadmap' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin', null, true)}
          >
            <Roadmap
              onNavigateWorkspace={navigateToWorkspace}
              onNavigateProblems={() => navigateTo('problems')}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </StudentRoute>
        )}

        {currentView === 'leaderboard' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin', null, true)}
          >
            <Leaderboard
              onNavigateProblems={() => navigateTo('problems')}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </StudentRoute>
        )}

        {currentView === 'notes' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin', null, true)}
          >
            <Notes
              onNavigateProblem={navigateToProblem}
              onNavigateWorkspace={navigateToWorkspace}
              onNavigateProblems={() => navigateTo('problems')}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </StudentRoute>
        )}

        {currentView === 'achievements' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin', null, true)}
          >
            <Achievements
              onNavigateDashboard={() => navigateTo('dashboard')}
              onNavigateProblems={() => navigateTo('problems')}
            />
          </StudentRoute>
        )}

        {currentView === 'contests' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin-contests', null, true)}
          >
            <Contests
              contestId={contestId}
              onNavigateContest={navigateToContest}
              onNavigateContests={() => navigateTo('contests')}
              onNavigateProblem={navigateToContestProblem}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </StudentRoute>
        )}

        {currentView === 'contest-workspace' && (
          <StudentRoute
            onRedirectLogin={() => navigateTo('login', null, true)}
            onRedirectAdmin={() => navigateTo('admin-contests', null, true)}
          >
            <ContestWorkspace
              contestId={contestId}
              problemId={problemId}
              onNavigateContest={navigateToContest}
              onNavigateContests={() => navigateTo('contests')}
              onNavigateProblem={navigateToContestProblem}
              onNavigateDashboard={() => navigateTo('dashboard')}
            />
          </StudentRoute>
        )}
      </main>

      {/* Site Footer - Stays persistent across all views */}
      <Footer
        onNavigateProblems={() => navigateTo('problems')}
        onNavigateView={navigateTo}
      />
    </div>
  );
}

/**
 * App Root Component
 * 
 * Wraps the entire application with AuthProvider for in-memory session management.
 */
function App() {
  return (
    <AuthProvider>
      <BookmarkProvider>
        <AppContent />
      </BookmarkProvider>
    </AuthProvider>
  );
}

export default App;
