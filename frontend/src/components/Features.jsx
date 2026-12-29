import FeatureCard from './FeatureCard';
import { LANDING_FEATURES } from '../utils/landingFeatures';

function Features({ onNavigateView, variant = 'dashboard' }) {
  const isDashboard = variant === 'dashboard';

  return (
    <section
      id="features"
      className={isDashboard ? 'dashboard-card features-dashboard' : 'features-section features-redesign'}
      aria-label="Platform Features"
    >
      {isDashboard ? (
        <div className="dashboard-section-header features-dashboard-header">
          <span className="dashboard-section-eyebrow">STUDENT WORKSPACE</span>
          <h3 className="dashboard-section-title">Explore All Features</h3>
          <p className="dashboard-section-desc">
            Jump directly to any CodeClimb tool from one unified workspace.
          </p>
        </div>
      ) : (
        <div className="section-header">
          <span className="section-eyebrow">PLATFORM FEATURES</span>
          <h2 className="section-title">Eight Tools Built for Focused Practice</h2>
          <p className="section-subtitle">
            Every module is directly connected to your account and backed by real database state.
            Select any card to jump straight into its workspace.
          </p>
        </div>
      )}

      <div className={`features-grid features-grid-eight ${isDashboard ? 'is-dashboard' : ''}`}>
        {LANDING_FEATURES.map((feature) => (
          <FeatureCard
            key={feature.id}
            icon={feature.icon}
            title={feature.title}
            description={feature.description}
            accent={feature.accent}
            routeLabel={feature.route}
            onClick={() => {
              if (onNavigateView) onNavigateView(feature.view);
            }}
          />
        ))}
      </div>
    </section>
  );
}

export default Features;
