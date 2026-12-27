/**
 * Footer Component
 * 
 * Demonstrates:
 * 1. Semantic <footer> layout
 * 2. Multi-column links distinguishing Platform Features, Supported Languages,
 *    and the underlying Platform Architecture (React, Spring Boot, MySQL).
 */
function Footer({ onNavigateProblems }) {
  return (
    <footer className="footer-container">
      <div className="footer-content">
        <div className="footer-brand-col">
          <div className="navbar-brand">
            <div className="brand-icon">
              <span>&lt;/&gt;</span>
            </div>
            <span className="brand-name">
              Code<span className="brand-highlight">Climb</span>
            </span>
          </div>
          <p className="footer-brand-desc">
            A multi-language coding practice platform to solve challenges, run code safely, and track your progress.
          </p>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Platform</h4>
          <ul>
            <li>
              <a 
                href="#problems" 
                onClick={(e) => {
                  if (onNavigateProblems) {
                    e.preventDefault();
                    onNavigateProblems();
                  }
                }}
              >
                Coding Challenges
              </a>
            </li>
            <li><span className="footer-tech-note">Learning Tracks (Planned)</span></li>
            <li><span className="footer-tech-note">1v1 Arena Battles (Planned)</span></li>
            <li><span className="footer-tech-note">Global Leaderboard (Planned)</span></li>
          </ul>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Supported Languages</h4>
          <ul>
            <li><span className="footer-tech-note">Java</span></li>
            <li><span className="footer-tech-note">Python 3</span></li>
            <li><span className="footer-tech-note">C</span></li>
            <li><span className="footer-tech-note">C++</span></li>
            <li><span className="footer-tech-note">JavaScript</span></li>
          </ul>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Platform Architecture</h4>
          <ul>
            <li><span className="footer-tech-note">Frontend: React 19 (Vite)</span></li>
            <li><span className="footer-tech-note">Backend: Spring Boot 4</span></li>
            <li><span className="footer-tech-note">Database: MySQL 9.3</span></li>
            <li><span className="footer-tech-note">Runtime: Java 21 LTS</span></li>
          </ul>
        </div>
      </div>

      <div className="footer-bottom">
        <p>&copy; {new Date().getFullYear()} CodeClimb. All rights reserved.</p>
        <div className="footer-legal">
          <span className="footer-tech-note">Portfolio Project</span>
        </div>
      </div>
    </footer>
  );
}

export default Footer;
