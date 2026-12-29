import CodeClimbLogo from './CodeClimbLogo';

function Footer({ onNavigateProblems, onNavigateView }) {
  const go = (view) => {
    if (onNavigateView) {
      onNavigateView(view);
    } else if (view === 'problems' && onNavigateProblems) {
      onNavigateProblems();
    }
  };

  return (
    <footer className="footer-container">
      <div className="footer-content">
        <div className="footer-brand-col">
          <div className="navbar-brand">
            <CodeClimbLogo size={34} />
          </div>
          <p className="footer-brand-desc">
            A multi-language DSA practice platform for solving curated challenges, running code safely, tracking progress, and competing in timed contests.
          </p>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Platform</h4>
          <ul>
            <li><button type="button" className="footer-link-btn" onClick={() => go('problems')}>Practice Problems</button></li>
            <li><button type="button" className="footer-link-btn" onClick={() => go('bookmarks')}>Bookmarked Problems</button></li>
            <li><button type="button" className="footer-link-btn" onClick={() => go('roadmap')}>DSA Learning Roadmap</button></li>
            <li><button type="button" className="footer-link-btn" onClick={() => go('contests')}>Coding Contests</button></li>
          </ul>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Progress &amp; Community</h4>
          <ul>
            <li><button type="button" className="footer-link-btn" onClick={() => go('dashboard')}>Activity Calendar</button></li>
            <li><button type="button" className="footer-link-btn" onClick={() => go('leaderboard')}>Student Leaderboard</button></li>
            <li><button type="button" className="footer-link-btn" onClick={() => go('notes')}>Personal Notes</button></li>
            <li><button type="button" className="footer-link-btn" onClick={() => go('achievements')}>Achievements &amp; Badges</button></li>
          </ul>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Architecture</h4>
          <ul>
            <li><span className="footer-tech-note">Frontend: React 19 &amp; Vite</span></li>
            <li><span className="footer-tech-note">Backend: Spring Boot 4 / Java 21</span></li>
            <li><span className="footer-tech-note">Database: MySQL 9.3 &amp; Flyway</span></li>
            <li><span className="footer-tech-note">Sandbox: Judge0-Compatible API</span></li>
          </ul>
        </div>
      </div>

      <div className="footer-bottom">
        <p>&copy; {new Date().getFullYear()} CodeClimb. All rights reserved.</p>
        <div className="footer-legal">
          <span className="footer-tech-note">Java Full-Stack DSA Practice Platform</span>
        </div>
      </div>
    </footer>
  );
}

export default Footer;
