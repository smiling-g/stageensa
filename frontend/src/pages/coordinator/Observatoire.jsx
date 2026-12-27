// Ajout hors cahier des charges : observatoire des compétences (vision « direction de l'école »).
// Ce que demandent les entreprises, comparé à ce que déclarent les étudiants, par année et par filière.
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { BarList } from "./Charts";
import { CI } from "./coordIcons";
import { Carte, Chargement, EnTete, Tableau, useApi } from "../espace/ui";
import "./Observatoire.css";

export default function Observatoire() {
  const { anneeId } = useOutletContext();
  const [filiereId, setFiliereId] = useState("");
  const q = new URLSearchParams();
  if (anneeId) q.set("anneeId", anneeId);
  if (filiereId) q.set("filiereId", filiereId);
  const etat = useApi(`/api/observatoire${q.size ? `?${q}` : ""}`);
  const d0 = etat.data;
  return (
    <>
      <EnTete titre="Observatoire des compétences" sous="Ce que demandent les entreprises, comparé à ce que déclarent vos étudiants : de quoi adapter les enseignements au marché.">
        {d0 && !d0.filiereImposee && (
          <label className="ob-filtre">
            <span>Filière</span>
            <select className="es-input" value={filiereId} onChange={(e) => setFiliereId(e.target.value)}>
              <option value="">Toutes les filières</option>
              {d0.filieres.map((f) => <option key={f.id} value={f.id}>{f.nom}</option>)}
            </select>
          </label>
        )}
      </EnTete>
      <Chargement etat={etat}>
        {(d) => (
          <>
            <section className="ob-kpis" aria-label="Chiffres clés">
              <Chiffre icone="offer" valeur={d.offres} libelle="offres analysées" detail={`${d.annee} · ${d.filiere}`} />
              <Chiffre icone="student" valeur={d.etudiants} libelle="étudiants" detail={`${d.etudiantsAvecCompetences} avec leurs compétences renseignées`} />
              <Chiffre icone="trend" valeur={d.demandees[0]?.competence || "—"} libelle="compétence la plus demandée" detail={d.demandees[0] ? `${d.demandees[0].part} % des offres` : "aucune offre"} texte />
              <Chiffre icone="alert" valeur={d.manquantes[0]?.competence || "—"} libelle="plus grand écart" detail={d.manquantes[0] ? `${d.manquantes[0].ecart} points d'écart` : "aucun écart"} texte />
            </section>

            <section className="co-grid ob-grid">
              <Carte titre="Compétences les plus demandées" extra={<small>part des offres</small>}>
                {d.demandees.length ? (
                  <BarList items={d.demandees.map((c) => ({ label: c.competence, value: c.part, offres: c.offres }))} max={100}
                    format={(v) => `${v} %`} sub={(it) => `${it.offres} offre${it.offres > 1 ? "s" : ""}`} />
                ) : <p className="co-empty">Aucune offre pour cette année et cette filière.</p>}
              </Carte>

              <Carte titre="Compétences qui manquent aux étudiants" extra={<small>offres / étudiants</small>}>
                {d.manquantes.length ? (
                  <ul className="ob-ecarts">
                    {d.manquantes.map((c) => (
                      <li key={c.competence}>
                        <div className="ob-ecarts__tete">
                          <strong>{c.competence}</strong>
                          <span className="ob-pastille">−{c.ecart} pts</span>
                        </div>
                        <Barre classe="ob-barre--offres" part={c.partOffres} texte={`demandée dans ${c.partOffres} % des offres`} />
                        <Barre classe="ob-barre--etudiants" part={c.partEtudiants} texte={`déclarée par ${c.partEtudiants} % des étudiants`} />
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="co-empty">{d.offres ? "Les compétences demandées sont bien couvertes par vos étudiants." : "Aucune offre à comparer."}</p>
                )}
              </Carte>

              <Carte titre={d.anneePrecedente ? `Évolution depuis ${d.anneePrecedente}` : "Évolution"} extra={<small>part des offres</small>}>
                {d.tendances.length ? (
                  <ul className="ob-tendances">
                    {d.tendances.map((t) => (
                      <li key={t.competence}>
                        <span className={`ob-fleche ${t.evolution > 0 ? "is-hausse" : "is-baisse"}`} aria-hidden="true">{t.evolution > 0 ? "▲" : "▼"}</span>
                        <strong>{t.competence}</strong>
                        <span className="es-muted">{t.partAvant} % → {t.partMaintenant} %</span>
                        <span className={`ob-pastille ${t.evolution > 0 ? "is-hausse" : "is-baisse"}`}>{t.evolution > 0 ? "+" : "−"}{Math.abs(t.evolution)} pts</span>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="co-empty">{d.anneePrecedente ? `Pas assez d'offres précisant leurs compétences en ${d.anneePrecedente} pour mesurer une évolution.` : "Aucune année précédente à comparer."}</p>
                )}
              </Carte>

              <Carte titre="Entreprises qui recrutent le plus" extra={<small>stagiaires de l'année</small>}>
                <Tableau compact
                  colonnes={[
                    { label: "Entreprise", cell: (e) => <><strong>{e.entreprise}</strong><small>{e.secteur || "—"}</small></> },
                    { label: "Stagiaires", cell: (e) => <strong>{e.stagiaires}</strong> },
                    { label: "Offres", cell: (e) => e.offres },
                    { label: "Candidatures reçues", cell: (e) => e.candidatures },
                  ]}
                  lignes={d.entreprises.map((e) => ({ ...e, id: e.entreprise }))}
                  vide="Aucune convention validée pour cette année et cette filière."
                />
              </Carte>
            </section>
            <p className="es-muted ob-note">
              Offres comptées : celles déposées par les entreprises pour l'année choisie (en attente, publiées ou clôturées).
              Les parts d'étudiants sont calculées sur ceux qui ont renseigné leurs compétences dans leur profil.
            </p>
          </>
        )}
      </Chargement>
    </>
  );
}

function Chiffre({ icone, valeur, libelle, detail, texte }) {
  return (
    <article className="co-card ob-chiffre">
      <span className="co-tile__icon">{CI[icone]}</span>
      <div>
        <strong className={texte ? "ob-chiffre__texte" : ""}>{valeur}</strong>
        <span>{libelle}</span>
        <small>{detail}</small>
      </div>
    </article>
  );
}

function Barre({ classe, part, texte }) {
  return (
    <div className={`ob-barre ${classe}`}>
      <div className="ob-barre__piste"><i style={{ width: `${Math.min(100, part)}%` }} /></div>
      <small>{texte}</small>
    </div>
  );
}
