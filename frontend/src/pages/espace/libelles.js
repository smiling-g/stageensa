// Libellés lisibles (avec accents) pour les codes envoyés par le serveur :
// « PRESIDENT » devient « président », « CONVENTION_A_VALIDER » devient « convention à valider ».
const MOTS = {
  A: "à", AJOUTE: "ajouté", ACCEPTEE: "acceptée", ANNULEE: "annulée", DELIVREE: "délivrée", CONFIRMEE: "confirmée", DEPOSE: "déposé",
  DEVERROUILLE: "déverrouillé", EVALUATION: "évaluation", EXPIREE: "expirée", PLANIFIE: "planifié", PLANIFIEE: "planifiée",
  PROCES: "procès", REFUSE: "refusé", REFUSEE: "refusée", RESULTAT: "résultat", SIGNEE: "signée", VALIDE: "validé",
  VALIDEE: "validée", PRESIDENT: "président", ETUDIANT: "étudiant", TRES: "très", PV: "PV", PFE: "PFE", VERIFIER: "vérifier", REJETEE: "rejetée", MODIFIEE: "modifiée",
};

/** Code en majuscules avec « _ » → texte en minuscules, accentué. */
export function libelle(code) {
  if (!code) return "";
  return String(code)
    .split("_")
    .map((m) => MOTS[m] || m.toLowerCase())
    .join(" ");
}

const RANGS = ["Première", "Deuxième", "Troisième"];

/** Année du cycle ingénieur (1 à 3) : « Troisième année, cycle ingénieur ». */
export const anneeCycle = (n) => (RANGS[n - 1] ? `${RANGS[n - 1]} année, cycle ingénieur` : "—");
