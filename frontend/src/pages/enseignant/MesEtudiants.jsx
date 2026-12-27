// F5.3 : l'encadrant suit ses étudiants (RG6), commente leurs rapports (RG35), consulte l'évaluation du tuteur.
import { useEffect, useState } from "react";
import { Evaluation } from "../entreprise/Suivi";
import { DetailConvention } from "../etudiant/Convention";
import { Rapports } from "../etudiant/Suivi";
import { BoutonPdf, Carte, Chargement, EnTete, Statut, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";
import { AnalysePlagiat } from "../espace/Plagiat";

export default function MesEtudiants() {
  const etat = useApi("/api/suivi/mes-etudiants");
  const [sel, setSel] = useState(null);
  const { action, montrer, element } = useToast();
  const liste = etat.data || [];
  useEffect(() => {
    if (!sel && liste.length) setSel(liste[0].id);
  }, [liste, sel]);
  const c = liste.find((x) => x.id === sel);
  return (
    <>
      <EnTete titre="Mes étudiants" sous="Vous ne voyez que les étudiants que vous encadrez." />
      <Chargement etat={etat}>
        {() =>
          !liste.length ? (
            <Carte><p className="co-empty co-empty--big">Aucun étudiant ne vous est encore affecté.</p></Carte>
          ) : (
            <>
              <div className="es-cards" style={{ marginBottom: "1rem" }}>
                {liste.map((x) => (
                  <Carte key={x.id} className="es-offre" >
                    <div onClick={() => setSel(x.id)} role="button" tabIndex={0} style={x.id === sel ? { outline: "2px solid var(--red)", borderRadius: 12, padding: 4 } : { padding: 4 }}>
                      <div className="es-inline" style={{ justifyContent: "space-between" }}><TypeOffre t={x.type} /><Statut s={x.statut} /></div>
                      <h3 style={{ margin: "0.5rem 0 0.2rem" }}>{x.etudiant}</h3>
                      <p>{x.entreprise} · {x.filiere}</p>
                      <div className="es-meta">{fmtDate(x.dateDebut)} → {fmtDate(x.dateFin)}</div>
                    </div>
                  </Carte>
                ))}
              </div>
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
                    <Carte titre="Évaluation du tuteur" className="es-section"><Evaluation key={c.id} c={c} action={action} lectureSeule /></Carte>
                  </div>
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
