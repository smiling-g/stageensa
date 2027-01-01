// F3.4 : traitement des candidatures (RG18 à RG21).
import { useState } from "react";
import { api } from "../../services/api";
import { confirmer } from "../espace/confirmer";
import { BarreFiltres, parTexte, useFiltrage } from "../espace/Filtrage";
import { Bouton, BoutonPdf, Champ, Chargement, Compatibilite, EnTete, Fenetre, Fiche, Filtres, Maitre, Motif, Statut, TYPES_OFFRE, Tableau, fmtDate, fmtDateHeure, useApi, useToast } from "../espace/ui";
import { anneeCycle } from "../espace/libelles";

const FILTRES = [{ id: "ATRAITER", label: "À traiter" }, { id: "ACCEPTEE", label: "Acceptées" }, { id: "FINIES", label: "Terminées" }, { id: "ALL", label: "Toutes" }];
const ACTIVES = ["SOUMISE", "EN_EXAMEN", "ENTRETIEN"];
const garde = (f, x) => f === "ALL" || (f === "ATRAITER" ? ACTIVES.includes(x.statut) : f === "ACCEPTEE" ? x.statut === "ACCEPTEE" : !ACTIVES.includes(x.statut) && x.statut !== "ACCEPTEE");
const LIBELLES = { SOUMISE: "Soumise", EN_EXAMEN: "En examen", ENTRETIEN: "Entretien", ACCEPTEE: "Acceptée, pas confirmée", CONFIRMEE: "Confirmée", REFUSEE: "Refusée", RETIREE: "Retirée", ANNULEE: "Annulée", EXPIREE: "Expirée" };

export default function Candidatures() {
  const etat = useApi("/api/candidatures/recues");
  const [onglet, setOnglet] = useState("ATRAITER");
  const [sel, setSel] = useState(null);
  const [refus, setRefus] = useState(false);
  const [entretien, setEntretien] = useState(false);
  const { action, montrer, element } = useToast();
  const cands = etat.data || [];
  const c = cands.find((x) => x.id === sel);
  const f = useFiltrage(cands.filter((x) => garde(onglet, x)), {
    texte: (x) => [x.etudiant.nomComplet, x.etudiant.email, x.etudiant.numeroEtudiant, x.offre.titre].join(" "),
    champs: [
      { id: "offre", label: "Offre", tous: "Toutes", valeur: (x) => x.offre.id, libelle: (id) => cands.find((x) => x.offre.id === id)?.offre.titre },
      { id: "statut", label: "Statut", valeur: (x) => (x.confirmee ? "CONFIRMEE" : x.statut), libelle: (v) => LIBELLES[v] },
      { id: "type", label: "Type de stage", valeur: (x) => x.offre.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (x) => x.etudiant.filiere },
      { id: "compat", label: "Compatibilité", tous: "Toutes", type: "min", valeur: (x) => x.compatibilite, options: [["25", "25 % et plus"], ["50", "50 % et plus"], ["75", "75 % et plus"], ["100", "100 %"]] },
      { id: "annee", label: "Année universitaire", tous: "Toutes", valeur: (x) => x.offre.anneeUniversitaire },
    ],
    tris: [
      { id: "compat", label: "Plus compatibles", compare: (a, b) => (b.compatibilite ?? -1) - (a.compatibilite ?? -1) || a.dateCandidature.localeCompare(b.dateCandidature) },
      { id: "recent", label: "Plus récentes", compare: (a, b) => b.dateCandidature.localeCompare(a.dateCandidature) },
      { id: "ancien", label: "Plus anciennes", compare: (a, b) => a.dateCandidature.localeCompare(b.dateCandidature) },
      { id: "nom", label: "Nom de A à Z", compare: parTexte((x) => x.etudiant.nomComplet) },
    ],
  });
  const faire = async (fn, msg) => {
    if (await action(fn, msg)) (etat.recharger(), setRefus(false), setEntretien(false));
  };

  // RG18 adaptée : l'entretien est facultatif. Sans entretien, on confirme, car une acceptation ne s'annule pas
  const accepter = async (x) => {
    if (x.statut === "EN_EXAMEN" && !(await confirmer(`La candidature de ${x.etudiant.nomComplet} sera acceptée sur la base du CV et de la lettre de motivation. L'étudiant est prévenu tout de suite.`,
      { titre: "Accepter sans entretien ?", libelle: "Accepter" }))) return;
    await faire(() => api.post(`/api/candidatures/${x.id}/accepter`), "Candidature acceptée : l'étudiant a 7 jours pour confirmer.");
  };

  return (
    <>
      <EnTete titre="Candidatures reçues" sous="L'entretien est facultatif. Un refus exige un motif, visible de l'étudiant." />
      <BarreFiltres {...f.barre} placeholder="Étudiant ou offre…">
        <Filtres options={FILTRES} valeur={onglet} onChange={setOnglet} compte={(k) => cands.filter((x) => garde(k, x)).length} />
      </BarreFiltres>
      <Chargement etat={etat}>
        {() => (
          <Maitre
            ouvert={!!c}
            onFermer={() => setSel(null)}
            icone="users"
            tableau={
              <Tableau
                colonnes={[
                  { label: "Étudiant", cell: (x) => <><strong>{x.etudiant.nomComplet}</strong><small>{x.etudiant.filiere} · {anneeCycle(x.etudiant.anneeEtude)}</small></> },
                  { label: "Offre", cell: (x) => <><span className="co-clamp">{x.offre.titre}</span><small>reçue le {fmtDate(x.dateCandidature)}</small></> },
                  { label: "Compatibilité", cell: (x) => (x.compatibilite == null ? <small>—</small> : <Compatibilite taux={x.compatibilite} detail="Part des compétences de l'offre présentes dans le profil de l'étudiant (indicatif)" />) },
                  { label: "Statut", cell: (x) => <Statut s={x.confirmee ? "CONFIRMEE" : x.statut} /> },
                ]}
                lignes={f.lignes}
                selection={sel}
                onSelect={(x) => (setSel(x.id), setRefus(false))}
                vide="Aucune candidature dans cette vue."
              />
            }
            detail={
              c && (
                <Fiche
                  statut={<Statut s={c.confirmee ? "CONFIRMEE" : c.statut} />}
                  titre={c.etudiant.nomComplet}
                  onFermer={() => setSel(null)}
                  lignes={[["Offre", c.offre.titre], ["E-mail", c.etudiant.email], ["Numéro", c.etudiant.numeroEtudiant], ["Filière", `${c.etudiant.filiere}, ${anneeCycle(c.etudiant.anneeEtude).toLowerCase()}`],
                    ["Message", c.message], c.motifRefus && ["Motif du refus", c.motifRefus]]}
                >
                  <div className="es-actions">
                    {c.pieces.map((p) => (
                      <BoutonPdf key={p.id} chemin={`/api/candidatures/${c.id}/pieces/${p.id}`} onErreur={(m) => montrer(m, true)}>
                        {p.type === "CV" ? "CV" : "Lettre de motivation"}
                      </BoutonPdf>
                    ))}
                  </div>
                  {c.entretiens.length > 0 && (
                    <div className="co-history"><h4>Entretiens</h4><ul>{c.entretiens.map((e) => <li key={e.id}><strong>{fmtDateHeure(e.dateHeure)}</strong> · {e.lieu || e.lienVisio}</li>)}</ul></div>
                  )}
                  <footer className="co-actions">
                    {refus ? (
                      <Motif onValider={(motif) => faire(() => api.post(`/api/candidatures/${c.id}/refuser`, { motif }), "Candidature refusée : l'étudiant voit le motif.")} onAnnuler={() => setRefus(false)} />
                    ) : (
                      <div className="co-actions__row">
                        {c.statut === "SOUMISE" && <Bouton variante="primary" onClick={() => faire(() => api.post(`/api/candidatures/${c.id}/examiner`), "Candidature mise en examen.")}>Mettre en examen</Bouton>}
                        {(c.statut === "EN_EXAMEN" || c.statut === "ENTRETIEN") && <Bouton variante="primary" icone="calendar" onClick={() => setEntretien(true)}>Planifier un entretien</Bouton>}
                        {(c.statut === "EN_EXAMEN" || c.statut === "ENTRETIEN") && <Bouton variante="primary" icone="check" onClick={() => accepter(c)}>Accepter</Bouton>}
                        {(c.statut === "EN_EXAMEN" || c.statut === "ENTRETIEN") && <Bouton variante="danger" onClick={() => setRefus(true)}>Refuser</Bouton>}
                      </div>
                    )}
                  </footer>
                </Fiche>
              )
            }
          />
        )}
      </Chargement>
      {entretien && c && <FormEntretien onFermer={() => setEntretien(false)} onValider={(corps) => faire(() => api.post(`/api/candidatures/${c.id}/entretiens`, corps), "Entretien planifié : l'étudiant est notifié.")} />}
      {element}
    </>
  );
}

function FormEntretien({ onFermer, onValider }) {
  const [f, setF] = useState({ dateHeure: "", lieu: "", lienVisio: "" });
  return (
    <Fenetre titre="Planifier un entretien" onFermer={onFermer} pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" onClick={() => onValider({ ...f, dateHeure: f.dateHeure ? f.dateHeure + ":00" : null })}>Planifier</Bouton></>}>
      <div className="es-form es-form--one">
        <Champ label="Date et heure" aide="Doit être dans le futur."><input type="datetime-local" value={f.dateHeure} onChange={(e) => setF({ ...f, dateHeure: e.target.value })} /></Champ>
        <Champ label="Lieu"><input value={f.lieu} onChange={(e) => setF({ ...f, lieu: e.target.value })} /></Champ>
        <Champ label="Lien de visioconférence"><input value={f.lienVisio} onChange={(e) => setF({ ...f, lienVisio: e.target.value })} /></Champ>
      </div>
    </Fenetre>
  );
}
