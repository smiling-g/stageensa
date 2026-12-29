// Arrière-plan de l'accueil : les photos de l'école se succèdent en fondu.
// Pour ajouter une photo : la déposer dans le dossier « diaporama » (format .webp, ordre alphabétique).
import { useEffect, useState } from "react";

const PHOTOS = Object.entries(import.meta.glob("./diaporama/*.webp", { eager: true, query: "?url", import: "default" }))
  .sort(([a], [b]) => a.localeCompare(b))
  .map(([, url]) => url);
const DUREE = 6000;

export default function Diaporama({ children }) {
  const [active, setActive] = useState(0);
  // Les autres photos ne sont téléchargées qu'une fois la page affichée
  const [toutes, setToutes] = useState(false);
  const [auto, setAuto] = useState(() => PHOTOS.length > 1 && !window.matchMedia?.("(prefers-reduced-motion: reduce)").matches);

  useEffect(() => {
    const t = setTimeout(() => setToutes(true), 1500);
    return () => clearTimeout(t);
  }, []);

  useEffect(() => {
    if (!auto) return undefined;
    const t = setInterval(() => !document.hidden && setActive((i) => (i + 1) % PHOTOS.length), DUREE);
    return () => clearInterval(t);
  }, [auto]);

  const choisir = (i) => {
    setToutes(true);
    setAuto(false);
    setActive(i);
  };

  return (
    <div className="hero-bg">
      {PHOTOS.map((url, i) => (
        <div key={url} className={`diapo ${i === active ? "is-on" : ""}`} aria-hidden="true"
          style={toutes || i === 0 ? { backgroundImage: `url("${url}")` } : undefined} />
      ))}
      {children}
      {PHOTOS.length > 1 && (
        <div className="diapo-points" role="group" aria-label="Photos de l'école">
          {PHOTOS.map((url, i) => (
            <button key={url} type="button" aria-label={`Photo ${i + 1} sur ${PHOTOS.length}`} aria-pressed={i === active} onClick={() => choisir(i)} />
          ))}
        </div>
      )}
    </div>
  );
}
