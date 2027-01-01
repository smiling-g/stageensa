// F5.1 : encadrants des stages (RG31, RG32). Le premier est choisi à la validation de la convention ; ici, on le remplace.
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { ChoixEnseignant } from "../espace/ChoixEnseignant";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { ParEtapes, Bouton, Carte, Chargement, EnTete, Fenetre, Filtres, Recherche, Statut, TYPES_OFFRE, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

const ONGLETS = [{ id: "ALL", label: "Tous" }, { id: "AVEC", label: "Avec encadrant" }, { id: "SANS", label: "Sans encadrant" }];
const garde = (k, s) => k === "ALL" || (k === "SANS" ? !s.enseignantId : !!s.enseignantId);

export default function Encadrement() {
  const { lectureSeule, rafraichir, anneeId, annee, moi } = useOutletContext();
  const general = !moi?.filiere; // le coordinateur général consulte, chaque filière décide
  const suffixe = anneeId ? `?anneeId=${anneeId}` : "";
  const stages = useApi(`/api/suivi/encadrement${suffixe}`);
  const charges = useApi(`/api/suivi/charge-enseignants${suffixe}`);
  const [onglet, setOnglet] = useState("ALL");
  const [stage, setStage] = useState(null);
  const [q, setQ] = useState("");
  const { action, element } = useToast();
  const tous = stages.data || [];
  const ens = charges.data || [];
  const f = useFiltrage(tous.filter((s) => garde(onglet, s)), {
    texte: (s) => [s.etudiant, s.entreprise, s.enseignant, s.numero, s.sujet].join(" "),
    champs: [
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (s) => s.filiere },
      { id: "type", label: "Type de stage", valeur: (s) => s.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "statut", label: "Convention", tous: "Toutes", valeur: (s) => s.statut, libelle: (v) => ({ VALIDEE: "Validée", SIGNEE: "Signée" })[v] || v },
      { id: "enseignant", label: "Encadrant", valeur: (s) => s.enseignant },
      { id: "debut", label: "Début du stage", type: "periode", valeur: (s) => s.dateDebut },
    ],
    tris: [{ id: "nom", label: "Étudiant de A à Z", compare: parTexte((s) => s.etudiant) }, { id: "debut", label: "Début le plus proche", compare: parDate((s) => s.dateDebut) }, { id: "ens", label: "Par encadrant", compare: parTexte((s) => s.enseignant) }],
  });
  const charge = ens.filter((e) => e.nomComplet.toLowerCase().includes(q.trim().toLowerCase()))
    .sort((a, b) => b.etudiantsEncadres - a.etudiantsEncadres || a.nomComplet.localeCompare(b.nomComplet, "fr"));
  return (
    <>
      <EnTete titre="Encadrement pédagogique" sous={moi && general ? "Vous consultez toutes les filières. Chaque coordinateur de filière choisit les encadrants de ses étudiants." : "L'encadrant est choisi à la validation de la convention. Vous pouvez le remplacer ici."} />
      <BarreFiltres {...f.barre} placeholder="Étudiant, encadrant…">
        <Filtres options={ONGLETS} valeur={onglet} onChange={setOnglet} compte={(k) => tous.filter((s) => garde(k, s)).length} />
      </BarreFiltres>
      <div className="es-grid3 es-grid--2-1">
        <Carte className="co-tablecard">
          <Chargement etat={stages}>
            {() => (
              <Tableau
                colonnes={[
                  { label: "Étudiant", cell: (s) => <><strong>{s.etudiant}</strong><small>{s.filiere} · {s.entreprise}</small></> },
                  { label: "Stage", cell: (s) => <><TypeOffre t={s.type} /><small>début {fmtDate(s.dateDebut)}</small></> },
                  { label: "Convention", cell: (s) => <Statut s={s.statut} /> },
                  { label: "Encadrant", cell: (s) => (
                    <div className="es-inline">
                      {s.enseignant ? <strong>{s.enseignant}</strong> : <em>aucun</em>}
                      {!lectureSeule && !general && <Bouton variante={s.enseignantId ? "ghost" : "primary"} onClick={() => setStage(s)}>{s.enseignantId ? "Changer" : "Choisir"}</Bouton>}
                    </div>
                  ) },
                ]}
                lignes={f.lignes.map((s) => ({ ...s, id: s.conventionId }))}
                vide="Aucun stage dans cette vue."
              />
            )}
          </Chargement>
        </Carte>
        <Carte titre="Charge des enseignants" extra={<small>{annee?.libelle}</small>}>
          <Recherche valeur={q} onChange={setQ} placeholder="Nom…" />
          <ParEtapes lignes={charge}>{(affichees) => <ul className="co-list">
            {affichees.map((e) => (
              <li key={e.id}>
                <span className={`co-list__icon ${e.etudiantsEncadres >= e.maximum ? "rapport" : "convention"}`}>{e.etudiantsEncadres}</span>
                <div><p>{e.nomComplet}</p><small>{e.etudiantsEncadres} / {e.maximum} étudiants<br />{e.email}</small></div>
              </li>
            ))}
          </ul>}</ParEtapes>
        </Carte>
      </div>
      {stage && (
        <FormEncadrant stage={stage} enseignants={ens} onFermer={() => setStage(null)}
          onValider={async (enseignantId) => (await action(() => api.post("/api/suivi/affectations", { conventionId: stage.conventionId, enseignantId }), "Encadrant enregistré : l'étudiant et les enseignants sont prévenus."))
            && (setStage(null), stages.recharger(), charges.recharger(), rafraichir())} />
      )}
      {element}
    </>
  );
}

function FormEncadrant({ stage, enseignants, onFermer, onValider }) {
  const [id, setId] = useState(stage.enseignantId || null);
  return (
    <Fenetre titre={`Encadrant de ${stage.etudiant}`} onFermer={onFermer}
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" icone="check" disabled={!id || id === stage.enseignantId} onClick={() => onValider(id)}>Enregistrer</Bouton></>}>
      {stage.enseignantId && (
        <p className="es-alert">{stage.statut === "SIGNEE" ? "Convention déjà signée : le changement sera écrit dans un avenant." : "La convention sera mise à jour : l'étudiant devra faire signer la nouvelle version."}</p>
      )}
      <ChoixEnseignant enseignants={enseignants} valeur={id} onChange={setId} />
    </Fenetre>
  );
}
