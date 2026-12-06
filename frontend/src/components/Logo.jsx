import ThemeAsset from './ThemeAsset';

/** TRUVIA mark from the design: open inverted triangle with a T stem and dot, plus the wordmark. */
export default function Logo({
  size = 40,
  markWidth = size * 1.1,
  markSrc,
  withWordmark = true,
  gap,
  wordmarkClassName = '',
}) {
  return (
    <span className="logo" style={gap === undefined ? undefined : { gap }} aria-label="TRUVIA">
      {markSrc ? (
        typeof markSrc === 'string' ? (
          <img className="logo__mark" src={markSrc} width={markWidth} height={size} alt="" />
        ) : (
          <ThemeAsset
            className="logo__mark"
            darkSrc={markSrc.dark}
            lightSrc={markSrc.light}
            width={markWidth}
            height={size}
          />
        )
      ) : (
        <svg width={markWidth} height={size} viewBox="0 0 64 56" fill="none" aria-hidden="true" focusable="false">
          <g stroke="currentColor" strokeWidth="5.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M6 4h40" />
            <path d="M6 4l26 48 27-48" />
            <path d="M32 4v22" />
          </g>
          <circle cx="32" cy="34.5" r="4.2" fill="currentColor" />
        </svg>
      )}
      {withWordmark && (
        <span className={`logo__word ${wordmarkClassName}`} aria-hidden="true">
          TRUVIA
        </span>
      )}
    </span>
  );
}
