/** Choix de compétences : celles cochées dans la liste (ids), celles ajoutées avec « Autre » (ajouts), et le texte en cours. */
export const choixInitial = (ids) => ({ ids: ids || [], ajouts: [], saisie: "", autre: false });

/** « Power BI, Kubernetes » : plusieurs compétences d'un coup. */
export const decouper = (texte) => texte.split(/[,;\n]/).map((x) => x.trim().replace(/\s+/g, " ")).filter(Boolean);

/** Même comparaison que le serveur : casse, accents, espaces et tirets ignorés. */
export const cle = (nom) => nom.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().replace(/[\s-]+/g, "");

/** Un texte écrit sans cliquer sur « Ajouter » est envoyé aussi : rien n'est perdu. */
export const choixPourEnvoi = (v) => ({ competenceIds: v.ids, competencesAjoutees: [...v.ajouts, ...(v.autre ? decouper(v.saisie) : [])] });
