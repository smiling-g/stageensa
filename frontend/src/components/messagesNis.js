// Ce que dit Nis sur chaque page. « geste » : salut, joie, reflexion ou au-revoir.
// Tutoiement pour les étudiants et les visiteurs, vouvoiement pour les entreprises et le personnel de l'école.

const VISITEUR = {
  "/": { geste: "salut", texte: "Bonjour, je suis Nis ! Je t'accompagne sur NIStage, de la première candidature jusqu'à la soutenance. Clique sur moi quand tu veux." },
  "/login": { geste: "reflexion", texte: "Choisis ton profil, puis entre ton e-mail et ton mot de passe. Mot de passe oublié ? Le lien sous le formulaire t'aide à en choisir un nouveau." },
  "/mot-de-passe-oublie": { geste: "reflexion", texte: "Entre ton adresse e-mail : je t'envoie un lien pour choisir un nouveau mot de passe." },
  "/reinitialiser-mot-de-passe": { geste: "reflexion", texte: "Choisis un nouveau mot de passe d'au moins 8 caractères, puis connecte-toi avec lui." },
  "/register": { geste: "salut", texte: "Choisis ton profil pour créer ton compte. Les enseignants et les coordinateurs reçoivent leur compte de l'école." },
  "/register/etudiant": { geste: "reflexion", texte: "Pour créer ton compte, il te faut ton numéro étudiant : seuls les étudiants de la liste de l'école peuvent s'inscrire." },
  "/verifier": { geste: "reflexion", texte: "Scanne le QR code d'une convention ou d'un procès-verbal, ou saisis son code : je te dis s'il est authentique et toujours valable." },
  "/register/entreprise": { geste: "salut", texte: "Après votre inscription, le coordinateur valide votre compte. Vous pourrez ensuite publier vos offres." },
};

const ESPACES = {
  etudiant: {
    "": { geste: "salut", texte: "Voici ton tableau de bord : tes candidatures, ta convention et tes prochaines échéances, en un coup d'œil." },
    offres: { geste: "joie", texte: "Voici les offres de ta filière. Celles marquées « Recommandé pour vous » correspondent le mieux à tes compétences. Le cœur ajoute une offre à tes favoris." },
    candidatures: { geste: "reflexion", texte: "Suis ici l'état de tes candidatures. Quand une entreprise t'accepte, confirme vite : le délai est limité !" },
    convention: { geste: "reflexion", texte: "Ta convention apparaît dès que tu confirmes un stage. Une fois validée, signe-la en ligne, ou imprime-la et dépose ici la version signée." },
    suivi: { geste: "salut", texte: "Pendant ton stage, dépose un rapport d'avancement au moins tous les 15 jours, puis ton rapport final avant la soutenance." },
    notifications: { geste: "salut", texte: "Toutes tes notifications sont ici. Les plus importantes t'arrivent aussi par e-mail." },
    profil: { geste: "reflexion", texte: "Complète ton profil : tes compétences servent à calculer ta compatibilité avec chaque offre." },
  },
  entreprise: {
    "": { geste: "salut", texte: "Bienvenue dans votre espace : vos offres, les candidatures reçues et vos prochaines échéances." },
    offres: { geste: "reflexion", texte: "Créez une offre en brouillon, puis soumettez-la : le coordinateur de chaque filière la valide pour ses étudiants." },
    candidatures: { geste: "reflexion", texte: "Examinez les candidatures, proposez un entretien si besoin, puis acceptez ou refusez. Je préviens l'étudiant à chaque étape." },
    conventions: { geste: "salut", texte: "Complétez la convention puis envoyez-la au coordinateur. S'il la refuse, corrigez-la et renvoyez-la." },
    suivi: { geste: "salut", texte: "Suivez vos stagiaires et évaluez-les à la fin de leur stage." },
    notifications: { geste: "salut", texte: "Toutes vos notifications sont ici. Les plus importantes arrivent aussi par e-mail." },
    profil: { geste: "joie", texte: "Ajoutez le logo de votre entreprise : il apparaîtra sur vos conventions de stage." },
  },
  enseignant: {
    "": { geste: "salut", texte: "Bonjour ! Voici vos étudiants encadrés et vos prochaines soutenances." },
    etudiants: { geste: "reflexion", texte: "Suivez les rapports de vos étudiants et donnez-leur votre avis. Pour un PFE, l'anti-plagiat compare le rapport final aux rapports déposés avant lui." },
    soutenances: { geste: "reflexion", texte: "Après chaque soutenance, saisissez votre note. Vous voyez la vôtre et la moyenne du jury ; tout est verrouillé une fois le procès-verbal validé." },
    verifier: { geste: "reflexion", texte: "Saisissez le code imprimé sous le QR code, ou déposez le PDF : je vous dis si le document est authentique et toujours valable." },
    "anti-plagiat": { geste: "reflexion", texte: "Les rapports finals de vos étudiants et de vos jurys, du plus suspect au moins suspect. Cliquez sur une ligne pour lire les passages repris." },
    notifications: { geste: "salut", texte: "Toutes vos notifications sont ici. Les plus importantes arrivent aussi par e-mail." },
    profil: { geste: "salut", texte: "Modifiez ici vos informations et votre mot de passe." },
  },
  coordinateur: {
    "": { geste: "salut", texte: "Voici le tableau de bord de l'école : placements, offres, conventions et soutenances." },
    comptes: { geste: "reflexion", texte: "Les entreprises qui viennent de s'inscrire attendent votre validation." },
    offres: { geste: "reflexion", texte: "Validez ou refusez les offres pour votre filière : vos étudiants ne voient que celles que vous avez validées." },
    conventions: { geste: "reflexion", texte: "Validez une convention en choisissant l'encadrant, puis vérifiez la version signée déposée par l'étudiant." },
    encadrement: { geste: "reflexion", texte: "L'encadrant se choisit à la validation de la convention. Ici, vous pouvez le remplacer et suivre la charge de chacun." },
    soutenances: { geste: "salut", texte: "Planifiez les soutenances des PFE et composez les jurys. La pastille « Ressemblance » donne le résultat de l'anti-plagiat du rapport final." },
    verifier: { geste: "reflexion", texte: "Saisissez le code imprimé sous le QR code, ou déposez le PDF : je vous dis si le document est authentique et toujours valable." },
    "anti-plagiat": { geste: "reflexion", texte: "Tous les rapports finals de l'année, chacun comparé aux rapports déposés avant lui. Une ligne rouge mérite d'être lue avant la soutenance." },
    observatoire: { geste: "joie", texte: "Voici ce que demandent les entreprises, comparé aux compétences de vos étudiants : les écarts montrent ce qu'il faudrait renforcer dans les cours." },
    utilisateurs: { geste: "reflexion", texte: "Gérez les comptes : un compte désactivé ne peut plus se connecter, mais son historique est gardé." },
    "liste-ecole": { geste: "reflexion", texte: "Ajoutez, corrigez ou retirez des étudiants, un par un ou avec un fichier CSV." },
    parametres: { geste: "reflexion", texte: "Ici, vous réglez les valeurs des règles : délais, nombre de candidatures, pondération des notes…" },
    annees: { geste: "reflexion", texte: "À la clôture d'une année, ses données passent en lecture seule." },
    journal: { geste: "salut", texte: "Le journal garde la trace de toutes les actions importantes." },
    notifications: { geste: "salut", texte: "Toutes vos notifications sont ici. Les plus importantes arrivent aussi par e-mail." },
    profil: { geste: "salut", texte: "Modifiez ici vos informations et votre mot de passe." },
  },
};

// Le coordinateur général consulte ce que les filières décident, et gère ce qui est commun à l'école
const GENERAL = {
  offres: { geste: "reflexion", texte: "Vous consultez les offres : chaque coordinateur de filière les valide pour sa filière." },
  conventions: { geste: "reflexion", texte: "Vous consultez les conventions de toutes les filières : chaque coordinateur de filière valide les siennes." },
  encadrement: { geste: "reflexion", texte: "Suivez ici la charge de chaque enseignant. Les encadrants sont choisis par les coordinateurs de filière." },
  soutenances: { geste: "salut", texte: "Suivez ici toutes les soutenances. Chaque coordinateur de filière planifie celles de ses étudiants." },
};
// Un coordinateur de filière consulte ce que le coordinateur général gère
const FILIERE = {
  comptes: { geste: "reflexion", texte: "Vous consultez les comptes entreprises : le coordinateur général les valide." },
  utilisateurs: { geste: "reflexion", texte: "Gérez ici les comptes de vos étudiants. Les autres comptes sont gérés par le coordinateur général." },
  parametres: { geste: "reflexion", texte: "Consultez ici les valeurs des règles. Le coordinateur général peut les modifier." },
  annees: { geste: "reflexion", texte: "Consultez ici les années. Le coordinateur général les ouvre et les clôture." },
};

/** Message de la page : { geste, texte }, ou null pour une page sans message. */
export function messagePour(chemin, session) {
  const propre = chemin.replace(/\/+$/, "") || "/";
  if (VISITEUR[propre]) return VISITEUR[propre];
  if (propre.startsWith("/verifier/")) return VISITEUR["/verifier"];
  const m = propre.match(/^\/espace\/([a-z]+)(?:\/([a-z-]+))?/);
  if (!m) return null;
  const [, role, page = ""] = m;
  const propreAuRole = role === "coordinateur" && (session?.utilisateur?.filiere ? FILIERE : GENERAL)[page];
  if (propreAuRole) return propreAuRole;
  return ESPACES[role]?.[page] || null;
}
