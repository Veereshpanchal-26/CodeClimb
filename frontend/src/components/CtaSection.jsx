/**
 * CtaSection Component
 * 
 * Demonstrates:
 * 1. Prominent conversion section layout
 * 2. Multi-language community engagement call-to-action
 */
function CtaSection({ onRegister }) {
  return (
    <section className="cta-section">
      <div className="cta-card">
        <div className="cta-content">
          <span className="cta-tag">GET STARTED TODAY</span>
          <h2 className="cta-title">Ready to Start Your Climb?</h2>
          <p className="cta-description">
            Join a community of developers, practise multiple programming languages, solve challenges and improve your coding skills.
          </p>
          <div className="cta-buttons">
            <button 
              type="button" 
              className="btn btn-primary btn-lg" 
              onClick={() => onRegister('register')}
            >
              Create Free Account
              <span className="btn-icon">→</span>
            </button>
            <button 
              type="button" 
              className="btn btn-secondary btn-lg" 
              onClick={() => onRegister('login')}
            >
              Sign In to Existing Account
            </button>
          </div>
        </div>
      </div>
    </section>
  );
}

export default CtaSection;
