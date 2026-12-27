// Demande de confirmation dans une fenêtre du site, à la place de window.confirm
// (la boîte grise du navigateur ne suit pas le style du site). Renvoie une promesse : true si l'utilisateur confirme.
let ecouteur = null;

export function confirmer(message, { titre = "Confirmer ?", libelle = "Confirmer", danger = false } = {}) {
  if (!ecouteur) return Promise.resolve(window.confirm(message));
  return new Promise((resoudre) => ecouteur({ message, titre, libelle, danger, resoudre }));
}

/** Utilisé par le composant <Confirmations /> (une seule fois, dans l'espace). */
export function ecouterConfirmations(f) {
  ecouteur = f;
  return () => {
    if (ecouteur === f) ecouteur = null;
  };
}
