// F5.3, F5.4 : le tuteur commente les rapports (RG35) et évalue le stagiaire en fin de stage (RG36).
import { useEffect, useState } from "react";
import { api } from "../../services/api";
import { Rapports } from "../etudiant/Suivi";
import { Bouton, Carte, Champ, Chargement, EnTete, Statut, Vide, fmtDate, useApi, useToast } from "../espace/ui";

export default function Suivi() {
  const etat = useApi("/api/conventions/mes-conventions");
  const [sel, setSel] = useState(null);
  const { action, montrer, element } = useToast();
  const stages = (etat.data || []).filter((c) => c.statut === "SIGNEE");
  useEffect(() => {
    if (!sel && stages.length) setSel(stages[0].id);
  }, [stages, sel]);
  const c = stages.find((x) => x.id === sel);
  return (
    <>
      <EnTete titre="Suivi des stagiaires" sous="Commentez les rapports d'avancement et évaluez le stagiaire après la fin du stage (grille de critères notés sur 20)." />
      <Chargement etat={etat}>
        {() =>
          !stages.length ? (
            <Carte><p className="co-empty co-empty--big">Aucun stage signé pour le moment.</p></Carte>
          ) : (
            <>
              <div className="co-toolbar">
                <select className="es-input" style={{ maxWidth: 560 }} value={sel || ""} onChange={(e) => setSel(Number(e.target.value))}>
                  {stages.map((s) => <option key={s.id} value={s.id}>{s.etudiant} · {s.offre} ({fmtDate(s.dateDebut)} → {fmtDate(s.dateFin)})</option>)}
                </select>
              </div>
              {c && (
                <div className="es-grid2">
                  <Carte titre="Rapports d'avancement" extra={<Statut s="SIGNEE" />}>
                    <Rapports key={c.id} conventionId={c.id} montrer={montrer} action={action} peutCommenter />
                  </Carte>
                  <Carte titre="Évaluation de fin de stage">
                    <Evaluation key={c.id} c={c} action={action} />
                  </Carte>
                </div>
              )}
            </>
          )
        }
      </Chargement>
      {element}
    </>
  );
}

export function Evaluation({ c, action, lectureSeule }) {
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
        <p className="es-muted">Évaluée le {fmtDate(e.dateEvaluation)} · une seule évaluation par stage (RG36)</p>
        <dl className="co-dl">{e.notes.map((n) => <div key={n.critereId}><dt>{n.critere}</dt><dd>{n.note} / 20</dd></div>)}</dl>
        {e.appreciation && <p className="es-comment">{e.appreciation}</p>}
      </>
    );
  }
  if (lectureSeule) return <Vide>Pas encore évalué par le tuteur.</Vide>;
  if (!termine) return <Vide>L'évaluation sera possible après la fin du stage, le {fmtDate(c.dateFin)} (RG36).</Vide>;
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
            if (await action(() => api.post(`/api/suivi/conventions/${c.id}/evaluation`, corps), "Évaluation enregistrée.")) existante.recharger();
          }}
        >
          Enregistrer l'évaluation
        </Bouton>
      </div>
    </div>
  );
}
