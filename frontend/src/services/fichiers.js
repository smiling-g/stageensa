// Limite de taille des fichiers envoyés.
// L'API en ligne est hébergée sur Vercel, qui refuse toute requête de plus de 4,5 Mo avant même qu'elle
// n'atteigne le serveur, et sans réponse lisible par le navigateur (« Serveur injoignable »).
// On contrôle donc la taille AVANT l'envoi, et chaque champ de dépôt affiche cette limite.
export const LIMITE_MO = 4;

/** Taille lisible : « 850 Ko », « 3,2 Mo ». */
export function tailleLisible(octets) {
  if (octets < 1024 * 1024) return `${Math.max(1, Math.round(octets / 1024))} Ko`;
  return `${(octets / (1024 * 1024)).toFixed(1).replace(".", ",")} Mo`;
}

/** Message d'erreur si les fichiers d'un même envoi dépassent la limite, sinon null. */
export function controleTaille(fichiers, limiteMo = LIMITE_MO) {
  const liste = fichiers.filter((f) => f && typeof f.size === "number");
  const total = liste.reduce((s, f) => s + f.size, 0);
  if (total <= limiteMo * 1024 * 1024) return null;
  const plusieurs = liste.length > 1;
  return `${plusieurs ? "Vos fichiers pèsent" : "Ce fichier pèse"} ${tailleLisible(total)} : la limite est de ${limiteMo} Mo${plusieurs ? " pour l'ensemble" : ""}. `
    + `Réduisez ${plusieurs ? "leur" : "sa"} taille (export PDF en « taille réduite » ou compresseur de PDF), puis réessayez.`;
}
