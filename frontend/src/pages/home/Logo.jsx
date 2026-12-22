import logoUrl from "./logo.png";

// Logo Stage-NI-ENSAKH (bouclier seul, sans texte). Fichier : ./logo.png (fond transparent)
export default function Logo({ height = 96, className = "", alt = "Stage-NI-ENSAKH" }) {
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