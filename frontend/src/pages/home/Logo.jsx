import logoUrl from "./logo.png";

// Logo StageEnsa (bouclier seul, sans texte). Fichier : ./logo.png (fond transparent)
export default function Logo({ height = 96, className = "", alt = "StageEnsa" }) {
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