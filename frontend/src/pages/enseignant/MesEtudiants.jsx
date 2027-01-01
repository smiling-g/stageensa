// F5.3 : l'encadrant suit ses étudiants (RG6), commente leurs rapports (RG35), consulte l'évaluation du tuteur.
import { useState } from "react";
import { Evaluation } from "../entreprise/Suivi";
import { DetailConvention } from "../etudiant/Convention";
import { Rapports } from "../etudiant/Suivi";
import { BarreFiltres, parAnnee, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { etatConvention } from "../espace/filtresConventions";
import { Bouton, BoutonPdf, Carte, Chargement, EnTete, Filtres, Statut, TYPES_OFFRE, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";
import { AnalysePlagiat } from "../espace/Plagiat";

export default function MesEtudiants() {
  const etat = useApi("/api/suivi/mes-etudiants");
  const [sel, setSel] = useState(null);
  const { action, montrer, element } = useToast();
  const liste = etat.data || [];
  // Le tableau de bord compte les étudiants de l'année en cours : la liste s'ouvre sur les mêmes
  const annees = useApi("/api/referentiel/annees");
  const closes = (annees.data || []).filter((a) => a.cloturee).map((a) => a.libelle);
  const passe = (x) => closes.includes(x.anneeUniversitaire);
  const [onglet, setOnglet] = useState("COURS");
  const dansOnglet = (x) => (onglet === "PASSE") === passe(x);
  const c = liste.find((x) => x.id === sel);
  const f = useFiltrage(liste.filter(dansOnglet), {
    texte: (x) => [x.etudiant, x.entreprise, x.sujet, x.offre].join(" "),
    champs: [
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (x) => x.filiere },
      { id: "type", label: "Type de stage", valeur: (x) => x.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "statut", label: "Convention", tous: "Toutes", valeur: etatConvention, libelle: (v) => ({ VALIDEE: "À signer", SIGNATURE: "Signature à vérifier", SIGNEE: "Signée" })[v] || v },
      onglet === "PASSE" && { id: "annee", label: "Année universitaire", tous: "Toutes", valeur: (x) => x.anneeUniversitaire },
    ].filter(Boolean),
    tris: [{ id: "recent", label: "Plus récents", compare: parAnnee }, { id: "fin", label: "Fin la plus proche", compare: parDate((x) => x.dateFin) }, { id: "nom", label: "Nom de A à Z", compare: parTexte((x) => x.etudiant) }],
  });
  return (
    <>
      <EnTete titre="Mes étudiants" sous="Cliquez sur un étudiant pour lire ses rapports et son dossier." />
      {!c && <BarreFiltres {...f.barre} placeholder="Étudiant, entreprise, sujet…">
        <Filtres options={[{ id: "COURS", label: "Cette année" }, { id: "PASSE", label: "Années précédentes" }]} valeur={onglet} onChange={(o) => (setOnglet(o), f.barre.onEffacer())} compte={(k) => liste.filter((x) => (k === "PASSE") === passe(x)).length} />
      </BarreFiltres>}
      <Chargement etat={etat}>
        {() => (
            <>
              {!c && (
                <Carte className="co-tablecard">
                  <Tableau
                    colonnes={[
                      { label: "Étudiant", cell: (x) => <><strong>{x.etudiant}</strong><small>{x.filiere} · {x.entreprise}</small></> },
                      { label: "Sujet", cell: (x) => <span className="co-clamp">{x.sujet || x.offre}</span> },
                      { label: "Type", cell: (x) => <TypeOffre t={x.type} /> },
                      { label: "Période", cell: (x) => <>{fmtDate(x.dateDebut)}<small>au {fmtDate(x.dateFin)}</small></> },
                      { label: "Convention", cell: (x) => <Statut s={etatConvention(x)} /> },
                    ]}
                    lignes={f.lignes}
                    onSelect={(x) => setSel(x.id)}
                    vide={liste.some(dansOnglet) ? "Aucun étudiant ne correspond." : onglet === "PASSE" ? "Aucun étudiant les années précédentes." : "Aucun étudiant ne vous est encore affecté cette année."}
                  />
                </Carte>
              )}
              {c && <p style={{ margin: "0.8rem 0" }}><Bouton onClick={() => setSel(null)}>← Tous mes étudiants</Bouton></p>}
              {c && (
                <div className="es-grid2">
                  <Carte titre={`Rapports d'avancement · ${c.etudiant}`}>
                    <Rapports key={c.id} conventionId={c.id} montrer={montrer} action={action} peutCommenter />
                  </Carte>
                  <div>
                    <Carte titre="Convention">
                      <DetailConvention c={c} montrer={montrer} />
                      {c.type === "PFE" && (
                        <div className="es-actions">
                          <BoutonPdf chemin={`/api/soutenances/conventions/${c.id}/rapport-final`} onErreur={() => montrer("Rapport final pas encore déposé.", true)}>Rapport final</BoutonPdf>
                        </div>
                      )}
                    </Carte>
                    {c.type === "PFE" && (
                      <Carte titre="Anti-plagiat du rapport final" className="es-section"><AnalysePlagiat key={c.id} conventionId={c.id} /></Carte>
                    )}
                    <Carte titre="Évaluation du tuteur" className="es-section"><Evaluation key={c.id} c={c} action={action} montrer={montrer} lectureSeule /></Carte>
                  </div>
                </div>
              )}
            </>
        )}
      </Chargement>
      {element}
    </>
  );
}
