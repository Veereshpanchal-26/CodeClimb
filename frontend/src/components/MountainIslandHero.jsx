const FLOATING_CUBES = [
  { id: 'c1', symbol: '<>', className: 'cube-slot-1' },
  { id: 'c2', symbol: '{}', className: 'cube-slot-2' },
  { id: 'c3', symbol: '01', className: 'cube-slot-3' },
  { id: 'c4', symbol: 'λ', className: 'cube-slot-4' }
];

const PARTICLES = Array.from({ length: 16 }, (_, idx) => ({
  id: `p-${idx}`,
  className: `island-particle p-${idx + 1}`
}));

function CodingCube({ symbol, className }) {
  return (
    <div className={`island-cube-anchor ${className}`} aria-hidden="true">
      <div className="island-cube">
        <span className="cube-face face-front">{symbol}</span>
        <span className="cube-face face-back">{symbol}</span>
        <span className="cube-face face-left" />
        <span className="cube-face face-right" />
        <span className="cube-face face-top" />
        <span className="cube-face face-bottom" />
      </div>
    </div>
  );
}

/**
 * Animated 3D floating mountain island hero visual built purely with layered SVG and CSS 3D.
 * Zero heavy 3D libraries; automatically softens under mobile viewports and prefers-reduced-motion.
 */
function MountainIslandHero() {
  return (
    <div className="mountain-stage" aria-label="Animated floating mountain island illustrating a glowing coding journey">
      <div className="mountain-aura aura-violet" aria-hidden="true" />
      <div className="mountain-aura aura-cyan" aria-hidden="true" />

      {/* Drifting back clouds */}
      <div className="island-cloud cloud-back-left" aria-hidden="true" />
      <div className="island-cloud cloud-back-right" aria-hidden="true" />

      {/* Orbiting subtle ring */}
      <div className="island-orbit-ring ring-outer" aria-hidden="true" />
      <div className="island-orbit-ring ring-inner" aria-hidden="true" />

      {/* Floating 3D Geometric Coding Cubes */}
      {FLOATING_CUBES.map((cube) => (
        <CodingCube key={cube.id} symbol={cube.symbol} className={cube.className} />
      ))}

      {/* Rising ascent particles */}
      <div className="island-particles" aria-hidden="true">
        {PARTICLES.map((particle) => (
          <span key={particle.id} className={particle.className} />
        ))}
      </div>

      {/* Main 3D Floating Mountain Island */}
      <div className="mountain-float-wrapper">
        <svg
          className="mountain-island-svg"
          viewBox="0 0 560 460"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          role="img"
          aria-hidden="true"
        >
          <defs>
            <linearGradient id="summitBeam" x1="280" y1="12" x2="280" y2="112" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#22D3EE" stopOpacity="0" />
              <stop offset="65%" stopColor="#22D3EE" stopOpacity="0.28" />
              <stop offset="100%" stopColor="#C4B5FD" stopOpacity="0.7" />
            </linearGradient>
            <linearGradient id="peakLeftMain" x1="150" y1="265" x2="280" y2="78" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#2D2F57" />
              <stop offset="55%" stopColor="#5D5AE2" />
              <stop offset="100%" stopColor="#9E9CFF" />
            </linearGradient>
            <linearGradient id="peakRightMain" x1="280" y1="78" x2="410" y2="265" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#38BDF8" />
              <stop offset="48%" stopColor="#27325C" />
              <stop offset="100%" stopColor="#141828" />
            </linearGradient>
            <linearGradient id="peakSubLeft" x1="95" y1="262" x2="188" y2="148" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#1C2038" />
              <stop offset="100%" stopColor="#6366F1" />
            </linearGradient>
            <linearGradient id="peakSubRight" x1="365" y1="156" x2="462" y2="260" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#22D3EE" stopOpacity="0.82" />
              <stop offset="100%" stopColor="#161C31" />
            </linearGradient>
            <linearGradient id="plateauTop" x1="88" y1="265" x2="472" y2="275" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#3B3E6D" />
              <stop offset="50%" stopColor="#2A2F4F" />
              <stop offset="100%" stopColor="#1F4056" />
            </linearGradient>
            <linearGradient id="rockUnderA" x1="95" y1="270" x2="275" y2="415" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#23253E" />
              <stop offset="100%" stopColor="#0E101A" />
            </linearGradient>
            <linearGradient id="rockUnderB" x1="275" y1="270" x2="465" y2="390" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#1E2B44" />
              <stop offset="100%" stopColor="#0C0F19" />
            </linearGradient>
            <linearGradient id="rockFacetGlow" x1="190" y1="278" x2="290" y2="420" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#43418F" stopOpacity="0.85" />
              <stop offset="100%" stopColor="#101321" />
            </linearGradient>
            <linearGradient id="climbPathGrad" x1="138" y1="265" x2="280" y2="82" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#A78BFA" />
              <stop offset="55%" stopColor="#818CF8" />
              <stop offset="100%" stopColor="#22D3EE" />
            </linearGradient>
            <linearGradient id="rimHighlight" x1="88" y1="265" x2="472" y2="265" gradientUnits="userSpaceOnUse">
              <stop offset="0%" stopColor="#A78BFA" stopOpacity="0.65" />
              <stop offset="50%" stopColor="#FFFFFF" stopOpacity="0.35" />
              <stop offset="100%" stopColor="#22D3EE" stopOpacity="0.7" />
            </linearGradient>
            <filter id="pathGlow" x="-40%" y="-40%" width="180%" height="180%">
              <feGaussianBlur stdDeviation="4.5" result="blur" />
              <feMerge>
                <feMergeNode in="blur" />
                <feMergeNode in="SourceGraphic" />
              </feMerge>
            </filter>
            <filter id="beaconGlow" x="-80%" y="-80%" width="260%" height="260%">
              <feGaussianBlur stdDeviation="8" result="blur" />
              <feMerge>
                <feMergeNode in="blur" />
                <feMergeNode in="SourceGraphic" />
              </feMerge>
            </filter>
          </defs>

          {/* Summit vertical light beam */}
          <path d="M254 12H306L294 106H266L254 12Z" fill="url(#summitBeam)" className="mountain-summit-beam" />

          {/* Floating satellite mini-rocks */}
          <polygon points="74,310 92,300 104,314 88,334" fill="#2A2D4F" opacity="0.88" className="mini-rock rock-left" />
          <polygon points="452,326 474,316 488,330 468,352" fill="#1F3B50" opacity="0.85" className="mini-rock rock-right" />
          <polygon points="205,408 218,402 225,414 214,428" fill="#2C2B57" opacity="0.78" className="mini-rock rock-bottom" />

          {/* Underside inverted floating island body */}
          <polygon points="88,266 196,294 148,342" fill="#1B1D33" />
          <polygon points="88,266 148,342 192,376 196,294" fill="url(#rockUnderA)" />
          <polygon points="196,294 282,304 268,426 192,376" fill="url(#rockFacetGlow)" />
          <polygon points="282,304 378,292 336,392 268,426" fill="url(#rockUnderB)" />
          <polygon points="378,292 472,266 408,350 336,392" fill="#151E32" />
          {/* Underside energy veins */}
          <polyline
            points="196,294 226,348 268,426"
            stroke="#7775F8"
            strokeOpacity="0.45"
            strokeWidth="1.5"
            fill="none"
          />
          <polyline
            points="378,292 338,342 268,426"
            stroke="#22D3EE"
            strokeOpacity="0.4"
            strokeWidth="1.5"
            fill="none"
          />

          {/* Secondary Left Peak */}
          <polygon points="104,266 184,154 222,266" fill="url(#peakSubLeft)" />
          <polygon points="184,154 222,266 248,266" fill="#191D33" />
          {/* Secondary Right Peak */}
          <polygon points="322,266 376,162 456,266" fill="url(#peakSubRight)" />
          <polygon points="322,266 376,162 346,266" fill="#2A4064" />

          {/* Main Central Mountain Peak */}
          <polygon points="154,274 280,78 280,282" fill="url(#peakLeftMain)" />
          <polygon points="280,78 408,274 280,282" fill="url(#peakRightMain)" />
          {/* Snow / crystalline summit cap */}
          <polygon points="280,78 242,138 265,130 280,148 296,130 318,138" fill="#E0E7FF" fillOpacity="0.92" />
          <polygon points="280,78 296,130 318,138" fill="#A5F3FC" fillOpacity="0.88" />
          {/* Ridge crystalline line */}
          <line x1="280" y1="78" x2="280" y2="282" stroke="#E0F2FE" strokeOpacity="0.38" strokeWidth="1.4" />

          {/* Island upper plateau deck & glowing rim */}
          <polygon points="88,266 196,294 282,304 378,292 472,266 410,256 150,256" fill="url(#plateauTop)" />
          <polyline
            points="88,266 196,294 282,304 378,292 472,266"
            stroke="url(#rimHighlight)"
            strokeWidth="2.4"
            fill="none"
          />

          {/* Glowing Violet / Cyan Climbing Path (Static Underlay) */}
          <path
            d="M148 274 C178 266, 232 276, 250 248 C268 220, 200 220, 218 194 C236 168, 306 184, 304 156 C302 132, 260 132, 272 106 L280 86"
            stroke="url(#climbPathGrad)"
            strokeWidth="6.5"
            strokeLinecap="round"
            strokeOpacity="0.32"
            filter="url(#pathGlow)"
          />
          <path
            d="M148 274 C178 266, 232 276, 250 248 C268 220, 200 220, 218 194 C236 168, 306 184, 304 156 C302 132, 260 132, 272 106 L280 86"
            stroke="url(#climbPathGrad)"
            strokeWidth="2.8"
            strokeLinecap="round"
          />
          {/* Animated upward energy pulse along the climbing path */}
          <path
            d="M148 274 C178 266, 232 276, 250 248 C268 220, 200 220, 218 194 C236 168, 306 184, 304 156 C302 132, 260 132, 272 106 L280 86"
            stroke="#E0F2FE"
            strokeWidth="3.2"
            strokeLinecap="round"
            strokeDasharray="24 220"
            className="climb-path-pulse"
          />

          {/* Milestone Waypoints */}
          <circle cx="148" cy="274" r="4" fill="#B9B7FF" />
          <circle cx="250" cy="248" r="3.6" fill="#A78BFA" />
          <circle cx="218" cy="194" r="3.8" fill="#818CF8" />
          <circle cx="304" cy="156" r="4" fill="#38BDF8" />

          {/* Glowing Summit Beacon Crystal */}
          <g className="summit-beacon" filter="url(#beaconGlow)">
            <polygon points="280,50 290,68 280,82 270,68" fill="#22D3EE" />
            <polygon points="280,50 290,68 280,82" fill="#E0F2FE" fillOpacity="0.85" />
          </g>
        </svg>
      </div>

      {/* Drifting foreground clouds */}
      <div className="island-cloud cloud-front-left" aria-hidden="true" />
      <div className="island-cloud cloud-front-right" aria-hidden="true" />

      {/* Ground shadow pulsing opposite to float */}
      <div className="island-ground-shadow" aria-hidden="true" />
    </div>
  );
}

export default MountainIslandHero;
