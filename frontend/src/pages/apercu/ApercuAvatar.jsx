// Page d'aperçu de Nis (avant de le placer sur tout le site) : /apercu-avatar
import { useRef, useState } from "react";
import Avatar3D from "../../components/Avatar3D";
import "./Apercu.css";

const SITUATIONS = [
  { id: "accueil", label: "Accueil", geste: "salut", texte: "Bonjour, je suis Nis ! Je vais t'accompagner sur NIStage, de ta première candidature jusqu'à ta soutenance." },
  { id: "connexion", label: "Connexion", geste: "reflexion", texte: "Connecte-toi avec ton adresse e-mail et ton mot de passe. Mot de passe oublié ? Le lien juste en dessous te permet d'en choisir un nouveau." },
  { id: "etudiant", label: "Espace étudiant", geste: "joie", texte: "Bienvenue dans ton espace ! Les offres de ta filière t'attendent, et celles qui te correspondent le mieux sont marquées « Recommandé pour vous »." },
  { id: "entreprise", label: "Espace entreprise", geste: "salut", texte: "Publiez une offre, puis suivez les candidatures : je vous préviens dès qu'un étudiant postule." },
  { id: "coordinateur", label: "Espace coordinateur", geste: "reflexion", texte: "Des offres et des conventions attendent ta validation. Tout est rangé dans le menu « Validations »." },
  { id: "erreur", label: "Action refusée", geste: "reflexion", texte: "Ce n'est pas possible pour l'instant : tu as déjà 5 candidatures actives. Retire-en une avant de postuler." },
  { id: "deconnexion", label: "Déconnexion", geste: "au-revoir", texte: "À bientôt ! Tes données sont enregistrées, tu retrouveras tout à ta prochaine connexion." },
];

const GESTES = [
  { id: "salut", label: "👋 Saluer" },
  { id: "joie", label: "🎉 Joie" },
  { id: "reflexion", label: "🤔 Réfléchir" },
  { id: "au-revoir", label: "👋 Au revoir" },
];

export default function ApercuAvatar() {
  const nis = useRef(null);
  const [situation, setSituation] = useState(SITUATIONS[0]);
  const choisir = (s) => (setSituation(s), nis.current?.jouer(s.geste));

  return (
    <div className="apercu">
      <div className="apercu__scene">
        <p key={situation.id} className="nis-bulle">{situation.texte}</p>
        <Avatar3D ref={nis} className="apercu__nis" />
      </div>
      <div className="apercu__panneau">
        <span className="apercu__pastille">Aperçu · pas encore sur le site</span>
        <h1>Voici Nis, le guide 3D de NIStage</h1>
        <p>
          Nis flotte, cligne des yeux et te suit du regard : bouge la souris pour le voir tourner la tête.
          Clique sur lui pour le rendre joyeux. Choisis une situation pour voir ce qu'il dirait sur le site.
        </p>
        <h2>Situations</h2>
        <div className="apercu__boutons">
          {SITUATIONS.map((s) => (
            <button key={s.id} className={s.id === situation.id ? "est-choisi" : ""} onClick={() => choisir(s)}>{s.label}</button>
          ))}
        </div>
        <h2>Gestes</h2>
        <div className="apercu__boutons">
          {GESTES.map((g) => <button key={g.id} onClick={() => nis.current?.jouer(g.id)}>{g.label}</button>)}
        </div>
      </div>
    </div>
  );
}
