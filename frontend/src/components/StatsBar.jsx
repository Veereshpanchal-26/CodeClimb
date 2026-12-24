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
    { value: '500+', label: 'Programming Challenges' },
    { value: '15+', label: 'Learning Tracks' },
    { value: '10,000+', label: 'Active Developers' },
    { value: '< 50ms', label: 'Average Execution Latency' }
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
