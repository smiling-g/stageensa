// Nis en 3D, ou en simple image si le navigateur ne peut pas afficher la 3D (carte graphique désactivée, pilote
// trop ancien, fichier 3D non chargé). Nis est un décor : son absence ne doit jamais empêcher d'utiliser le site.
import { Component, lazy, Suspense } from "react";
import nis from "./nis.webp";
import nisTriste from "./nis-triste.webp";

// three.js n'est chargé qu'après l'affichage de la page
const Avatar3D = lazy(() => import("./Avatar3D"));

let possible; // vérifié une seule fois
function troisDPossible() {
  if (possible === undefined) {
    try {
      const gl = document.createElement("canvas").getContext("webgl2");
      possible = !!gl;
      gl?.getExtension("WEBGL_lose_context")?.loseContext();
    } catch {
      possible = false;
    }
  }
  return possible;
}

class SiErreur extends Component {
  state = { erreur: false };
  static getDerivedStateFromError() {
    return { erreur: true };
  }
  render() {
    return this.state.erreur ? this.props.secours : this.props.children;
  }
}

export default function Nis3D({ className = "", humeur, titre = "Nis, le guide de NIStage", onClick, ...props }) {
  const image = (
    <div className={`nis3d ${className}`} role="img" aria-label={titre} onClick={onClick}>
      <img src={humeur === "triste" ? nisTriste : nis} alt="" />
    </div>
  );
  if (!troisDPossible()) return image;
  return (
    <SiErreur secours={image}>
      <Suspense fallback={<div className={className} />}>
        <Avatar3D className={className} humeur={humeur} titre={titre} onClick={onClick} {...props} />
      </Suspense>
    </SiErreur>
  );
}
