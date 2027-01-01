// Tableau de bord de l'entreprise : offres, candidatures, conventions, échéances.
import { Link, useOutletContext } from "react-router-dom";
import { BarList } from "../coordinator/Charts";
import { Carte, Chargement, Echeances, Tuile, pluriel, useApi } from "../espace/ui";

const BASE = "/espace/entreprise";
const LIB = { SOUMISE: "Soumises", EN_EXAMEN: "En examen", ENTRETIEN: "Entretien", ACCEPTEE: "Acceptées", REFUSEE: "Refusées", RETIREE: "Retirées", ANNULEE: "Annulées", EXPIREE: "Expirées" };

// Même compte que l'onglet « À traiter » des candidatures reçues
const aTraiter = (d) => ["SOUMISE", "EN_EXAMEN", "ENTRETIEN"].reduce((s, k) => s + (d.candidaturesParStatut[k] || 0), 0);

export default function TableauEntreprise() {
  const { moi } = useOutletContext();
  const etat = useApi("/api/tableau-de-bord/entreprise");
  return (
    <Chargement etat={etat}>
      {(d) => {
        const cand = Object.entries(d.candidaturesParStatut).map(([k, v]) => ({ label: LIB[k] || k, value: v }));
        return (
          <>
            <section className="co-hello">
              <div><h2>Bonjour, {moi?.raisonSociale}</h2><p>{moi?.secteur} · {moi?.ville}</p></div>
              <p className="co-hello__msg">{d.candidaturesANouveau > 0 ? `${pluriel(d.candidaturesANouveau, "nouvelle candidature", "nouvelles candidatures")} à examiner.` : "Aucune nouvelle candidature."}</p>
            </section>
            <section className="co-tiles">
              <Tuile Lien={Link} i={0} icone="offer" valeur={d.offresParStatut.PUBLIEE || 0} label="Offres publiées" to={`${BASE}/offres`} />
              <Tuile Lien={Link} i={1} icone="clock" valeur={d.offresParStatut.EN_ATTENTE || 0} label="Offres" sous="en attente de validation" to={`${BASE}/offres`} />
              <Tuile Lien={Link} i={2} icone="users" valeur={d.candidaturesANouveau} label="Nouvelles candidatures" sous={`sur ${aTraiter(d)} à traiter`} to={`${BASE}/candidatures`} />
              <Tuile Lien={Link} i={3} icone="file" valeur={d.conventionsParStatut.BROUILLON || 0} label="Conventions" sous="à compléter" to={`${BASE}/conventions`} />
              <Tuile Lien={Link} i={4} icone="check" valeur={d.evaluationsAFaire} label="Évaluations" sous="de fin de stage à faire" to={`${BASE}/suivi`} />
            </section>
            <section className="co-grid co-grid--two">
              <Carte titre="Candidatures reçues par statut">
                {cand.length ? <BarList items={cand} /> : <p className="co-empty">Aucune candidature reçue.</p>}
              </Carte>
              <Carte titre="Prochaines échéances"><Echeances items={d.echeances} /></Carte>
            </section>
          </>
        );
      }}
    </Chargement>
  );
}
