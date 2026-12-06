export default function ThemeAsset({ darkSrc, lightSrc, className = '', alt = '', width, height }) {
  return (
    <>
      <img
        className={`theme-asset--dark ${className}`.trim()}
        src={darkSrc}
        alt={alt}
        width={width}
        height={height}
      />
      <img
        className={`theme-asset--light ${className}`.trim()}
        src={lightSrc}
        alt={alt}
        width={width}
        height={height}
      />
    </>
  );
}
