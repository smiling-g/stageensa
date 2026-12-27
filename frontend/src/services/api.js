// Client HTTP unique vers l'API Spring Boot.
// - ajoute le jeton JWT (F1.4) à chaque requête ;
// - transforme les erreurs JSON du backend {status, message} en exceptions lisibles ;
// - déconnecte l'utilisateur si le jeton est expiré (401).

import { controleTaille, LIMITE_MO } from "./fichiers";

const API =
  import.meta.env.VITE_API_URL ||
  (["localhost", "127.0.0.1"].includes(window.location.hostname)
    ? "http://localhost:8081"
    : "https://stageensa-api.vercel.app");

const CLE = "stageensakh.session";

export function getSession() {
  const brut = localStorage.getItem(CLE) || sessionStorage.getItem(CLE);
  if (!brut) return null;
  try {
    const s = JSON.parse(brut);
    if (s.expire && Date.now() > s.expire) {
      clearSession();
      return null;
    }
    return s;
  } catch {
    return null;
  }
}

export function setSession(session, souvenir) {
  clearSession();
  (souvenir ? localStorage : sessionStorage).setItem(CLE, JSON.stringify(session));
}

export function clearSession() {
  localStorage.removeItem(CLE);
  sessionStorage.removeItem(CLE);
}

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

async function requete(methode, chemin, { corps, formulaire, brut } = {}) {
  const session = getSession();
  const headers = {};
  // Pas de jeton sur les routes publiques d'authentification : un ancien jeton invalide ferait échouer la connexion
  const publique = (chemin.startsWith("/api/auth/") && chemin !== "/api/auth/moi") || chemin === "/api/statistiques-publiques"
    || chemin.startsWith("/api/public/");
  if (session?.token && !publique) headers.Authorization = `Bearer ${session.token}`;
  let body;
  if (formulaire) body = formulaire;
  else if (corps !== undefined) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(corps);
  }
  let rep;
  try {
    rep = await fetch(API + chemin, { method: methode, headers, body });
  } catch {
    throw new ApiError(0, "Serveur injoignable. Vérifiez votre connexion et réessayez.");
  }
  if (rep.status === 401 && session && !publique) {
    clearSession();
    window.location.assign(`/login?role=${session.role}&expire=1`);
  }
  if (!rep.ok) {
    let message = rep.status === 413 ? `Fichier trop volumineux : ${LIMITE_MO} Mo maximum.` : `Erreur ${rep.status}`;
    try {
      const j = await rep.json();
      if (j.message) message = j.message;
    } catch {
      /* pas de JSON */
    }
    throw new ApiError(rep.status, message);
  }
  if (brut) return rep;
  if (rep.status === 204) return null;
  const texte = await rep.text();
  return texte ? JSON.parse(texte) : null;
}

export const api = {
  get: (c) => requete("GET", c),
  post: (c, corps) => requete("POST", c, { corps: corps ?? {} }),
  put: (c, corps) => requete("PUT", c, { corps }),
  del: (c) => requete("DELETE", c),
  /** Envoi de fichiers (multipart). limiteMo : taille maximale de l'ensemble des fichiers de l'envoi. */
  envoyer: (c, champs, methode = "POST", limiteMo = LIMITE_MO) => {
    const trop = controleTaille(Object.values(champs).filter((v) => v instanceof Blob), limiteMo);
    if (trop) return Promise.reject(new ApiError(413, trop));
    const f = new FormData();
    Object.entries(champs).forEach(([k, v]) => v !== undefined && v !== null && v !== "" && f.append(k, v));
    return requete(methode, c, { formulaire: f });
  },
  /** Lit un fichier protégé (image du logo par exemple) et renvoie une adresse locale affichable. */
  async image(chemin) {
    const rep = await requete("GET", chemin, { brut: true });
    return URL.createObjectURL(await rep.blob());
  },
  /** Télécharge un fichier protégé (PDF) et l'ouvre dans un nouvel onglet. */
  async ouvrir(chemin, nom = "document.pdf") {
    const rep = await requete("GET", chemin, { brut: true });
    const blob = await rep.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.target = "_blank";
    a.rel = "noopener";
    if (!blob.type.includes("pdf")) a.download = nom;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 60000);
  },
};
