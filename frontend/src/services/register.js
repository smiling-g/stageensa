// Inscription réelle (F1.1, F1.2) via l'API Spring Boot.
import { api, ApiError } from "./api";

// F1.1 : l'étudiant doit figurer dans la liste de l'école (numéro + e-mail)
export async function verifyStudent({ numero, email }) {
  try {
    const r = await api.post("/api/auth/verifier-etudiant", { numeroEtudiant: numero.trim(), email: email.trim() });
    return { nom: r.nom, prenom: r.prenom, filiere: r.filiere, annee: r.anneeEtude, derniereAnnee: r.derniereAnnee };
  } catch (e) {
    // 404 : absent de la liste de l'école ; autre erreur : on affiche aussi « non reconnu »
    if (!(e instanceof ApiError) || e.status !== 404) console.warn(e.message);
    return null;
  }
}

export async function registerStudent({ numero, email, password }) {
  return api.post("/api/auth/inscription/etudiant", { numeroEtudiant: numero.trim(), email: email.trim(), motDePasse: password });
}

// F1.2, RG3 : le compte entreprise est créé en attente de validation
export async function registerCompany({ nom, raisonSociale, secteur, ville, responsable, email, password }) {
  return api.post("/api/auth/inscription/entreprise", {
    raisonSociale: (raisonSociale ?? nom).trim(), secteur, ville, responsable: responsable.trim(),
    email: email.trim(), motDePasse: password,
  });
}

export const SECTEURS = [
  "Mines & Phosphates",
  "Industrie & Production",
  "Informatique & Digital",
  "Énergie & Environnement",
  "BTP & Immobilier",
  "Banque, Finance & Assurance",
  "Télécommunications",
  "Logistique & Transport",
  "Agroalimentaire",
  "Conseil & Services",
  "Autre",
];

export const VILLES = [
  "Khouribga", "Casablanca", "Rabat", "Marrakech", "Tanger", "Fès", "Béni Mellal",
  "Settat", "Agadir", "Kénitra", "Meknès", "Oujda", "Jorf Lasfar", "Ouarzazate", "Autre",
];
