// Titre de l'onglet du navigateur : « Mes candidatures · NIStage ENSAKH »
import { useEffect } from "react";
import { useLocation } from "react-router-dom";
import { NAV } from "../pages/espace/EspaceLayout";

const SITE = "NIStage ENSAKH";
const PUBLIQUES = [
  ["/login", "Connexion"],
  ["/register", "Créer un compte"],
  ["/mot-de-passe-oublie", "Mot de passe oublié"],
  ["/reinitialiser-mot-de-passe", "Nouveau mot de passe"],
  ["/verifier", "Vérifier un document"],
];

function titrePour(chemin) {
  const p = chemin.replace(/\/+$/, "") || "/";
  if (p === "/") return SITE;
  const page = Object.values(NAV).flat().flatMap((g) => g.items).find((i) => i.to === p);
  const publique = PUBLIQUES.find(([base]) => p === base || p.startsWith(`${base}/`));
  return `${page?.label || publique?.[1] || "Page introuvable"} · ${SITE}`;
}

export default function TitrePage() {
  const { pathname } = useLocation();
  useEffect(() => {
    document.title = titrePour(pathname);
  }, [pathname]);
  return null;
}
