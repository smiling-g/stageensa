// F5.3, F5.4 : le tuteur commente les rapports (RG35) et évalue le stagiaire en fin de stage (RG36).
import { useState } from "react";
import { api } from "../../services/api";
import { Rapports } from "../etudiant/Suivi";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { Bouton, Champ, Chargement, EnTete, Fiche, Filtres, Maitre, TYPES_OFFRE, Tableau, Vide, fmtDate, useApi, useToast } from "../espace/ui";

const aujourdhui = () => new Date().toISOString().slice(0, 10);
/** État d'un stage signé, du point de vue du tuteur. */
const etatStage = (c) => (c.dateDebut > aujourdhui() ? "AVENIR" : c.dateFin >= aujourdhui() ? "ENCOURS" : c.evaluee ? "EVALUE" : "AEVALUER");
const ETATS = { AVENIR: ["À venir", "draft"], ENCOURS: ["En cours", "info"], AEVALUER: ["À évaluer", "wait"], EVALUE: ["Évalué", "ok"] };
const ONGLETS = [{ id: "ALL", label: "Tous" }, { id: "ENCOURS", label: "En cours" }, { id: "AEVALUER", label: "À évaluer" }, { id: "EVALUE", label: "Évalués" }];
const Etat = ({ c }) => { const [t, k] = ETATS[etatStage(c)]; return <span className={`co-status co-status--${k}`}>{t}</span>; };

export default function Suivi() {
  const etat = useApi("/api/conventions/mes-conventions");
  const [sel, setSel] = useState(null);
  const [onglet, setOnglet] = useState("ALL");
  const { action, montrer, element } = useToast();
  const stages = (etat.data || []).filter((c) => c.statut === "SIGNEE");
  const c = stages.find((x) => x.id === sel);
  const f = useFiltrage(stages.filter((x) => onglet === "ALL" || etatStage(x) === onglet), {
    texte: (x) => [x.etudiant, x.sujet, x.offre, x.numero].join(" "),
    champs: [
      { id: "type", label: "Type de stage", valeur: (x) => x.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "tuteur", label: "Tuteur", valeur: (x) => x.tuteur && `${x.tuteur.prenom || ""} ${x.tuteur.nom}`.trim() },
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (x) => x.filiere },
      { id: "annee", label: "Année universitaire", tous: "Toutes", valeur: (x) => x.anneeUniversitaire },
      { id: "fin", label: "Fin du stage", type: "periode", valeur: (x) => x.dateFin },
    ],
    tris: [{ id: "fin", label: "Fin la plus proche", compare: parDate((x) => x.dateFin) }, { id: "nom", label: "Nom de A à Z", compare: parTexte((x) => x.etudiant) }],
  });
  return (
    <>
      <EnTete titre="Suivi des stagiaires" sous="Commentez les rapports pendant le stage, puis évaluez le stagiaire à la fin." />
      <BarreFiltres {...f.barre} placeholder="Étudiant ou sujet…">
        <Filtres options={ONGLETS} valeur={onglet} onChange={setOnglet} compte={(k) => stages.filter((x) => k === "ALL" || etatStage(x) === k).length} />
      </BarreFiltres>
      <Chargement etat={etat}>
        {() => (
          <Maitre
            ouvert={!!c}
            onFermer={() => setSel(null)}
            icone="supervise"
            vide="Sélectionnez un stagiaire pour lire ses rapports ou l'évaluer."
            tableau={
              <Tableau
                colonnes={[
                  { label: "Stagiaire", cell: (x) => <><strong>{x.etudiant}</strong><small>{x.filiere} · {TYPES_OFFRE[x.type]}</small></> },
                  { label: "Sujet", cell: (x) => <span className="co-clamp">{x.sujet || x.offre}</span> },
                  { label: "Période", cell: (x) => <>{fmtDate(x.dateDebut)}<small>au {fmtDate(x.dateFin)}</small></> },
                  { label: "État", cell: (x) => <Etat c={x} /> },
                ]}
                lignes={f.lignes}
                selection={sel}
                onSelect={(x) => setSel(x.id)}
                vide={stages.length ? "Aucun stagiaire dans cette vue." : "Aucun stage signé pour le moment."}
              />
            }
            detail={
              c && (
                <Fiche statut={<Etat c={c} />} titre={c.etudiant} onFermer={() => setSel(null)}
                  lignes={[["Sujet", c.sujet || c.offre], ["Période", `${fmtDate(c.dateDebut)} → ${fmtDate(c.dateFin)}`], ["Encadrant", c.encadrant]]}>
                  <div className="es-section">
                    <h4>Évaluation de fin de stage</h4>
                    <Evaluation key={c.id} c={c} action={action} onEvaluee={etat.recharger} />
                  </div>
                  <div className="es-section">
                    <h4>Rapports d'avancement</h4>
                    <Rapports key={c.id} conventionId={c.id} montrer={montrer} action={action} peutCommenter />
                  </div>
                </Fiche>
              )
            }
          />
        )}
      </Chargement>
      {element}
    </>
  );
}

export function Evaluation({ c, action, lectureSeule, onEvaluee }) {
  const existante = useApi(`/api/suivi/conventions/${c.id}/evaluation`);
  const criteres = useApi("/api/suivi/criteres");
  const [notes, setNotes] = useState({});
  const [appreciation, setAppreciation] = useState("");
  const termine = new Date(c.dateFin + "T00:00") < new Date();
  if (existante.charge) return <Vide>Chargement…</Vide>;
  if (existante.data) {
    const e = existante.data;
    return (
      <>
        <p className="es-big">{e.moyenne.toFixed(2)} <span className="es-muted">/ 20</span></p>
        <p className="es-muted">Évaluée le {fmtDate(e.dateEvaluation)} · une seule évaluation par stage</p>
        <dl className="co-dl">{e.notes.map((n) => <div key={n.critereId}><dt>{n.critere}</dt><dd>{n.note} / 20</dd></div>)}</dl>
        {e.appreciation && <p className="es-comment">{e.appreciation}</p>}
      </>
    );
  }
  if (lectureSeule) return <Vide>Pas encore évalué par le tuteur.</Vide>;
  if (!termine) return <Vide>L'évaluation sera possible après la fin du stage, le {fmtDate(c.dateFin)}.</Vide>;
  const liste = criteres.data || [];
  return (
    <div className="es-form es-form--one">
      {liste.map((k) => (
        <Champ key={k.id} label={k.libelle}>
          <input type="number" min={0} max={20} className="es-note" value={notes[k.id] ?? ""} onChange={(e) => setNotes({ ...notes, [k.id]: e.target.value })} />
        </Champ>
      ))}
      <Champ label="Appréciation"><textarea rows={3} value={appreciation} onChange={(e) => setAppreciation(e.target.value)} /></Champ>
      <div>
        <Bouton
          variante="primary"
          icone="check"
          onClick={async () => {
            const corps = { appreciation, notes: liste.map((k) => ({ critereId: k.id, note: Number(notes[k.id]) })) };
            if (liste.some((k) => notes[k.id] === undefined || notes[k.id] === "")) return action(() => Promise.reject(new Error("Notez tous les critères de 0 à 20.")));
            if (await action(() => api.post(`/api/suivi/conventions/${c.id}/evaluation`, corps), "Évaluation enregistrée.")) (existante.recharger(), onEvaluee?.());
          }}
        >
          Enregistrer l'évaluation
        </Bouton>
      </div>
    </div>
  );
}
