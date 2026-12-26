// Authentification réelle (F1.4) : POST /api/auth/connexion -> jeton JWT valable 8 h.
import { api, clearSession, getSession, setSession } from "./api";
import { prenomDe } from "../components/nis";

export const ROLE_API = { etudiant: "ETUDIANT", entreprise: "ENTREPRISE", enseignant: "ENSEIGNANT", coordinateur: "COORDINATEUR" };
export const ROLE_URL = Object.fromEntries(Object.entries(ROLE_API).map(([k, v]) => [v, k]));

export async function login({ role, email, password, remember }) {
  const r = await api.post("/api/auth/connexion", { email, motDePasse: password, role: ROLE_API[role] });
  const session = {
    token: r.token,
    role: ROLE_URL[r.utilisateur.role],
    utilisateur: r.utilisateur,
    expire: Date.now() + r.expireDansSecondes * 1000,
  };
  setSession(session, remember);
  // Nis dira bonjour en arrivant dans l'espace
  sessionStorage.setItem("nis.bonjour", prenomDe(r.utilisateur));
  return session;
}

export function logout() {
  // Nis dira au revoir sur la page suivante
  sessionStorage.setItem("nis.au-revoir", prenomDe(getSession()?.utilisateur));
  clearSession();
}

export { getSession };
