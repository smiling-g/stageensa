// F3.2, F3.3 : suivi des candidatures, retrait (RG18), confirmation sous 7 jours (RG22).
import { useState } from "react";
import { api } from "../../services/api";
import { confirmer } from "../espace/confirmer";
import { Bouton, Chargement, EnTete, Fiche, Filtres, Maitre, Statut, Rebours, Tableau, TypeOffre, fmtDate, fmtDateHeure, useApi, useToast } from "../espace/ui";

const ACTIVES = ["SOUMISE", "EN_EXAMEN", "ENTRETIEN"];
const FILTRES = [{ id: "ACTIVES", label: "En cours" }, { id: "ACCEPTEE", label: "Acceptées" }, { id: "FINIES", label: "Terminées" }, { id: "ALL", label: "Toutes" }];
const garde = (f, c) => f === "ALL" || (f === "ACTIVES" ? ACTIVES.includes(c.statut) : f === "ACCEPTEE" ? c.statut === "ACCEPTEE" : !ACTIVES.includes(c.statut) && c.statut !== "ACCEPTEE");

export default function Candidatures() {
  const etat = useApi("/api/candidatures/mes-candidatures");
  const [filtre, setFiltre] = useState("ACTIVES");
  const [sel, setSel] = useState(null);
  const { action, element } = useToast();
  const liste = etat.data || [];
  const c = liste.find((x) => x.id === sel);
  const faire = async (chemin, msg, fete) => (await action(() => api.post(chemin), msg, fete)) && etat.recharger();

  return (
    <>
      <EnTete titre="Mes candidatures" sous="Au plus 5 candidatures actives à la fois. Une candidature acceptée doit être confirmée dans les 7 jours." />
      <div className="co-toolbar">
        <Filtres options={FILTRES} valeur={filtre} onChange={setFiltre} compte={(f) => liste.filter((x) => garde(f, x)).length} />
      </div>
      <Chargement etat={etat}>
        {() => (
          <Maitre
            ouvert={!!c}
            onFermer={() => setSel(null)}
            tableau={
              <Tableau
                colonnes={[
                  { label: "Offre", cell: (x) => <><strong>{x.offre.titre}</strong><small>{x.offre.entreprise} · {x.offre.lieu}</small></> },
                  { label: "Type", cell: (x) => <TypeOffre t={x.offre.type} /> },
                  { label: "Envoyée le", cell: (x) => fmtDate(x.dateCandidature) },
                  { label: "Statut", cell: (x) => <><Statut s={x.confirmee ? "CONFIRMEE" : x.statut} />{x.statut === "ACCEPTEE" && !x.confirmee && <small><Rebours date={x.dateLimiteConfirmation} prefixe="Confirmer " /></small>}</> },
                ]}
                lignes={liste.filter((x) => garde(filtre, x))}
                selection={sel}
                onSelect={(x) => setSel(x.id)}
                vide="Aucune candidature dans cette vue."
              />
            }
            detail={
              c && (
                <Fiche
                  statut={<Statut s={c.confirmee ? "CONFIRMEE" : c.statut} />}
                  titre={c.offre.titre}
                  onFermer={() => setSel(null)}
                  lignes={[
                    ["Entreprise", c.offre.entreprise],
                    ["Envoyée le", fmtDateHeure(c.dateCandidature)],
                    ["Pièces jointes", c.pieces.map((p) => p.nomFichier).join(", ")],
                    c.motifRefus && ["Motif du refus", c.motifRefus],
                    c.dateAcceptation && ["Acceptée le", fmtDateHeure(c.dateAcceptation)],
                    c.statut === "ACCEPTEE" && !c.confirmee && ["À confirmer avant le", <>{fmtDateHeure(c.dateLimiteConfirmation)} <Rebours date={c.dateLimiteConfirmation} /></>],
                  ]}
                >
                  {c.entretiens.length > 0 && (
                    <div className="co-history">
                      <h4>Entretiens</h4>
                      <ul>{c.entretiens.map((e) => <li key={e.id}><strong>{fmtDateHeure(e.dateHeure)}</strong> <Rebours date={e.dateHeure} /> · {e.lieu || e.lienVisio || "lieu à préciser"}</li>)}</ul>
                    </div>
                  )}
                  <footer className="co-actions">
                    <div className="co-actions__row">
                      {c.statut === "ACCEPTEE" && !c.confirmee && (
                        <Bouton variante="primary" icone="check" onClick={() => confirmer("Tes autres candidatures acceptées seront annulées et ta convention sera créée.", { titre: "Confirmer ce stage ?", libelle: "Confirmer ce stage" }).then((ok) => ok && faire(`/api/candidatures/${c.id}/confirmer`, "Stage confirmé : votre convention est créée.", true))}>
                          Confirmer ce stage
                        </Bouton>
                      )}
                      {ACTIVES.includes(c.statut) && (
                        <Bouton variante="danger" onClick={() => confirmer("L'entreprise ne verra plus ta candidature.", { titre: "Retirer cette candidature ?", libelle: "Retirer", danger: true }).then((ok) => ok && faire(`/api/candidatures/${c.id}/retirer`, "Candidature retirée."))}>Retirer</Bouton>
                      )}
                    </div>
                  </footer>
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
