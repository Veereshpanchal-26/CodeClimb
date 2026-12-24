import FeatureCard from './FeatureCard';

/**
 * Features Section Component
 * 
 * Demonstrates:
 * 1. Multi-language platform capability highlights
 * 2. Component composition with reusable FeatureCard
 */
function Features() {
  const featureList = [
    {
      icon: '⚡',
      title: 'Multi-Language Code Execution',
      description: 'Write, compile and execute programs in different supported programming languages.',
      tag: 'MULTI-LANG',
      highlight: true
    },
    {
      icon: '🧠',
      title: 'Programming Fundamentals',
      description: 'Strengthen your understanding of programming concepts, algorithms and data structures.',
      tag: 'CORE'
    },
    {
      icon: '🌐',
      title: 'Full Stack Development',
      description: 'Learn frontend, backend, APIs and database integration through practical projects.',
      tag: 'FULL STACK'
    },
    {
      icon: '⚔️',
      title: 'Competitive Coding Battles',
      description: 'Compete in timed coding challenges and improve your problem-solving speed.',
      tag: 'ARENA'
    },
    {
      icon: '📊',
      title: 'Performance Analytics',
      description: 'Track execution time, memory usage, accuracy and programming progress.',
      tag: 'ANALYTICS'
    },
    {
      icon: '🗺️',
      title: 'Personalized Learning Tracks',
      description: 'Follow structured learning paths covering programming fundamentals, algorithms, development and software engineering.',
      tag: 'TRACKS'
    }
  ];

  return (
    <section id="features" className="features-section">
      <div className="section-header">
        <span className="section-eyebrow">BUILT FOR DEVELOPERS</span>
        <h2 className="section-title">Everything You Need to Master Programming</h2>
        <p className="section-subtitle">
          CodeClimb helps developers strengthen programming fundamentals, solve real-world problems, practise multiple languages and improve their coding skills.
        </p>
      </div>

      <div className="features-grid">
        {featureList.map((feature, index) => (
          <FeatureCard
            key={index}
            icon={feature.icon}
            title={feature.title}
            description={feature.description}
            tag={feature.tag}
            highlight={feature.highlight}
          />
        ))}
      </div>
    </section>
  );
}

export default Features;
