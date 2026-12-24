/**
 * FeatureCard Component (Reusable UI Component)
 * 
 * Demonstrates:
 * 1. Props Destructuring: extracting { icon, title, description, tag, highlight } directly
 * 2. Component Reusability: instantiated multiple times with different data
 * 3. Conditional styling based on props
 */
function FeatureCard({ icon, title, description, tag, highlight }) {
  return (
    <div className={`feature-card ${highlight ? 'highlight' : ''}`}>
      <div className="feature-header">
        <div className="feature-icon">{icon}</div>
        {tag && <span className="feature-tag">{tag}</span>}
      </div>
      <h3 className="feature-title">{title}</h3>
      <p className="feature-description">{description}</p>
    </div>
  );
}

export default FeatureCard;

