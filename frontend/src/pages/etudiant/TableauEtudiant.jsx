// F7.2 : tableau de bord de l'étudiant (candidatures en cours, état de la convention, prochaines échéances).
import { Link, useOutletContext } from "react-router-dom";
import { Carte, Chargement, Echeances, EtapesConvention, Statut, Tableau, Tuile, fmtDate, useApi } from "../espace/ui";

const BASE = "/espace/etudiant";

// Même compte que l'onglet « Acceptées » de « Mes candidatures » : confirmées comprises
const acceptees = (d) => d.candidaturesParStatut.ACCEPTEE || 0;
const aConfirmer = (d) => d.candidaturesEnCours.filter((c) => c.statut === "ACCEPTEE").length;

export default function TableauEtudiant() {
  const { moi } = useOutletContext();
  const etat = useApi("/api/tableau-de-bord/etudiant");
  const today = new Date().toLocaleDateString("fr-FR", { weekday: "long", day: "numeric", month: "long", year: "numeric" });
  return (
    <Chargement etat={etat}>
      {(d) => (
        <>
          <section className="co-hello">
            <div>
              <h2>Bonjour, {moi?.prenom || moi?.nomComplet || ""}</h2>
              <p>{today}</p>
            </div>
            <p className="co-hello__msg">
              {d.echeances.length ? `Prochaine échéance (${fmtDate(d.echeances[0].date)}) : ${d.echeances[0].libelle}` : "Aucune échéance proche."}
            </p>
          </section>
          <section className="co-tiles">
            <Tuile Lien={Link} i={0} icone="file" valeur={d.candidaturesActives} label="Candidatures actives" sous={`sur ${d.maxActives} maximum`} to={`${BASE}/candidatures`} />
            <Tuile Lien={Link} i={1} icone="check" valeur={acceptees(d)} label="Acceptées" sous={aConfirmer(d) ? `dont ${aConfirmer(d)} à confirmer sous 7 jours` : acceptees(d) ? "stage confirmé" : "aucune pour le moment"} to={`${BASE}/candidatures`} />
            <Tuile Lien={Link} i={2} icone="calendar" valeur={d.candidaturesParStatut.ENTRETIEN || 0} label="Entretiens" sous="planifiés" to={`${BASE}/candidatures`} />
            <Tuile Lien={Link} i={3} icone="bell" valeur={d.notificationsNonLues} label="Notifications" sous="non lues" to={`${BASE}/notifications`} />
          </section>
          <section className="co-grid co-grid--two">
            <Carte titre="Ma convention">
              {d.convention ? (
                <>
                  <div className="es-inline" style={{ justifyContent: "space-between" }}>
                    <div>
                      <p className="es-big" style={{ fontSize: "1.25rem" }}>{d.convention.titre}</p>
                      <p className="es-muted">{d.convention.sousTitre} · début le {fmtDate(d.convention.date)}</p>
                    </div>
                    <Statut s={d.convention.statut} />
                  </div>
                  <EtapesConvention statut={d.convention.statut} />
                  <p className="es-muted">Encadrant pédagogique : <strong>{d.encadrant || "pas encore affecté"}</strong></p>
                  <Link className="co-btn co-btn--ghost" to={`${BASE}/convention`}>Voir la convention</Link>
                </>
              ) : (
                <p className="co-empty">Pas encore de convention : elle est créée automatiquement quand vous confirmez une candidature acceptée.</p>
              )}
            </Carte>
            <Carte titre="Prochaines échéances" extra={<span className="co-count">{d.echeances.length}</span>}>
              <Echeances items={d.echeances} />
            </Carte>
          </section>
          <Carte titre="Candidatures à suivre" extra={!d.convention || d.convention.statut === "ANNULEE" ? <Link to={`${BASE}/offres`} className="co-btn co-btn--primary">Chercher une offre</Link> : null}>
            <Tableau
              colonnes={[
                { label: "Offre", cell: (c) => <><strong>{c.titre}</strong><small>{c.sousTitre}</small></> },
                { label: "Envoyée le", cell: (c) => fmtDate(c.date) },
                { label: "Statut", cell: (c) => <Statut s={c.statut} /> },
              ]}
              lignes={d.candidaturesEnCours}
              vide={d.convention && d.convention.statut !== "ANNULEE" ? "Votre stage est confirmé : plus de candidature à suivre." : "Aucune candidature en cours."}
            />
          </Carte>
        </>
      )}
    </Chargement>
  );
}
