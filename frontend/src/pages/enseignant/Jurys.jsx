// F6.5 : chaque membre du jury saisit sa note sur 20 (RG41) ; verrouillée après le PV (RG43).
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { CarteSoutenance } from "../etudiant/Suivi";
import { Bouton, Carte, Chargement, EnTete, Statut, useApi, useToast } from "../espace/ui";
import { libelle } from "../espace/libelles";
import { PastillePlagiat } from "../espace/Plagiat";

export default function Jurys() {
  const { moi } = useOutletContext();
  const etat = useApi("/api/soutenances");
  const [notes, setNotes] = useState({});
  const { action, montrer, element } = useToast();
  return (
    <>
      <EnTete titre="Mes jurys de soutenance" sous="La saisie est possible à partir du début de la soutenance et jusqu'à la validation du procès-verbal." />
      <Chargement etat={etat}>
        {(liste) =>
          !liste.length ? (
            <Carte><p className="co-empty co-empty--big">Vous ne faites partie d'aucun jury.</p></Carte>
          ) : (
            <div className="es-cards">
              {liste.map((s) => {
                const moiJury = s.jury.find((m) => m.enseignantId === moi?.id);
                const commencee = new Date(s.dateHeure) <= new Date();
                return (
                  <Carte key={s.id} titre={s.etudiant} extra={<Statut s={s.pvValide ? "VALIDEE" : commencee ? "EN_ATTENTE" : "BROUILLON"} label={s.pvValide ? "PV validé" : commencee ? "Notes en cours" : "À venir"} />}>
                    <p className="es-muted">{s.sujet} · {s.entreprise}</p>
                    <CarteSoutenance s={s} montrer={montrer} />
                    <div className="es-inline" style={{ marginTop: "0.6rem" }}><PastillePlagiat conventionId={s.conventionId} etudiant={s.etudiant} /></div>
                    {moiJury && (
                      <div className="es-section">
                        <h4>Ma note ({libelle(moiJury.role)})</h4>
                        {s.pvValide ? (
                          <p className="es-muted">{moiJury.note} / 20 · verrouillée</p>
                        ) : (
                          <div className="es-inline">
                            <input className="es-input es-note" type="number" min={0} max={20} step={0.25} disabled={!commencee} placeholder={moiJury.note ?? "—"} value={notes[s.id] ?? ""} onChange={(e) => setNotes({ ...notes, [s.id]: e.target.value })} />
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
            </div>
          )
        }
      </Chargement>
      {element}
    </>
  );
}
