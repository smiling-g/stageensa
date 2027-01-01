// F5.3, F5.4 : le tuteur commente les rapports (RG35) et évalue le stagiaire en fin de stage (RG36).
import { useState } from "react";
import { api } from "../../services/api";
import { Rapports } from "../etudiant/Suivi";
import { confirmer } from "../espace/confirmer";
import { RappelSignature } from "../espace/Signatures";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { Bouton, Champ, Chargement, EnTete, Fiche, Filtres, Maitre, TYPES_OFFRE, Tableau, VersionsPdf, Vide, fmtDate, fmtNote, useApi, useToast } from "../espace/ui";

const aujourdhui = () => new Date().toISOString().slice(0, 10);
/** État d'un stage signé, du point de vue du tuteur. */
const etatStage = (c) => (c.dateDebut > aujourdhui() ? "AVENIR" : c.dateFin >= aujourdhui() ? "ENCOURS" : !c.evaluee ? "AEVALUER" : c.attestationADelivrer ? "AATTESTER" : "EVALUE");
const ETATS = { AVENIR: ["À venir", "draft"], ENCOURS: ["En cours", "info"], AEVALUER: ["À évaluer", "wait"], AATTESTER: ["Attestation à délivrer", "wait"], EVALUE: ["Terminé", "ok"] };
const ONGLETS = [{ id: "ALL", label: "Tous" }, { id: "ENCOURS", label: "En cours" }, { id: "AEVALUER", label: "À évaluer" }, { id: "AATTESTER", label: "Attestation à délivrer" }, { id: "EVALUE", label: "Terminés" }];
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
      <EnTete titre="Suivi des stagiaires" sous="Commentez les rapports pendant le stage, puis évaluez le stagiaire et délivrez son attestation à la fin." />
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
                    <Evaluation key={c.id} c={c} action={action} montrer={montrer} onEvaluee={etat.recharger} />
                  </div>
                  <div className="es-section">
                    <h4>Attestation de fin de stage</h4>
                    <Attestation c={c} action={action} montrer={montrer} onDelivree={etat.recharger} />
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

/** Une seule attestation par stage, après l'évaluation : l'étudiant est prévenu, son coordinateur la voit directement. */
function Attestation({ c, action, montrer, onDelivree }) {
  if (c.attestation) {
    return (
      <>
        <p className="es-muted">N° {c.attestation} · visible par l'étudiant et par le coordinateur de sa filière.</p>
        <VersionsPdf titre="Attestation" chemin={`/api/conventions/${c.id}/attestation`} onErreur={(m) => montrer(m, true)} />
      </>
    );
  }
  if (!c.evaluee) return <Vide>À délivrer après la fin du stage et l'évaluation du stagiaire.</Vide>;
  if (!c.attestationADelivrer) return <Vide>Aucune attestation : l'année universitaire de ce stage est clôturée.</Vide>;
  const delivrer = async () => {
    const ok = await confirmer(`L'attestation de ${c.etudiant}, du ${fmtDate(c.dateDebut)} au ${fmtDate(c.dateFin)}, sera créée en PDF avec votre signature, votre cachet et un QR code. Elle ne pourra plus être modifiée.`,
      { titre: "Délivrer l'attestation ?", libelle: "Délivrer" });
    if (ok && (await action(() => api.post(`/api/conventions/${c.id}/attestation`), "Attestation délivrée : l'étudiant est prévenu.", true))) onDelivree();
  };
  return (
    <>
      <p className="es-muted">Créée automatiquement à partir de la convention, sans la note. L'étudiant et le coordinateur de sa filière la voient aussitôt.</p>
      <RappelSignature document="l'attestation" />
      <Bouton variante="primary" icone="check" onClick={delivrer}>Délivrer l'attestation</Bouton>
    </>
  );
}

/** L'évaluation enregistrée crée la fiche d'évaluation en PDF, pour l'étudiant et le coordinateur de sa filière. */
export function Evaluation({ c, action, montrer, lectureSeule, onEvaluee }) {
  const existante = useApi(c.evaluee ? `/api/suivi/conventions/${c.id}/evaluation` : null); // rien à demander tant que le tuteur n'a pas noté
  const criteres = useApi("/api/suivi/criteres");
  const [notes, setNotes] = useState({});
  const [appreciation, setAppreciation] = useState("");
  const termine = new Date(c.dateFin + "T00:00") < new Date();
  if (existante.charge) return <Vide>Chargement…</Vide>;
  if (existante.data) {
    const e = existante.data;
    return (
      <>
        <p className="es-big">{fmtNote(e.moyenne)} <span className="es-muted">/ 20</span></p>
        <p className="es-muted">Évaluée le {fmtDate(e.dateEvaluation)} · une seule évaluation par stage</p>
        <dl className="co-dl">{e.notes.map((n) => <div key={n.critereId}><dt>{n.critere}</dt><dd>{n.note} / 20</dd></div>)}</dl>
        {e.appreciation && <p className="es-comment">{e.appreciation}</p>}
        {!lectureSeule && <p className="es-muted">Fiche visible par l'étudiant et par le coordinateur de sa filière.</p>}
        {!lectureSeule && <RappelSignature document="la fiche d'évaluation" />}
        {!lectureSeule && <VersionsPdf titre="Fiche d'évaluation" chemin={`/api/suivi/conventions/${c.id}/fiche-evaluation`} onErreur={(m) => montrer(m, true)} />}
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
      <Champ label="Appréciation"><textarea rows={3} maxLength={2000} value={appreciation} onChange={(e) => setAppreciation(e.target.value)} /></Champ>
      <p className="es-muted">La fiche d'évaluation sera créée en PDF avec ces notes, votre signature et votre cachet. L'étudiant et le coordinateur de sa filière la recevront. L'évaluation ne pourra plus être modifiée.</p>
      <RappelSignature document="la fiche d'évaluation" />
      <div>
        <Bouton
          variante="primary"
          icone="check"
          onClick={async () => {
            const corps = { appreciation, notes: liste.map((k) => ({ critereId: k.id, note: Number(notes[k.id]) })) };
            if (liste.some((k) => notes[k.id] === undefined || notes[k.id] === "")) return action(() => Promise.reject(new Error("Notez tous les critères de 0 à 20.")));
            if (await action(() => api.post(`/api/suivi/conventions/${c.id}/evaluation`, corps), "Évaluation enregistrée : la fiche est envoyée à l'étudiant et à son coordinateur.")) (existante.recharger(), onEvaluee?.());
          }}
        >
          Enregistrer l'évaluation
        </Bouton>
      </div>
    </div>
  );
}
