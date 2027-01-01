/** Anti-plagiat : dit si une analyse relancée donne le même résultat que la précédente. Renvoie { texte, ton } (ton : "ok", "ko" ou ""). */
export const pct = (t) => `${String(t).replace(".", ",")}\u00a0%`; // espace insécable : « % » ne passe pas seul à la ligne

const contenu = (a) => JSON.stringify([a.sources.map((s) => [s.etudiant, s.annee, s.taux]), a.passages.map((p) => [p.page, p.etudiantSource, p.mots])]);
const rapports = (n) => `${n} rapport${n > 1 ? "s" : ""}`;

export function comparerAnalyses(avant, apres) {
  if (avant.statut !== apres.statut) {
    return apres.statut === "ANALYSE"
      ? { texte: `Résultat différent : le texte du rapport est maintenant lisible, avec un taux de ${pct(apres.taux)}.`, ton: apres.niveau === "ELEVE" ? "ko" : "" }
      : { texte: "Résultat différent : le texte du rapport ne peut plus être lu.", ton: "ko" };
  }
  if (apres.statut !== "ANALYSE") return { texte: "Même résultat : le texte du rapport ne peut toujours pas être lu.", ton: "" };
  const compares = avant.rapportsCompares === apres.rapportsCompares ? ""
    : ` Le rapport est maintenant comparé à ${rapports(apres.rapportsCompares)}, au lieu de ${avant.rapportsCompares}.`;
  if (avant.taux !== apres.taux) {
    const hausse = apres.taux > avant.taux;
    return {
      texte: `Résultat différent : le taux ${hausse ? "augmente" : "baisse"}, de ${pct(avant.taux)} à ${pct(apres.taux)}.${compares}`,
      ton: hausse ? (apres.niveau === "ELEVE" ? "ko" : "") : "ok",
    };
  }
  if (contenu(avant) !== contenu(apres)) return { texte: `Même taux (${pct(apres.taux)}), mais les rapports ou les passages qui ressemblent ont changé.${compares}`, ton: "" };
  return { texte: `Même résultat : le taux reste à ${pct(apres.taux)}.${compares || " Rien n'a changé depuis la dernière analyse."}`, ton: "ok" };
}
