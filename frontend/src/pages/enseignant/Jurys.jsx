// F6.5 : chaque membre du jury saisit sa note sur 20 (RG41) ; verrouillée après le PV (RG43).
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { CarteSoutenance } from "../etudiant/Suivi";
import { RappelSignature } from "../espace/Signatures";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { ParEtapes, Bouton, Carte, Chargement, EnTete, Filtres, Statut, fmtNote, useApi, useToast } from "../espace/ui";
import { libelle } from "../espace/libelles";
import { PastillePlagiat } from "../espace/Plagiat";

const ONGLETS = [{ id: "ALL", label: "Toutes" }, { id: "ANOTER", label: "À noter" }, { id: "AVENIR", label: "À venir" }, { id: "NOTEE", label: "Notées" }, { id: "PV", label: "PV validé" }];
const etatSoutenance = (s, membre) => (s.pvValide ? "PV" : new Date(s.dateHeure) > new Date() ? "AVENIR" : membre?.note == null ? "ANOTER" : "NOTEE");

export default function Jurys() {
  const { moi } = useOutletContext();
  const etat = useApi("/api/soutenances");
  const [notes, setNotes] = useState({});
  const [onglet, setOnglet] = useState("ALL");
  const { action, montrer, element } = useToast();
  const toutes = etat.data || [];
  const maNote = (s) => s.jury.find((m) => m.enseignantId === moi?.id);
  const f = useFiltrage(toutes.filter((s) => onglet === "ALL" || etatSoutenance(s, maNote(s)) === onglet), {
    texte: (s) => [s.etudiant, s.sujet, s.entreprise].join(" "),
    champs: [
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (s) => s.filiere },
      { id: "role", label: "Mon rôle", valeur: (s) => maNote(s)?.role, libelle: (v) => libelle(v) },
      { id: "salle", label: "Salle", tous: "Toutes", valeur: (s) => s.salle },
      { id: "date", label: "Date", type: "periode", valeur: (s) => s.dateHeure },
    ],
    tris: [{ id: "recent", label: "Plus récentes", compare: parDate((s) => s.dateHeure, -1) }, { id: "date", label: "Plus anciennes", compare: parDate((s) => s.dateHeure) }, { id: "nom", label: "Étudiant de A à Z", compare: parTexte((s) => s.etudiant) }],
  });
  return (
    <>
      <EnTete titre="Soutenances et notes" sous="Vous voyez votre note et la moyenne du jury, pas les notes des autres membres." />
      <RappelSignature document="les procès-verbaux" />
      <BarreFiltres {...f.barre} placeholder="Étudiant ou sujet…">
        <Filtres options={ONGLETS} valeur={onglet} onChange={setOnglet} compte={(k) => toutes.filter((s) => k === "ALL" || etatSoutenance(s, maNote(s)) === k).length} />
      </BarreFiltres>
      <Chargement etat={etat}>
        {() =>
          !f.lignes.length ? (
            <Carte><p className="co-empty co-empty--big">{toutes.length ? "Aucune soutenance dans cette vue." : "Vous ne faites partie d'aucun jury."}</p></Carte>
          ) : (
            <ParEtapes lignes={f.lignes} parPage={9}>{(affichees) => <div className="es-cards">
              {affichees.map((s) => {
                const moiJury = maNote(s);
                const commencee = new Date(s.dateHeure) <= new Date();
                return (
                  <Carte key={s.id} titre={s.etudiant} extra={<Statut s={s.pvValide ? "VALIDEE" : commencee ? "EN_ATTENTE" : "BROUILLON"} label={s.pvValide ? "PV validé" : commencee ? "Notes en cours" : "À venir"} />}>
                    <p className="es-muted">{s.sujet} · {s.entreprise}</p>
                    <CarteSoutenance s={s} montrer={montrer} />
                    <div className="es-inline" style={{ marginTop: "0.6rem" }}><PastillePlagiat conventionId={s.conventionId} etudiant={s.etudiant} /></div>
                    {moiJury && (
                      <div className="es-section">
                        <h4>Ma note <span className="es-tag">Filière {s.filiere}</span> <span className="es-muted">{libelle(moiJury.role)}</span></h4>
                        {s.pvValide ? (
                          <p className="es-muted">{fmtNote(moiJury.note)} / 20 · verrouillée</p>
                        ) : (
                          <div className="es-inline">
                            <input className="es-input es-note" type="number" aria-label={`Note de ${s.etudiant} sur 20`} min={0} max={20} step={0.25} disabled={!commencee} placeholder={moiJury.note ?? "—"} value={notes[s.id] ?? ""} onChange={(e) => setNotes({ ...notes, [s.id]: e.target.value })} />
                            <Bouton
                              variante="primary"
                              disabled={!commencee || notes[s.id] === undefined || notes[s.id] === ""}
                              onClick={async () => (await action(() => api.post(`/api/soutenances/${s.id}/note`, { note: Number(notes[s.id]) }), "Note enregistrée.")) && (setNotes({ ...notes, [s.id]: "" }), etat.recharger())}
                            >
                              {moiJury.note != null ? "Modifier" : "Enregistrer"}
                            </Bouton>
                            {!commencee && <small className="es-muted">Disponible le jour de la soutenance.</small>}
                          </div>
                        )}
                      </div>
                    )}
                  </Carte>
                );
              })}
            </div>}</ParEtapes>
          )
        }
      </Chargement>
      {element}
    </>
  );
}
