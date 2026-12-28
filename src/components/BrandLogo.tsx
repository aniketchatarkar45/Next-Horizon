interface BrandLogoProps {
  variant?: 'light' | 'dark';
  size?: number;
  showWordmark?: boolean;
}

export function BrandLogo({ variant = 'light', size = 30, showWordmark = true }: BrandLogoProps) {
  const ink = variant === 'dark' ? '#FAF6F0' : '#1E1B18';
  const tileBg = variant === 'dark' ? '#FAF6F0' : '#1E1B18';
  const horizonLine = variant === 'dark' ? '#1E1B18' : '#FAF6F0';

  return (
    <span className="d-inline-flex align-items-center gap-2 text-nowrap flex-shrink-0">
      <svg width={size} height={size} viewBox="0 0 64 64" fill="none" aria-hidden="true">
        <rect width="64" height="64" rx="14" fill={tileBg} />
        <path d="M12 42H52" stroke={horizonLine} strokeWidth="2.8" strokeLinecap="round" />
        <path d="M18 42C18 34.268 24.268 28 32 28C39.732 28 46 34.268 46 42" stroke="#D96B38" strokeWidth="3.2" strokeLinecap="round" />
        <path d="M32 14V22" stroke="#D96B38" strokeWidth="2.8" strokeLinecap="round" />
        <path d="M21 18.5L25 22.5" stroke={horizonLine} strokeWidth="2.2" strokeLinecap="round" opacity="0.72" />
        <path d="M43 18.5L39 22.5" stroke={horizonLine} strokeWidth="2.2" strokeLinecap="round" opacity="0.72" />
        <path d="M20 49H28V45.5H36V42" stroke={horizonLine} strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" />
        <circle cx="44" cy="49" r="2.4" fill="#D96B38" />
      </svg>
      {showWordmark && (
        <span
          className="nh-serif fw-semibold"
          style={{ color: ink, fontSize: '1.15rem', letterSpacing: '-0.02em', lineHeight: 1 }}
        >
          Next Horizon
        </span>
      )}
    </span>
  );
}
