// Filtres communs aux listes de conventions (entreprise et coordinateur).
import { TYPES_OFFRE } from "./ui";
import { parDate, parTexte, useFiltrage } from "./Filtrage";

/** VALIDEE avec un fichier signé déposé : il reste au coordinateur à vérifier la signature. */
export const etatConvention = (c) => (c.signatureAVerifier ? "SIGNATURE" : c.statut);

export const FILTRES_CONVENTION = [
  { id: "ALL", label: "Toutes" }, { id: "BROUILLON", label: "Brouillons" }, { id: "A_VALIDER", label: "À valider" }, { id: "REFUSEE", label: "Refusées" },
  { id: "VALIDEE", label: "À signer" }, { id: "SIGNATURE", label: "Signature à vérifier" }, { id: "SIGNEE", label: "Signées" }, { id: "ANNULEE", label: "Annulées" },
];

/** Attestation de fin de stage : seulement pour un stage signé. */
export const CHAMP_ATTESTATION = {
  id: "attestation", label: "Attestation de fin de stage", tous: "Toutes",
  valeur: (x) => (x.attestation ? "Délivrée" : x.statut === "SIGNEE" ? "Pas encore délivrée" : null),
};

export function useFiltresConventions(liste, { entreprise = true, annee = true } = {}) {
  return useFiltrage(liste, {
    texte: (x) => [x.numero, x.etudiant, x.entreprise, x.sujet, x.offre, x.encadrant].join(" "),
    champs: [
      { id: "type", label: "Type de stage", valeur: (x) => x.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (x) => x.filiere },
      entreprise && { id: "entreprise", label: "Entreprise", tous: "Toutes", valeur: (x) => x.entreprise },
      { id: "encadrant", label: "Encadrant", valeur: (x) => x.encadrant },
      CHAMP_ATTESTATION,
      annee && { id: "annee", label: "Année universitaire", tous: "Toutes", valeur: (x) => x.anneeUniversitaire },
      { id: "debut", label: "Début du stage", type: "periode", valeur: (x) => x.dateDebut },
    ].filter(Boolean),
    tris: [
      { id: "recent", label: "Plus récentes", compare: (a, b) => b.id - a.id },
      { id: "debut", label: "Début le plus proche", compare: parDate((x) => x.dateDebut) },
      { id: "nom", label: "Étudiant de A à Z", compare: parTexte((x) => x.etudiant) },
    ],
  });
}
