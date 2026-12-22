import logoUrl from "./logo.png";

// Logo NIStage ENSAKH (bouclier seul, sans texte). Fichier : ./logo.png (fond transparent)
export default function Logo({ height = 96, className = "", alt = "NIStage ENSAKH" }) {
  return (
    <img
      src={logoUrl}
      alt={alt}
      height={height}
      width={Math.round((height * 360) / 474)}
      className={className}
      style={{ display: "block", objectFit: "contain" }}
    />
  );
}