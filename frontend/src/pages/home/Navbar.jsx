import { useEffect, useState } from "react";
import Logo from "./Logo";
import { getSession } from "../../services/api";

const NAV = [
  { label: "Accueil", href: "#accueil" },
  { label: "L'Écosystème", href: "#ecosysteme" },
  { label: "Acteurs", href: "#acteurs" },
  { label: "Processus", href: "#processus" },
  { label: "Exclusivités", href: "#exclusivites" },
  { label: "Statistiques", href: "#statistiques" },
  { label: "À propos", href: "#apropos" },
];

// Section affichée à l'écran : son lien est souligné dans le menu (seulement sur l'accueil)
function useSectionVisible(actif) {
  const [section, setSection] = useState("#accueil");
  useEffect(() => {
    if (!actif) return undefined;
    let image = 0;
    const mesurer = () => {
      cancelAnimationFrame(image);
      image = requestAnimationFrame(() => {
        const enBas = window.scrollY > 0 && window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 4;
        const passees = NAV.filter((l) => {
          const el = document.querySelector(l.href);
          return el && el.getBoundingClientRect().top <= 140;
        });
        setSection(enBas ? NAV.at(-1).href : passees.at(-1)?.href || "#accueil");
      });
    };
    mesurer();
    window.addEventListener("scroll", mesurer, { passive: true });
    window.addEventListener("resize", mesurer);
    return () => {
      cancelAnimationFrame(image);
      window.removeEventListener("scroll", mesurer);
      window.removeEventListener("resize", mesurer);
    };
  }, [actif]);
  return actif ? section : null;
}

// base = "" sur l'accueil, "/" sur les autres pages (pour revenir aux sections de l'accueil)
export default function Navbar({ base = "" }) {
  const session = getSession();
  const visible = useSectionVisible(base === "");
  return (
    <header className="nav">
      <div className="nav__inner">
        <a className="brand" href={`${base}#accueil`} aria-label="NIStage ENSAKH, accueil">
          <Logo height={40} />
          <span className="brand__text">
            <strong>NIStage ENSAKH</strong>
            <small>ENSA KHOURIBGA</small>
          </span>
        </a>

        <nav className="nav__links" aria-label="Navigation principale">
          {NAV.map((l) => (
            <a key={l.href} href={`${base}${l.href}`} className={l.href === visible ? "is-current" : ""}>
              {l.label}
            </a>
          ))}
        </nav>

        <div className="nav__actions">
          {session ? (
            // Déjà connecté (retour à l'accueil par le logo) : la session reste ouverte
            <a className="btn btn--red" href={`/espace/${session.role}`}>
              Mon espace
            </a>
          ) : (
            <>
              <a className="btn btn--ghost-dark" href="/login">
                Se connecter
              </a>
              <a className="btn btn--red" href="/register">
                Créer un compte
              </a>
            </>
          )}
        </div>
      </div>
    </header>
  );
}