// Ce que dit Nis sur chaque page. « geste » : salut, joie, reflexion ou au-revoir.
// Tutoiement pour les étudiants et les visiteurs, vouvoiement pour les entreprises et le personnel de l'école.

const VISITEUR = {
  "/": { geste: "salut", texte: "Bonjour, je suis Nis ! Je t'accompagne sur NIStage, de la première candidature jusqu'à la soutenance. Clique sur moi quand tu veux." },
  "/login": { geste: "reflexion", texte: "Choisis ton profil, puis entre ton e-mail et ton mot de passe. Mot de passe oublié ? Le lien sous le formulaire t'aide à en choisir un nouveau." },
  "/mot-de-passe-oublie": { geste: "reflexion", texte: "Entre ton adresse e-mail : je t'envoie un lien pour choisir un nouveau mot de passe." },
  "/reinitialiser-mot-de-passe": { geste: "reflexion", texte: "Choisis un nouveau mot de passe d'au moins 8 caractères, puis connecte-toi avec lui." },
  "/register": { geste: "salut", texte: "Choisis ton profil pour créer ton compte. Les enseignants et les coordinateurs reçoivent leur compte de l'école." },
  "/register/etudiant": { geste: "reflexion", texte: "Pour créer ton compte, il te faut ton numéro étudiant : seuls les étudiants de la liste de l'école peuvent s'inscrire." },
  "/register/entreprise": { geste: "salut", texte: "Après votre inscription, le coordinateur valide votre compte. Vous pourrez ensuite publier vos offres." },
};

const ESPACES = {
  etudiant: {
    "": { geste: "salut", texte: "Voici ton tableau de bord : tes candidatures, ta convention et tes prochaines échéances, en un coup d'œil." },
    offres: { geste: "joie", texte: "Voici les offres de ta filière. Celles marquées « Recommandé pour vous » correspondent le mieux à tes compétences. Le cœur ajoute une offre à tes favoris." },
    candidatures: { geste: "reflexion", texte: "Suis ici l'état de tes candidatures. Quand une entreprise t'accepte, confirme vite : le délai est limité !" },
    convention: { geste: "reflexion", texte: "Ta convention apparaît dès que tu confirmes un stage. Une fois validée, télécharge-la, fais-la signer, puis dépose la version signée ici." },
    suivi: { geste: "salut", texte: "Pendant ton stage, dépose un rapport d'avancement au moins tous les 15 jours, puis ton rapport final avant la soutenance." },
    notifications: { geste: "salut", texte: "Toutes tes notifications sont ici. Les plus importantes t'arrivent aussi par e-mail." },
    profil: { geste: "reflexion", texte: "Complète ton profil : tes compétences servent à calculer ta compatibilité avec chaque offre." },
  },
  entreprise: {
    "": { geste: "salut", texte: "Bienvenue dans votre espace : vos offres, les candidatures reçues et vos prochaines échéances." },
    offres: { geste: "reflexion", texte: "Créez une offre en brouillon, puis soumettez-la : le coordinateur de chaque filière la valide pour ses étudiants." },
    candidatures: { geste: "reflexion", texte: "Examinez les candidatures, proposez un entretien, puis acceptez ou refusez. Je préviens l'étudiant à chaque étape." },
    conventions: { geste: "salut", texte: "Retrouvez ici vos conventions de stage et téléchargez-les une fois validées." },
    suivi: { geste: "salut", texte: "Suivez vos stagiaires et évaluez-les à la fin de leur stage." },
    notifications: { geste: "salut", texte: "Toutes vos notifications sont ici. Les plus importantes arrivent aussi par e-mail." },
    profil: { geste: "joie", texte: "Ajoutez le logo de votre entreprise : il apparaîtra sur vos conventions de stage." },
  },
  enseignant: {
    "": { geste: "salut", texte: "Bonjour ! Voici vos étudiants encadrés et vos prochaines soutenances." },
    etudiants: { geste: "reflexion", texte: "Suivez les rapports de vos étudiants et donnez-leur votre avis." },
    soutenances: { geste: "reflexion", texte: "Voici vos jurys. Après la soutenance, saisissez votre note : elle est verrouillée une fois le procès-verbal validé." },
    notifications: { geste: "salut", texte: "Toutes vos notifications sont ici. Les plus importantes arrivent aussi par e-mail." },
    profil: { geste: "salut", texte: "Modifiez ici vos informations et votre mot de passe." },
  },
  coordinateur: {
    "": { geste: "salut", texte: "Voici le tableau de bord de l'école : placements, offres, conventions et soutenances." },
    comptes: { geste: "reflexion", texte: "Les entreprises qui viennent de s'inscrire attendent votre validation." },
    offres: { geste: "reflexion", texte: "Validez ou refusez les offres pour votre filière : vos étudiants ne voient que celles que vous avez validées." },
    conventions: { geste: "reflexion", texte: "Vérifiez et validez les conventions : le PDF est généré avec son numéro unique." },
    encadrement: { geste: "reflexion", texte: "Affectez un encadrant à chaque stage signé, dans la limite d'étudiants fixée dans les paramètres." },
    soutenances: { geste: "salut", texte: "Planifiez les soutenances des PFE et composez les jurys." },
    utilisateurs: { geste: "reflexion", texte: "Gérez les comptes : un compte désactivé ne peut plus se connecter, mais son historique est gardé." },
    "liste-ecole": { geste: "reflexion", texte: "Ajoutez, corrigez ou retirez des étudiants, un par un ou avec un fichier CSV." },
    parametres: { geste: "reflexion", texte: "Ici, vous réglez les valeurs des règles : délais, nombre de candidatures, pondération des notes…" },
    annees: { geste: "reflexion", texte: "À la clôture d'une année, ses données passent en lecture seule." },
    journal: { geste: "salut", texte: "Le journal garde la trace de toutes les actions importantes." },
    notifications: { geste: "salut", texte: "Toutes vos notifications sont ici. Les plus importantes arrivent aussi par e-mail." },
    profil: { geste: "salut", texte: "Modifiez ici vos informations et votre mot de passe." },
  },
};

const GENERAL_OFFRES = { geste: "reflexion", texte: "Vous consultez les offres : chaque coordinateur de filière les valide pour sa filière." };

/** Message de la page : { geste, texte }, ou null pour une page sans message. */
export function messagePour(chemin, session) {
  const propre = chemin.replace(/\/+$/, "") || "/";
  if (VISITEUR[propre]) return VISITEUR[propre];
  const m = propre.match(/^\/espace\/([a-z]+)(?:\/([a-z-]+))?/);
  if (!m) return null;
  const [, role, page = ""] = m;
  if (role === "coordinateur" && page === "offres" && !session?.utilisateur?.filiere) return GENERAL_OFFRES;
  return ESPACES[role]?.[page] || null;
}
