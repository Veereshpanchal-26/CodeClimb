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
      description: 'Write, run, and test code in Java, Python, C, C++, and JavaScript using a hosted sandbox.',
      tag: 'MULTI-LANG',
      highlight: true
    },
    {
      icon: '🧠',
      title: 'Programming Fundamentals',
      description: 'Strengthen your understanding of programming concepts, algorithms, and data structures through hands-on problems.',
      tag: 'CORE'
    },
    {
      icon: '✅',
      title: 'Automated Test-Case Grading',
      description: 'Submit solutions for evaluation against visible and hidden test cases with verdict, execution time, and peak memory reporting.',
      tag: 'GRADING'
    },
    {
      icon: '⚔️',
      title: 'Competitive Coding Battles',
      description: 'Planned feature: timed head-to-head coding challenges (not yet available).',
      tag: 'PLANNED'
    },
    {
      icon: '📊',
      title: 'Performance Analytics',
      description: 'Track problems solved, submission accuracy, difficulty progress, and your learning streak.',
      tag: 'ANALYTICS'
    },
    {
      icon: '🗺️',
      title: 'Personalized Learning Tracks',
      description: 'Planned feature: structured learning paths organized by topic (not yet available).',
      tag: 'PLANNED'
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
