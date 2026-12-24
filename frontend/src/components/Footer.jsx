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
            The complete multi-language programming and coding platform. Learn, practise, build and compete with CodeClimb.
          </p>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Platform</h4>
          <ul>
            <li><a href="#features">Learning Tracks</a></li>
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
            <li><a href="#arena">1v1 Arena Battles</a></li>
            <li><a href="#leaderboard">Global Leaderboard</a></li>
          </ul>
        </div>

        <div className="footer-links-col">
          <h4 className="footer-col-title">Supported Languages</h4>
          <ul>
            <li><a href="#lang">Java &amp; Kotlin</a></li>
            <li><a href="#lang">Python 3</a></li>
            <li><a href="#lang">C &amp; C++</a></li>
            <li><a href="#lang">JavaScript &amp; TypeScript</a></li>
            <li><a href="#lang">Go, C#, PHP &amp; Ruby</a></li>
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
          <a href="#privacy">Privacy Policy</a>
          <a href="#terms">Terms of Service</a>
        </div>
      </div>
    </footer>
  );
}

export default Footer;
