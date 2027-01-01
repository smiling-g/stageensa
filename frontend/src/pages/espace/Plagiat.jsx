// Ajout hors cahier des charges : anti-plagiat des rapports finals.
// Réservé à l'encadrant, aux membres du jury et au coordinateur de la filière.
import { useState } from "react";
import { api } from "../../services/api";
import { comparerAnalyses, pct } from "./comparerAnalyses";
import { Bouton, Fenetre, fmtDate, useApi } from "./ui";
import "./Plagiat.css";

/** « de Hamza », mais « d'Imane » devant une voyelle. */
const deNom = (nom) => (/^[aeiouyàâéèêëîïôöûü]/i.test(nom || "") ? "d'" : "de ");
const NIVEAUX = { FAIBLE: "Ressemblance faible", MOYEN: "Ressemblance à vérifier", ELEVE: "Ressemblance élevée" };

/** Résultat complet : taux, rapports qui ressemblent, passages repris. */
export function AnalysePlagiat({ conventionId }) {
  const etat = useApi(`/api/plagiat/conventions/${conventionId}`);
  const [relance, setRelance] = useState(false);
  const [erreur, setErreur] = useState("");
  const [bilan, setBilan] = useState(null); // même résultat, ou résultat différent, après une relance
  const a = etat.data;
  if (etat.charge && !a) return <p className="es-muted pl-attente">Analyse du rapport en cours…</p>;
  if (etat.erreur) return <p className="es-alert es-alert--ko">{etat.erreur}</p>;
  if (!a) return null;
  if (a.statut === "AUCUN_RAPPORT") return <p className="co-empty">{a.message}</p>;

  const relancer = async () => {
    setRelance(true);
    setErreur("");
    setBilan(null);
    try {
      const nouvelle = await api.post(`/api/plagiat/conventions/${conventionId}/analyser`);
      setBilan(comparerAnalyses(a, nouvelle));
      await etat.recharger();
    } catch (e) {
      setErreur(e.message);
    } finally {
      setRelance(false);
    }
  };
  const pied = (
    <>
    {erreur && <p className="es-alert es-alert--ko" role="alert">{erreur}</p>}
    {bilan && <p className={`es-alert pl-bilan ${bilan.ton ? `es-alert--${bilan.ton}` : ""}`} role="status">{bilan.texte}</p>}
    <div className="pl-pied">
      <small className="es-muted">
        {a.dateAnalyse && <>Analyse du {fmtDate(a.dateAnalyse)}. </>}
        La bibliographie et les formules communes à beaucoup de rapports ne sont pas comptées.
      </small>
      <Bouton onClick={relancer} disabled={relance}>{relance ? "Analyse…" : "Relancer l'analyse"}</Bouton>
    </div>
    </>
  );
  if (a.statut === "TEXTE_INSUFFISANT") {
    return (
      <div className="pl">
        <p className="es-alert">{a.message}</p>
        {pied}
      </div>
    );
  }
  return (
    <div className="pl">
      <div className={`pl-score pl--${a.niveau}`}>
        <div className="pl-score__chiffre">
          <strong>{pct(a.taux)}</strong>
          <span>{NIVEAUX[a.niveau]}</span>
        </div>
        <div className="pl-jauge" role="img" aria-label={`Taux de ressemblance ${pct(a.taux)}, seuil d'alerte ${a.seuilAlerte} %`}>
          <i style={{ width: `${Math.min(100, a.taux)}%` }} />
          <b style={{ left: `${Math.min(100, a.seuilAlerte)}%` }} title={`Seuil d'alerte : ${a.seuilAlerte} %`} />
        </div>
        <p className="pl-score__texte">{a.message}</p>
        <p className="pl-score__meta">{a.nombreMots} mots analysés · comparé à {a.rapportsCompares} rapport{a.rapportsCompares > 1 ? "s" : ""} final{a.rapportsCompares > 1 ? "s" : ""} · seuil d'alerte {a.seuilAlerte} %</p>
      </div>

      {a.sources.length > 0 && (
        <div className="es-section">
          <h4>Rapports qui ressemblent</h4>
          <ul className="pl-sources">
            {a.sources.map((s, i) => (
              <li key={i}>
                <div>
                  <strong>{s.etudiant}</strong>
                  <small>{s.filiere} · {s.annee}{s.sujet ? ` · ${s.sujet}` : ""}</small>
                </div>
                <span className="pl-sources__taux">{pct(s.taux)}</span>
              </li>
            ))}
          </ul>
        </div>
      )}

      {a.passages.length > 0 && (
        <div className="es-section">
          <h4>Passages repris ({a.passages.length})</h4>
          <ol className="pl-passages">
            {a.passages.map((p, i) => (
              <li key={i}>
                <p className="pl-passages__ou">
                  Page {p.page} · {p.mots} mots · repris du rapport {deNom(p.etudiantSource)}<strong>{p.etudiantSource}</strong> ({p.anneeSource}){p.pageSource ? `, page ${p.pageSource}` : ""}
                </p>
                <blockquote><mark>{p.extrait}</mark></blockquote>
              </li>
            ))}
          </ol>
        </div>
      )}
      {pied}
    </div>
  );
}

/** Version courte pour les listes : pastille colorée qui ouvre le détail dans une fenêtre. */
export function PastillePlagiat({ conventionId, etudiant }) {
  const etat = useApi(`/api/plagiat/conventions/${conventionId}`);
  const [ouvert, setOuvert] = useState(false);
  const a = etat.data;
  let texte = "Anti-plagiat…";
  let classe = "pl-chip--attente";
  if (etat.erreur) texte = "Anti-plagiat indisponible";
  else if (a?.statut === "AUCUN_RAPPORT") texte = "Rapport final non déposé";
  else if (a?.statut === "TEXTE_INSUFFISANT") texte = "Texte du rapport illisible";
  else if (a?.statut === "ANALYSE") {
    texte = `Ressemblance ${pct(a.taux)}`;
    classe = `pl--${a.niveau}`;
  }
  const cliquable = a && a.statut !== "AUCUN_RAPPORT";
  return (
    <>
      <button type="button" className={`pl-chip ${classe}`} disabled={!cliquable} onClick={() => setOuvert(true)}
        title={cliquable ? "Voir le détail de l'analyse anti-plagiat" : undefined}>
        <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="11" cy="11" r="6.5" /><path d="M16 16l4.5 4.5" /></svg>
        {texte}
      </button>
      {ouvert && (
        <Fenetre titre={`Anti-plagiat · ${etudiant}`} onFermer={() => (setOuvert(false), etat.recharger())} large>
          <AnalysePlagiat conventionId={conventionId} />
        </Fenetre>
      )}
    </>
  );
}
