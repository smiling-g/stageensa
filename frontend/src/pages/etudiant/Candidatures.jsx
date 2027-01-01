// F3.2, F3.3 : suivi des candidatures, retrait (RG18), confirmation sous 7 jours (RG22).
import { useState } from "react";
import { api } from "../../services/api";
import { confirmer } from "../espace/confirmer";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { Bouton, Chargement, EnTete, Fiche, Filtres, Maitre, Statut, Rebours, TYPES_OFFRE, Tableau, TypeOffre, fmtDate, fmtDateHeure, useApi, useToast } from "../espace/ui";

const ACTIVES = ["SOUMISE", "EN_EXAMEN", "ENTRETIEN"];
const FILTRES = [{ id: "ALL", label: "Toutes" }, { id: "ACTIVES", label: "En cours" }, { id: "ACCEPTEE", label: "Acceptées" }, { id: "FINIES", label: "Terminées" }];
const LIBELLES = { SOUMISE: "Soumise", EN_EXAMEN: "En examen", ENTRETIEN: "Entretien", ACCEPTEE: "Acceptée", CONFIRMEE: "Confirmée", REFUSEE: "Refusée", RETIREE: "Retirée", ANNULEE: "Annulée", EXPIREE: "Expirée" };
const garde = (f, c) => f === "ALL" || (f === "ACTIVES" ? ACTIVES.includes(c.statut) : f === "ACCEPTEE" ? c.statut === "ACCEPTEE" : !ACTIVES.includes(c.statut) && c.statut !== "ACCEPTEE");

export default function Candidatures() {
  const etat = useApi("/api/candidatures/mes-candidatures");
  const [filtre, setFiltre] = useState("ALL");
  const [sel, setSel] = useState(null);
  const { action, element } = useToast();
  const liste = etat.data || [];
  const c = liste.find((x) => x.id === sel);
  const autres = liste.filter((x) => x.id !== sel && (ACTIVES.includes(x.statut) || (x.statut === "ACCEPTEE" && !x.confirmee))).length;
  const f = useFiltrage(liste.filter((x) => garde(filtre, x)), {
    texte: (x) => [x.offre.titre, x.offre.entreprise, x.offre.lieu].join(" "),
    champs: [
      { id: "statut", label: "Statut", valeur: (x) => (x.confirmee ? "CONFIRMEE" : x.statut), libelle: (v) => LIBELLES[v] },
      { id: "type", label: "Type de stage", valeur: (x) => x.offre.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "entreprise", label: "Entreprise", tous: "Toutes", valeur: (x) => x.offre.entreprise },
    ],
    tris: [{ id: "recent", label: "Plus récentes", compare: parDate((x) => x.dateCandidature, -1) }, { id: "ancien", label: "Plus anciennes", compare: parDate((x) => x.dateCandidature) }, { id: "titre", label: "Offre de A à Z", compare: parTexte((x) => x.offre.titre) }],
  });
  const faire = async (chemin, msg, fete) => (await action(() => api.post(chemin), msg, fete)) && etat.recharger();

  return (
    <>
      <EnTete titre="Mes candidatures" sous="Cinq candidatures actives au plus. Une acceptation se confirme dans les 7 jours." />
      <BarreFiltres {...f.barre} placeholder="Offre ou entreprise…">
        <Filtres options={FILTRES} valeur={filtre} onChange={setFiltre} compte={(k) => liste.filter((x) => garde(k, x)).length} />
      </BarreFiltres>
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
                lignes={f.lignes}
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
                        <Bouton variante="primary" icone="check" onClick={() => confirmer(`${autres ? `Toutes vos autres candidatures (${autres}) seront annulées définitivement, entretiens compris.` : "Votre convention sera créée."} Vous ne pourrez plus postuler cette année : un seul stage par an.`, { titre: "Confirmer ce stage ?", libelle: "Oui, je confirme ce stage" }).then((ok) => ok && faire(`/api/candidatures/${c.id}/confirmer`, "Stage confirmé : votre convention est créée.", true))}>
                          Confirmer ce stage
                        </Bouton>
                      )}
                      {ACTIVES.includes(c.statut) && (
                        <Bouton variante="danger" onClick={() => confirmer("L'entreprise ne verra plus votre candidature.", { titre: "Retirer cette candidature ?", libelle: "Retirer", danger: true }).then((ok) => ok && faire(`/api/candidatures/${c.id}/retirer`, "Candidature retirée."))}>Retirer</Bouton>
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
