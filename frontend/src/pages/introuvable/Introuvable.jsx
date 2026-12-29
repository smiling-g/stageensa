// Page introuvable (404) : Nis est triste de ne pas trouver la page. Un clic sur lui le console un instant.
import { lazy, Suspense } from "react";
import { Link } from "react-router-dom";
import { getSession } from "../../services/api";
import Logo from "../home/Logo";
import "./Introuvable.css";

// three.js n'est chargé que si la page est affichée
const Avatar3D = lazy(() => import("../../components/Avatar3D"));

export default function Introuvable() {
  const session = getSession();
  return (
    <main className="perdu">
      <Link className="perdu__marque" to="/" aria-label="NIStage ENSAKH, accueil">
        <Logo height={36} />
        <strong>NIStage ENSAKH</strong>
      </Link>
      <div className="perdu__centre">
        <div className="perdu__scene">
          <span className="perdu__code" aria-hidden="true">404</span>
          <Suspense fallback={<div className="perdu__nis" />}>
            <Avatar3D className="perdu__nis" humeur="triste" titre="Nis est triste : il ne trouve pas la page" />
          </Suspense>
        </div>
        <h1>Page introuvable</h1>
        <p>Nis a cherché partout, mais cette page n'existe pas ou a changé d'adresse.</p>
        <div className="perdu__actions">
          <Link className="perdu__btn perdu__btn--plein" to={session ? `/espace/${session.role}` : "/"}>
            {session ? "Retour à mon espace" : "Retour à l'accueil"}
          </Link>
          <Link className="perdu__btn" to={session ? "/" : "/login"}>{session ? "Accueil du site" : "Se connecter"}</Link>
        </div>
      </div>
    </main>
  );
}
