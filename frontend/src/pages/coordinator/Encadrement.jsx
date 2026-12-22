// F5.1 : affectation d'un encadrant selon la charge de chaque enseignant (RG31, RG32).
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { Bouton, Carte, Chargement, EnTete, Filtres, Statut, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

export default function Encadrement() {
  const { lectureSeule, rafraichir } = useOutletContext();
  const stages = useApi("/api/suivi/encadrement");
  const charges = useApi("/api/suivi/charge-enseignants");
  const [filtre, setFiltre] = useState("SANS");
  const [choix, setChoix] = useState({});
  const { action, element } = useToast();
  const liste = (stages.data || []).filter((s) => filtre === "ALL" || (filtre === "SANS" ? !s.enseignantId : !!s.enseignantId));
  const ens = charges.data || [];
  return (
    <>
      <EnTete titre="Encadrement pédagogique" sous="Chaque stage signé a exactement un encadrant (RG31) ; un enseignant encadre au plus 8 étudiants par année universitaire, tous niveaux et filières confondus (RG32)." />
      <div className="es-grid3" style={{ gridTemplateColumns: "2fr 1fr" }}>
        <div>
          <div className="co-toolbar">
            <Filtres options={[{ id: "SANS", label: "Sans encadrant" }, { id: "AVEC", label: "Avec encadrant" }, { id: "ALL", label: "Tous" }]} valeur={filtre} onChange={setFiltre}
              compte={(f) => (stages.data || []).filter((s) => f === "ALL" || (f === "SANS" ? !s.enseignantId : !!s.enseignantId)).length} />
          </div>
          <Carte className="co-tablecard">
            <Chargement etat={stages}>
              {() => (
                <Tableau
                  colonnes={[
                    { label: "Étudiant", cell: (s) => <><strong>{s.etudiant}</strong><small>{s.filiere} · {s.entreprise}</small></> },
                    { label: "Stage", cell: (s) => <><TypeOffre t={s.type} /><small>début {fmtDate(s.dateDebut)}</small></> },
                    { label: "Convention", cell: (s) => <Statut s={s.statut} /> },
                    {
                      label: "Encadrant",
                      cell: (s) =>
                        s.enseignantId ? <strong>{s.enseignant}</strong> : lectureSeule ? "—" : (
                          <div className="es-inline">
                            <select className="es-input" style={{ width: 190 }} value={choix[s.conventionId] || ""} onChange={(e) => setChoix({ ...choix, [s.conventionId]: e.target.value })}>
                              <option value="">Choisir…</option>
                              {ens.map((e) => <option key={e.id} value={e.id} disabled={e.etudiantsEncadres >= e.maximum}>{e.nomComplet} ({e.etudiantsEncadres}/{e.maximum})</option>)}
                            </select>
                            <Bouton variante="primary" disabled={!choix[s.conventionId]}
                              onClick={async () => (await action(() => api.post("/api/suivi/affectations", { conventionId: s.conventionId, enseignantId: Number(choix[s.conventionId]) }), "Encadrant affecté : l'enseignant et l'étudiant sont notifiés.")) && (stages.recharger(), charges.recharger(), rafraichir())}>
                              Affecter
                            </Bouton>
                          </div>
                        ),
                    },
                  ]}
                  lignes={liste.map((s) => ({ ...s, id: s.conventionId }))}
                  vide={filtre === "SANS" ? "Tous les stages validés ont un encadrant." : "Aucun stage."}
                />
              )}
            </Chargement>
          </Carte>
        </div>
        <Carte titre="Charge des enseignants" extra={<small>année en cours</small>}>
          <ul className="co-list">
            {ens.map((e) => (
              <li key={e.id}>
                <span className={`co-list__icon ${e.etudiantsEncadres >= e.maximum ? "rapport" : "convention"}`}>{e.etudiantsEncadres}</span>
                <div><p>{e.nomComplet}</p><small>{e.etudiantsEncadres} / {e.maximum} étudiants · {e.email}</small></div>
              </li>
            ))}
          </ul>
        </Carte>
      </div>
      {element}
    </>
  );
}
