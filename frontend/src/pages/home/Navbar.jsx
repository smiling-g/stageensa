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

// base = "" sur l'accueil, "/" sur les autres pages (pour revenir aux sections de l'accueil)
export default function Navbar({ base = "" }) {
  const session = getSession();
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
          {NAV.map((l, i) => (
            <a key={l.href} href={`${base}${l.href}`} className={i === 0 ? "is-current" : ""}>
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