/**
 * StatsBar Component
 * 
 * Demonstrates:
 * 1. Defining multi-language platform metrics
 * 2. Rendering arrays dynamically using array.map()
 * 3. General programming statistics descriptions
 */
function StatsBar() {
  const stats = [
    { value: '5 Languages', label: 'Java, Python, C, C++ & JavaScript' },
    { value: 'Automated', label: 'Visible & Hidden Test-Case Grading' },
    { value: 'Sandboxed', label: 'Hosted Code Execution Engine' },
    { value: 'JWT + BCrypt', label: 'Role-Based Secure Access' }
  ];

  return (
    <section className="stats-section">
      <div className="stats-grid">
        {stats.map((stat, index) => (
          <div key={index} className="stat-card">
            <div className="stat-value">{stat.value}</div>
            <div className="stat-label">{stat.label}</div>
          </div>
        ))}
      </div>
    </section>
  );
}

export default StatsBar;
