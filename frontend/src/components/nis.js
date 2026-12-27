// Petits messages envoyés à Nis depuis n'importe quelle page (erreur, succès, bonjour, au revoir).
export function direNis(detail) {
  window.dispatchEvent(new CustomEvent("nis", { detail }));
}

// Prénom affiché par Nis (ou nom de l'entreprise)
export function prenomDe(utilisateur) {
  if (!utilisateur) return "";
  return utilisateur.prenom || utilisateur.raisonSociale || (utilisateur.nomComplet || "").split(" ")[0] || "";
}
