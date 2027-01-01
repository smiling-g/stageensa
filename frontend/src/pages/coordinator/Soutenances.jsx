// F6.2 à F6.5 : jury de 3 enseignants dont l'encadrant (RG39), conflits de salle et de jury sur 45 min (RG40),
// procès-verbal et verrouillage des notes (RG43).
import { useState } from "react";
import { useOutletContext, useSearchParams } from "react-router-dom";
import { api } from "../../services/api";
import { CarteSoutenance } from "../etudiant/Suivi";
import { ChoixEnseignant } from "../espace/ChoixEnseignant";
import { RappelSignature } from "../espace/Signatures";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { ParEtapes, Bouton, Carte, Champ, Chargement, EnTete, Fenetre, Filtres, Motif, Statut, Tableau, fmtDate, fmtNote, useApi, useToast } from "../espace/ui";
import { PastillePlagiat } from "../espace/Plagiat";

const ONGLETS = [{ id: "ALL", label: "Toutes" }, { id: "AVENIR", label: "À venir" }, { id: "NOTES", label: "Notes en attente" }, { id: "PV", label: "PV à valider" }, { id: "VALIDE", label: "PV validé" }];
const LIBELLES = { AVENIR: "À venir", NOTES: "Notes en attente", PV: "PV à valider", VALIDE: "PV validé" };
const etatSoutenance = (s) => (s.pvValide ? "VALIDE" : s.jury.every((m) => m.note != null) ? "PV" : new Date(s.dateHeure) > new Date() ? "AVENIR" : "NOTES");

export default function Soutenances() {
  const { lectureSeule, rafraichir, anneeId, moi } = useOutletContext();
  const general = !moi?.filiere; // le coordinateur général consulte, chaque filière décide
  const suffixe = anneeId ? `?anneeId=${anneeId}` : "";
  const soutenances = useApi(`/api/soutenances${suffixe}`);
  const stages = useApi(`/api/suivi/encadrement${suffixe}`);
  // Onglet demandé par une case du tableau de bord (?onglet=PV), sinon toutes
  const demande = useSearchParams()[0].get("onglet");
  const [onglet, setOnglet] = useState(ONGLETS.some((x) => x.id === demande) ? demande : "ALL");
  const [planif, setPlanif] = useState(null);
  const [salle, setSalle] = useState(false);
  const [deverrou, setDeverrou] = useState(null);
  const { action, montrer, element } = useToast();
  const planifiees = new Set((soutenances.data || []).map((s) => s.conventionId));
  // RG38 : PFE signé, stage terminé ou rapport final déposé, pas encore de soutenance
  const aujourdhui = new Date().toISOString().slice(0, 10);
  const aPlanifier = (stages.data || []).filter((s) => s.type === "PFE" && s.statut === "SIGNEE" && !planifiees.has(s.conventionId) && (s.dateFin <= aujourdhui || s.rapportFinalDepose))
    .sort((a, b) => !!blocage(a) - !!blocage(b)); // ceux qu'on peut planifier d'abord
  const recharger = () => (soutenances.recharger(), rafraichir());
  const toutes = soutenances.data || [];
  const f = useFiltrage(toutes.filter((s) => onglet === "ALL" || etatSoutenance(s) === onglet), {
    texte: (s) => [s.etudiant, s.sujet, s.entreprise, ...s.jury.map((m) => m.enseignant)].join(" "),
    champs: [
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (s) => s.filiere },
      { id: "salle", label: "Salle", tous: "Toutes", valeur: (s) => s.salle },
      { id: "jury", label: "Membre du jury", valeur: (s) => s.jury.map((m) => m.enseignant) },
      { id: "date", label: "Date", type: "periode", valeur: (s) => s.dateHeure },
    ],
    tris: [{ id: "recent", label: "Plus récentes", compare: parDate((s) => s.dateHeure, -1) }, { id: "date", label: "Plus anciennes", compare: parDate((s) => s.dateHeure) }, { id: "nom", label: "Étudiant de A à Z", compare: parTexte((s) => s.etudiant) }],
  });

  return (
    <>
      <EnTete titre="Soutenances" sous={moi && general ? "Vous consultez toutes les filières. Chaque coordinateur de filière planifie les soutenances de ses étudiants." : "Seuls les PFE sont soutenus, après la fin du stage."}>
        {!lectureSeule && <Bouton onClick={() => setSalle(true)}>Ajouter une salle</Bouton>}
      </EnTete>
      {!lectureSeule && <RappelSignature document="les procès-verbaux" />}
      {!lectureSeule && <Carte titre="PFE à planifier" extra={<span className="co-count">{aPlanifier.length}</span>}>
        <Tableau
          colonnes={[
            { label: "Étudiant", cell: (s) => <><strong>{s.etudiant}</strong><small>{s.filiere} · {s.entreprise}</small></> },
            { label: "Sujet", cell: (s) => <span className="co-clamp">{s.sujet}</span> },
            { label: "Fin du stage", cell: (s) => <>{fmtDate(s.dateFin)}<small>{s.rapportFinalDepose ? "rapport final déposé" : "rapport final manquant"}</small></> },
            { label: "Anti-plagiat", cell: (s) => (s.rapportFinalDepose ? <PastillePlagiat conventionId={s.conventionId} etudiant={s.etudiant} /> : <small>—</small>) },
            { label: "Encadrant", cell: (s) => s.enseignant || <em>à affecter</em> },
            { label: "", cell: (s) => !general && (
              <div className="so-planifier">
                <Bouton variante="primary" icone="calendar" disabled={!!blocage(s)} title={blocage(s) || undefined} onClick={() => setPlanif(s)}>Planifier</Bouton>
                {blocage(s) && <small>{blocage(s)}</small>}
              </div>
            ) },
          ]}
          lignes={aPlanifier.map((s) => ({ ...s, id: s.conventionId }))}
          vide="Aucun PFE signé en attente de soutenance."
        />
      </Carte>}
      <BarreFiltres {...f.barre} placeholder="Étudiant, sujet, jury…">
        <Filtres options={ONGLETS} valeur={onglet} onChange={setOnglet} compte={(k) => toutes.filter((s) => k === "ALL" || etatSoutenance(s) === k).length} />
      </BarreFiltres>
      <div className="es-section">
        <Chargement etat={soutenances}>
          {() =>
            !f.lignes.length ? <Carte><p className="co-empty co-empty--big">{toutes.length ? "Aucune soutenance dans cette vue." : "Aucune soutenance planifiée."}</p></Carte> : (
              <ParEtapes lignes={f.lignes} parPage={9}>{(affichees) => <div className="es-cards">
                {affichees.map((s) => {
                  const manque = [s.jury.some((m) => m.note == null) && "les 3 notes du jury", !s.stageEvalue && "l'évaluation du tuteur"].filter(Boolean);
                  return (
                    <Carte key={s.id} titre={s.etudiant} extra={<Statut s={s.pvValide ? "VALIDEE" : "EN_ATTENTE"} label={LIBELLES[etatSoutenance(s)]} />}>
                      <p className="es-muted">{s.sujet} · {s.entreprise} · {s.filiere}</p>
                      <CarteSoutenance s={s} montrer={montrer} />
                      <div className="es-muted">Notes : {s.jury.map((m) => `${m.enseignant} ${fmtNote(m.note)}`).join(" · ")}</div>
                      <div className="es-inline" style={{ marginTop: "0.6rem" }}><PastillePlagiat conventionId={s.conventionId} etudiant={s.etudiant} /></div>
                      {!lectureSeule && !general && (
                        <div className="es-actions">
                          {!s.pvValide && <Bouton variante="primary" icone="check" disabled={manque.length > 0}
                            onClick={async () => (await action(() => api.post(`/api/soutenances/${s.id}/pv/valider`), "PV validé : notes verrouillées, note finale calculée.", true)) && recharger()}>Valider le PV</Bouton>}
                          {!s.pvValide && manque.length > 0 && <small className="es-muted">Il manque {manque.join(" et ")}.</small>}
                          {s.pvValide && <Bouton onClick={() => setDeverrou(s)}>Déverrouiller les notes</Bouton>}
                        </div>
                      )}
                    </Carte>
                  );
                })}
              </div>}</ParEtapes>
            )
          }
        </Chargement>
      </div>
      {planif && <FormPlanifier stage={planif} onFermer={() => setPlanif(null)} onValider={async (corps) => (await action(() => api.post("/api/soutenances", corps), "Soutenance planifiée : l'étudiant et le jury sont notifiés.")) && (setPlanif(null), recharger())} />}
      {salle && <FormSalle onFermer={() => setSalle(false)} onValider={async (corps) => (await action(() => api.post("/api/soutenances/salles", corps), "Salle ajoutée.")) && setSalle(false)} />}
      {deverrou && (
        <Fenetre titre={`Déverrouiller les notes de ${deverrou.etudiant}`} onFermer={() => setDeverrou(null)}>
          <p className="es-alert">Toute modification après le PV nécessite une demande motivée. Le motif est historisé.</p>
          <Motif libelle="Motif de la demande" bouton="Déverrouiller" onAnnuler={() => setDeverrou(null)}
            onValider={async (motif) => (await action(() => api.post(`/api/soutenances/${deverrou.id}/pv/deverrouiller`, { motif }), "Notes déverrouillées.")) && (setDeverrou(null), recharger())} />
        </Fenetre>
      )}
      {element}
    </>
  );
}

/** Ce qui empêche déjà de planifier : annoncé dans la liste, avant de remplir le formulaire (RG38, RG39). */
function blocage(s) {
  if (!s.rapportFinalDepose) return "Impossible : l'étudiant n'a pas déposé son rapport final.";
  if (!s.enseignantId) return "Impossible : affectez d'abord un encadrant.";
  return "";
}

function FormPlanifier({ stage, onFermer, onValider }) {
  const salles = useApi("/api/referentiel/salles");
  const ens = useApi("/api/suivi/charge-enseignants");
  const [f, setF] = useState({ dateHeure: "", salleId: "", presidentId: "", examinateurId: "" });
  const autres = (ens.data || []).filter((e) => e.id !== stage.enseignantId);
  const erreurDate = !f.dateHeure ? "" : f.dateHeure.slice(0, 10) <= stage.dateFin ? `Choisissez une date après la fin du stage (${fmtDate(stage.dateFin)}).`
    : new Date(f.dateHeure) <= new Date() ? "Choisissez une date à venir." : "";
  const complet = f.dateHeure && !erreurDate && f.salleId && f.presidentId && f.examinateurId;
  return (
    <Fenetre titre={`Planifier la soutenance de ${stage.etudiant}`} onFermer={onFermer} large
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" disabled={!complet} title={complet ? undefined : "Choisissez la date, la salle, le président et l'examinateur"} onClick={() => onValider({ conventionId: stage.conventionId, dateHeure: f.dateHeure ? f.dateHeure + ":00" : null, salleId: Number(f.salleId) || null, presidentId: Number(f.presidentId) || null, examinateurId: Number(f.examinateurId) || null })}>Planifier</Bouton></>}>
      <p className="es-muted">La durée du créneau est fixée dans les paramètres : la salle et le jury doivent être libres.</p>
      <div className="es-form">
        <Champ label="Date et heure" aide={`Après la fin du stage (${fmtDate(stage.dateFin)}).`} erreur={erreurDate} large><input type="datetime-local" value={f.dateHeure} onChange={(e) => setF({ ...f, dateHeure: e.target.value })} /></Champ>
        <Champ label="Salle" large><select value={f.salleId} onChange={(e) => setF({ ...f, salleId: e.target.value })}><option value="">Choisir…</option>{(salles.data || []).map((s) => <option key={s.id} value={s.id}>{s.nom} ({s.capacite} places)</option>)}</select></Champ>
        <Champ label="Encadrant (membre de droit du jury)" large><input disabled value={stage.enseignant || "Aucun encadrant : affectez-en un d'abord"} /></Champ>
        <div className="es-field"><span className="es-field__label">Président</span><ChoixEnseignant charge={false} enseignants={autres} exclus={[f.examinateurId]} valeur={f.presidentId} onChange={(id) => setF({ ...f, presidentId: id })} /></div>
        <div className="es-field"><span className="es-field__label">Examinateur</span><ChoixEnseignant charge={false} enseignants={autres} exclus={[f.presidentId]} valeur={f.examinateurId} onChange={(id) => setF({ ...f, examinateurId: id })} /></div>
      </div>
    </Fenetre>
  );
}

function FormSalle({ onFermer, onValider }) {
  const [f, setF] = useState({ nom: "", capacite: 30 });
  return (
    <Fenetre titre="Nouvelle salle" onFermer={onFermer} pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" onClick={() => onValider({ ...f, capacite: Number(f.capacite) })}>Ajouter</Bouton></>}>
      <div className="es-form">
        <Champ label="Nom"><input value={f.nom} onChange={(e) => setF({ ...f, nom: e.target.value })} /></Champ>
        <Champ label="Capacité"><input type="number" min={1} value={f.capacite} onChange={(e) => setF({ ...f, capacite: e.target.value })} /></Champ>
      </div>
    </Fenetre>
  );
}
