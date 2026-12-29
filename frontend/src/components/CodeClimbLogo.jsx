function CodeClimbLogo({ size = 34, showWordmark = true }) {
  return (
    <span className="cc-logo-lockup">
      <svg
        width={size}
        height={size}
        viewBox="0 0 64 64"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        className="cc-logo-mark"
        aria-hidden="true"
      >
        <defs>
          <linearGradient id="ccLogoBg" x1="0" y1="0" x2="64" y2="64" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#23243B" />
            <stop offset="100%" stopColor="#12141E" />
          </linearGradient>
          <linearGradient id="ccLogoPeakL" x1="16" y1="44" x2="32" y2="16" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#7775F8" />
            <stop offset="100%" stopColor="#B9B7FF" />
          </linearGradient>
          <linearGradient id="ccLogoPeakR" x1="32" y1="16" x2="48" y2="44" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#22D3EE" />
            <stop offset="100%" stopColor="#3B82F6" />
          </linearGradient>
          <linearGradient id="ccLogoBorder" x1="4" y1="4" x2="60" y2="60" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#A78BFA" />
            <stop offset="100%" stopColor="#22D3EE" />
          </linearGradient>
        </defs>
        <rect
          x="2"
          y="2"
          width="60"
          height="60"
          rx="15"
          fill="url(#ccLogoBg)"
          stroke="url(#ccLogoBorder)"
          strokeOpacity="0.55"
          strokeWidth="2"
        />
        <path d="M16 44L32 16V44H16Z" fill="url(#ccLogoPeakL)" />
        <path d="M32 16L48 44H32V16Z" fill="url(#ccLogoPeakR)" fillOpacity="0.94" />
        <path d="M32 16L27 25L32 23L37 25L32 16Z" fill="#EEF2FF" fillOpacity="0.9" />
        <path
          d="M14 25L7.5 32L14 39"
          stroke="#B9B7FF"
          strokeWidth="3.2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <path
          d="M50 25L56.5 32L50 39"
          stroke="#22D3EE"
          strokeWidth="3.2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <path
          d="M22.5 44L29 36L35 38L32 27"
          stroke="#E0F2FE"
          strokeWidth="1.9"
          strokeLinecap="round"
          strokeLinejoin="round"
          strokeOpacity="0.88"
        />
      </svg>
      {showWordmark && (
        <span className="brand-name">
          Code<span className="brand-highlight">Climb</span>
        </span>
      )}
    </span>
  );
}

export default CodeClimbLogo;
