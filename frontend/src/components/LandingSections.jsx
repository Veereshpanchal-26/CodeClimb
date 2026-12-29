const HOW_IT_WORKS_STEPS = [
  {
    step: '01',
    title: 'Create Your Account',
    description: 'Register securely with BCrypt-hashed credentials and stateless JWT authentication.'
  },
  {
    step: '02',
    title: 'Practise & Track Progress',
    description: 'Solve curated DSA problems in five languages, record private notes, save bookmarks, and follow the roadmap.'
  },
  {
    step: '03',
    title: 'Compete & Unlock Badges',
    description: 'Join timed coding contests with server-verified windows and earn badges from genuine accepted solutions.'
  }
];

const SUPPORTED_LANGUAGES = [
  { badge: 'JV', name: 'Java', detail: 'JVM · Class-based solutions', accent: 'violet' },
  { badge: 'PY', name: 'Python 3', detail: 'Expressive scripting & DSA', accent: 'cyan' },
  { badge: 'C', name: 'C', detail: 'Low-level memory & speed', accent: 'violet' },
  { badge: 'C++', name: 'C++', detail: 'STL algorithms & containers', accent: 'cyan' },
  { badge: 'JS', name: 'JavaScript', detail: 'Node.js stdin execution', accent: 'violet' }
];

const TECH_STACK = [
  { name: 'React 19', role: 'Frontend UI' },
  { name: 'Vite 8', role: 'Build & Dev Server' },
  { name: 'Monaco Editor', role: 'In-Browser Code Editor' },
  { name: 'Spring Boot 4', role: 'REST Backend' },
  { name: 'Java 21 LTS', role: 'Backend Runtime' },
  { name: 'MySQL 9.3', role: 'Relational Database' },
  { name: 'Flyway', role: 'Schema Migrations (V1–V12)' },
  { name: 'JWT + BCrypt', role: 'Auth & RBAC Security' },
  { name: 'Judge0-Compatible API', role: 'Hosted Code Sandbox' }
];

export function HowItWorksSection() {
  return (
    <section id="how-it-works" className="landing-band-section">
      <div className="section-header">
        <span className="section-eyebrow">HOW IT WORKS</span>
        <h2 className="section-title">From First Problem to Timed Contest</h2>
        <p className="section-subtitle">
          A straightforward practice loop with no local compiler setup or guesswork.
        </p>
      </div>

      <div className="how-it-works-grid">
        {HOW_IT_WORKS_STEPS.map((item) => (
          <article key={item.step} className="how-step-card">
            <span className="how-step-number">{item.step}</span>
            <h3 className="how-step-title">{item.title}</h3>
            <p className="how-step-desc">{item.description}</p>
          </article>
        ))}
      </div>
    </section>
  );
}

export function LanguagesSection() {
  return (
    <section id="languages" className="landing-band-section">
      <div className="section-header">
        <span className="section-eyebrow">SUPPORTED LANGUAGES</span>
        <h2 className="section-title">Code in the Language You Prefer</h2>
        <p className="section-subtitle">
          Every problem and contest executes safely through CodeClimb&apos;s hosted sandbox across five languages.
        </p>
      </div>

      <div className="languages-grid">
        {SUPPORTED_LANGUAGES.map((lang) => (
          <article key={lang.name} className={`language-card accent-${lang.accent}`}>
            <span className="language-badge" aria-hidden="true">{lang.badge}</span>
            <h3 className="language-name">{lang.name}</h3>
            <p className="language-detail">{lang.detail}</p>
          </article>
        ))}
      </div>
    </section>
  );
}

export function TechStackSection() {
  return (
    <section id="tech-stack" className="landing-band-section">
      <div className="section-header">
        <span className="section-eyebrow">TECHNOLOGY STACK</span>
        <h2 className="section-title">Engineered With Proven Full-Stack Foundations</h2>
        <p className="section-subtitle">
          Clean separation between React client, Spring Boot REST API, Flyway-versioned MySQL storage, and hosted sandbox execution.
        </p>
      </div>

      <div className="tech-stack-grid">
        {TECH_STACK.map((tech) => (
          <div key={tech.name} className="tech-stack-pill">
            <span className="tech-stack-name">{tech.name}</span>
            <span className="tech-stack-role">{tech.role}</span>
          </div>
        ))}
      </div>
    </section>
  );
}
