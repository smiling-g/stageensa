// Discussion avec Nis (ajout hors cahier des charges) : l'utilisateur connecté pose une question,
// le backend retrouve les règles utiles, ajoute les données de la personne et fait rédiger la réponse par un modèle de langage (ou répond sans IA).
import { useEffect, useRef, useState } from "react";
import { api } from "../services/api";

const typo = (t) => t.replace(/« /g, "«\u00a0").replace(/ ([»:;?!])/g, "\u00a0$1"); // pas de guillemet ni de ponctuation seuls en début de ligne

const QUESTION_MAX = 500;
const ECHANGES_ENVOYES = 4;

const SUGGESTIONS = {
  etudiant: ["Combien de candidatures me reste-t-il ?", "Où en est ma convention ?", "Comment est calculée ma note finale ?"],
  entreprise: ["Où en sont mes offres ?", "Comment proposer un entretien ?", "Comment évaluer un stagiaire ?"],
  enseignant: ["Que me reste-t-il à faire ?", "Où en sont mes étudiants ?", "Comment est calculée la note finale ?"],
  coordinateur: ["Qu'est-ce que j'ai à traiter ?", "Quel est le taux de placement ?", "Comment valider une convention ?"],
};

/**
 * service : nom du service d'IA (vide : réponses sans IA).
 * messages : [{ question, reponse, sources, ia, erreur }] ; gardés par GuideNis pour survivre à la fermeture de la fenêtre.
 * jouer(geste) : fait bouger l'avatar pendant la réflexion et à la réponse.
 */
export default function ChatNis({ role, service, messages, setMessages, jouer, onFermer }) {
  const [question, setQuestion] = useState("");
  const [attente, setAttente] = useState(false);
  const fil = useRef(null);
  const champ = useRef(null);
  const etudiant = role === "etudiant";

  useEffect(() => champ.current?.focus(), []);
  useEffect(() => {
    fil.current?.scrollTo({ top: fil.current.scrollHeight, behavior: "smooth" });
  }, [messages, attente]);

  // Pendant une longue réflexion, Nis refait son geste
  useEffect(() => {
    if (!attente) return undefined;
    jouer("reflexion");
    const t = setInterval(() => jouer("reflexion"), 3300);
    return () => clearInterval(t);
  }, [attente, jouer]);

  const demander = async (texte) => {
    const q = texte.trim();
    if (!q || attente) return;
    const historique = messages
      .filter((m) => m.reponse)
      .slice(-ECHANGES_ENVOYES)
      .map(({ question: avant, reponse }) => ({ question: avant, reponse }));
    const id = messages.length; // la liste ne fait que grandir : la position identifie l'échange
    const completer = (suite) => setMessages((l) => l.map((m) => (m.id === id ? { ...m, ...suite } : m)));
    setMessages((l) => [...l, { id, question: q }]);
    setQuestion("");
    setAttente(true);
    try {
      const r = await api.post("/api/assistant", { question: q, historique });
      completer({ reponse: r.reponse, sources: r.sources, ia: r.ia });
      jouer("joie");
    } catch (e) {
      completer({ erreur: e.message });
    } finally {
      setAttente(false);
      champ.current?.focus();
    }
  };

  return (
    <section
      className="nis-chat"
      role="dialog"
      aria-label="Discussion avec Nis"
      onKeyDown={(e) => e.key === "Escape" && onFermer()}
    >
      <header className="nis-chat__tete">
        <strong>Discuter avec Nis</strong>
        <button type="button" onClick={onFermer} aria-label="Fermer la discussion">×</button>
      </header>

      <div className="nis-chat__fil" ref={fil} role="log" aria-live="polite">
        <p className="nis-chat__nis">
          {etudiant
            ? "Pose-moi une question sur tes stages ou sur le site : je regarde les règles et ton dossier."
            : "Posez-moi une question sur les stages ou sur le site : je regarde les règles et votre dossier."}
        </p>
        {messages.length === 0 && (
          <div className="nis-chat__idees">
            {(SUGGESTIONS[role] || []).map((s) => (
              <button type="button" key={s} onClick={() => demander(s)}>{s}</button>
            ))}
          </div>
        )}
        {messages.map((m) => (
          <div key={m.id} className="nis-chat__echange">
            <p className="nis-chat__moi">{m.question}</p>
            {m.reponse && <p className="nis-chat__nis">{typo(m.reponse)}</p>}
            {m.reponse && m.ia === false && <small className="nis-chat__secours">Réponse directe, sans IA</small>}
            {m.erreur && <p className="nis-chat__nis is-ko">{m.erreur}</p>}
            {m.reponse && m.sources?.length > 0 && (
              <details className="nis-chat__sources">
                <summary>Règles consultées</summary>
                <ul>{m.sources.map((s) => <li key={s}>{s}</li>)}</ul>
              </details>
            )}
          </div>
        ))}
        {attente && <p className="nis-chat__nis nis-chat__attente">Nis réfléchit<i>.</i><i>.</i><i>.</i></p>}
      </div>

      <form
        className="nis-chat__saisie"
        onSubmit={(e) => {
          e.preventDefault();
          demander(question);
        }}
      >
        <input
          ref={champ}
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          maxLength={QUESTION_MAX}
          placeholder={etudiant ? "Écris ta question…" : "Écrivez votre question…"}
          aria-label="Question pour Nis"
          autoComplete="off"
        />
        <button type="submit" disabled={attente || !question.trim()}>Envoyer</button>
      </form>
      <small className="nis-chat__note">
        {service
          ? `Réponses rédigées par une IA (${service}), à qui ${etudiant ? "ta question et un résumé de ton dossier" : "votre question et un résumé de votre dossier"} sont envoyés. ${etudiant ? "Vérifie" : "Vérifiez"} les informations importantes.`
          : `Réponses tirées directement des règles du site et de ${etudiant ? "ton" : "votre"} dossier, sans IA.`}
      </small>
    </section>
  );
}
