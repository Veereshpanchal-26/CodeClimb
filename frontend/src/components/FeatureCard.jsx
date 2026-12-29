/**
 * FeatureCard Component
 *
 * Renders an individual clickable feature card navigating to its existing route.
 */
function FeatureCard({ icon, title, description, accent = 'violet', routeLabel, onClick }) {
  return (
    <button
      type="button"
      className={`feature-card feature-card-link accent-${accent}`}
      onClick={onClick}
      aria-label={`${title} — open ${routeLabel}`}
    >
      <div className="feature-header">
        <div className="feature-icon" aria-hidden="true">
          <span>{icon}</span>
        </div>
        <span className="feature-card-arrow" aria-hidden="true">→</span>
      </div>

      <h3 className="feature-title">{title}</h3>
      <p className="feature-description">{description}</p>
      <span className="feature-route-hint">{routeLabel}</span>
    </button>
  );
}

export default FeatureCard;
