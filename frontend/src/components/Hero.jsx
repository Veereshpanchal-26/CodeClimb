import MountainIslandHero from './MountainIslandHero';

function Hero({ onGetStarted, onBrowseProblems, onExploreFeatures }) {
  return (
    <section className="hero-section hero-redesign">
      <div className="hero-grid hero-grid-redesign">
        <div className="hero-content">
          <div className="hero-pill">
            <span className="pill-dot" aria-hidden="true" />
            <span>Multi-Language DSA Practice Platform</span>
          </div>

          <h1 className="hero-title hero-title-redesign">
            Level Up Your <span className="text-gradient">Coding Journey.</span>
          </h1>

          <p className="hero-description">
            Practise structured data structures and algorithms across Java, Python 3, C, C++,
            and JavaScript with sandboxed execution, automated test-case grading, roadmaps,
            personal notes, badges, and timed coding contests.
          </p>

          <div className="hero-cta-group">
            <button
              type="button"
              className="btn btn-primary btn-lg"
              onClick={() => onGetStarted('register')}
            >
              Start Climbing Free
              <span className="btn-icon" aria-hidden="true">→</span>
            </button>
            <button
              type="button"
              className="btn btn-secondary btn-lg"
              onClick={() => {
                if (onBrowseProblems) {
                  onBrowseProblems();
                } else if (onExploreFeatures) {
                  onExploreFeatures();
                }
              }}
            >
              Browse Problems
            </button>
          </div>

          <div className="hero-perks">
            <div className="perk-item">
              <span className="perk-check" aria-hidden="true">✓</span> 5 Supported Languages
            </div>
            <div className="perk-item">
              <span className="perk-check" aria-hidden="true">✓</span> Hosted Sandboxed Execution
            </div>
            <div className="perk-item">
              <span className="perk-check" aria-hidden="true">✓</span> Visible &amp; Hidden Grading
            </div>
          </div>
        </div>

        <div className="hero-visual-col">
          <MountainIslandHero />
        </div>
      </div>
    </section>
  );
}

export default Hero;
