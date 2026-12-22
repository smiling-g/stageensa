// F3.4 : traitement des candidatures (RG18 à RG21).
import { useEffect, useState } from "react";
import { api } from "../../services/api";
import { Bouton, BoutonPdf, Champ, Chargement, Compatibilite, EnTete, Fenetre, Fiche, Maitre, Motif, Statut, Tableau, fmtDate, fmtDateHeure, useApi, useToast } from "../espace/ui";

export default function Candidatures() {
  const offres = useApi("/api/offres/mes-offres");
  const [offreId, setOffreId] = useState(null);
  const liste = (offres.data || []).filter((o) => o.statut === "PUBLIEE" || o.statut === "CLOTUREE");
  useEffect(() => {
    if (!offreId && liste.length) setOffreId(liste[0].id);
  }, [liste, offreId]);
  const etat = useApi(offreId ? `/api/candidatures/offre/${offreId}` : null);
  const [sel, setSel] = useState(null);
  const [refus, setRefus] = useState(false);
  const [entretien, setEntretien] = useState(false);
  const { action, montrer, element } = useToast();
  const cands = etat.data || [];
  const c = cands.find((x) => x.id === sel);
  const offre = liste.find((o) => o.id === offreId);
  const faire = async (fn, msg) => {
    if (await action(fn, msg)) (etat.recharger(), setRefus(false), setEntretien(false));
  };

  return (
    <>
      <EnTete titre="Candidatures reçues" sous="SOUMISE → EN_EXAMEN → ENTRETIEN → ACCEPTÉE ou REFUSÉE (RG18). Un refus exige un motif visible de l'étudiant (RG19)." />
      <div className="co-toolbar">
        <select className="es-input" style={{ maxWidth: 520 }} value={offreId || ""} onChange={(e) => (setOffreId(Number(e.target.value)), setSel(null))}>
          {liste.length === 0 && <option>Aucune offre publiée</option>}
          {liste.map((o) => <option key={o.id} value={o.id}>{o.titre} ({o.statut === "PUBLIEE" ? "publiée" : "clôturée"})</option>)}
        </select>
        {offre && <span className="es-muted">{cands.filter((x) => x.statut === "ACCEPTEE").length} acceptée(s) sur {offre.nombrePlaces} place(s) (RG20)</span>}
      </div>
      <Chargement etat={offreId ? etat : { data: [], charge: false }}>
        {() => (
          <Maitre
            ouvert={!!c}
            onFermer={() => setSel(null)}
            icone="users"
            tableau={
              <Tableau
                colonnes={[
                  { label: "Étudiant", cell: (x) => <><strong>{x.etudiant.nomComplet}</strong><small>{x.etudiant.filiere} · {x.etudiant.anneeEtude}e année</small></> },
                  { label: "Compatibilité", cell: (x) => (x.compatibilite == null ? <small>—</small> : <Compatibilite taux={x.compatibilite} detail="Part des compétences de l'offre présentes dans le profil de l'étudiant (indicatif)" />) },
                  { label: "Reçue le", cell: (x) => fmtDate(x.dateCandidature) },
                  { label: "Statut", cell: (x) => <Statut s={x.confirmee ? "CONFIRMEE" : x.statut} /> },
                ]}
                lignes={cands}
                selection={sel}
                onSelect={(x) => (setSel(x.id), setRefus(false))}
                vide="Aucune candidature pour cette offre."
              />
            }
            detail={
              c && (
                <Fiche
                  statut={<Statut s={c.confirmee ? "CONFIRMEE" : c.statut} />}
                  titre={c.etudiant.nomComplet}
                  onFermer={() => setSel(null)}
                  lignes={[["E-mail", c.etudiant.email], ["Numéro", c.etudiant.numeroEtudiant], ["Filière", `${c.etudiant.filiere}, ${c.etudiant.anneeEtude}e année`],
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
                        {c.statut === "ENTRETIEN" && <Bouton variante="primary" icone="check" onClick={() => faire(() => api.post(`/api/candidatures/${c.id}/accepter`), "Candidature acceptée : l'étudiant a 7 jours pour confirmer (RG22).")}>Accepter</Bouton>}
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
      {entretien && c && <FormEntretien onFermer={() => setEntretien(false)} onValider={(corps) => faire(() => api.post(`/api/candidatures/${c.id}/entretiens`, corps), "Entretien planifié : l'étudiant est notifié (RG21).")} />}
      {element}
    </>
  );
}

function FormEntretien({ onFermer, onValider }) {
  const [f, setF] = useState({ dateHeure: "", lieu: "", lienVisio: "" });
  return (
    <Fenetre titre="Planifier un entretien" onFermer={onFermer} pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" onClick={() => onValider({ ...f, dateHeure: f.dateHeure ? f.dateHeure + ":00" : null })}>Planifier</Bouton></>}>
      <div className="es-form es-form--one">
        <Champ label="Date et heure" aide="Doit être dans le futur (RG21)."><input type="datetime-local" value={f.dateHeure} onChange={(e) => setF({ ...f, dateHeure: e.target.value })} /></Champ>
        <Champ label="Lieu"><input value={f.lieu} onChange={(e) => setF({ ...f, lieu: e.target.value })} /></Champ>
        <Champ label="Lien de visioconférence"><input value={f.lienVisio} onChange={(e) => setF({ ...f, lienVisio: e.target.value })} /></Champ>
      </div>
    </Fenetre>
  );
}
