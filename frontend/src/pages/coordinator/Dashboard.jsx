// F7.3 : tableau de bord du coordinateur. Chiffres calculés par des requêtes d'agrégation SQL (GROUP BY).
import { Link, useOutletContext } from "react-router-dom";
import { CI } from "./coordIcons";
import { BarList, Donut, LineChart, regrouper } from "./Charts";
import { Chargement, Compteur, ParEtapes, pluriel, useApi, useToast } from "../espace/ui";
import { api } from "../../services/api";

// F7.4 : exports CSV (ouverts directement par Excel)
const EXPORTS = [
  { id: "etudiants-sans-stage", label: "Étudiants sans stage" },
  { id: "conventions", label: "Conventions" },
  { id: "soutenances", label: "Soutenances" },
];

const BASE = "/espace/coordinateur";

export default function Dashboard() {
  const { moi, anneeId } = useOutletContext();
  const etat = useApi(anneeId ? `/api/tableau-de-bord/coordinateur?anneeId=${anneeId}` : "/api/tableau-de-bord/coordinateur", [anneeId]);
  const { action, element } = useToast();
  const exporter = (id) => action(() => api.ouvrir(`/api/exports/${id}${anneeId ? `?anneeId=${anneeId}` : ""}`, `${id}.csv`), "Fichier CSV téléchargé.");
  const today = new Date().toLocaleDateString("fr-FR", { weekday: "long", day: "numeric", month: "long", year: "numeric" });

  return (
    <Chargement etat={etat}>
      {(d) => {
        const t = d.aTraiter;
        // Le coordinateur général traite les comptes entreprises ; le reste est décidé par chaque filière, il le suit
        const general = !moi?.filiere;
        const total = general ? t.comptes : t.offres + t.conventions + t.signatures;
        const tiles = [
          general && { label: "Comptes entreprises", sub: "à valider", value: t.comptes, to: "comptes", icon: "building", aFaire: true },
          { label: "Offres", sub: "à valider", value: t.offres, to: "offres", icon: "offer" },
          { label: "Conventions", sub: "à valider", value: t.conventions, to: "conventions", icon: "file" },
          { label: "Signatures", sub: "à vérifier", value: t.signatures, to: "conventions?onglet=SIGNATURE", icon: "supervise" },
          t.sansEncadrant > 0 && { label: "Stages", sub: "sans encadrant", value: t.sansEncadrant, to: "encadrement", icon: "supervise" },
          { label: "Soutenances", sub: "à planifier", value: t.soutenances, to: "soutenances", icon: "calendar" },
          { label: "Procès-verbaux", sub: "à valider", value: t.pv, to: "soutenances?onglet=PV", icon: "check" },
        ].filter(Boolean);
        const mois = d.candidaturesParMois;
        const maxMois = Math.max(4, ...mois.map((m) => m.value));
        const secteurs = (
          <article className="co-card">
            <header className="co-card__head"><h3>Offres par secteur</h3></header>
            {d.repartitionSecteur.length ? <Donut items={regrouper(d.repartitionSecteur, 6, "Autres secteurs")} cap="offres" /> : <p className="co-empty">Aucune offre publiée.</p>}
          </article>
        );
        return (
          <>
            <section className="co-hello">
              <div>
                <h2>Bonjour, {moi?.prenom || moi?.nomComplet || "Coordinateur"}</h2>
                <p>{today} · {d.perimetre}</p>
              </div>
              <p className="co-hello__msg">
                {d.anneeCloturee ? "Vous consultez une année archivée." : total > 0 ? `Vous avez ${pluriel(total, "validation", "validations")} en attente.` : "Aucune validation en attente. Bien joué !"}
              </p>
            </section>

            <section className="co-tiles" aria-label="À traiter">
              {tiles.map((x, i) => (
                <Link key={x.label} to={`${BASE}/${x.to}`} className={`co-tile ${x.value > 0 && (!general || x.aFaire) ? "has-items" : ""}`} style={{ "--i": i }}>
                  <span className="co-tile__icon">{CI[x.icon]}</span>
                  <strong>{x.value}</strong>
                  <span className="co-tile__label">{x.label} <em>{x.sub}</em></span>
                  <span className="co-tile__go">{!d.anneeCloturee && (!general || x.aFaire) ? "Traiter" : "Consulter"} <i>{CI.arrow}</i></span>
                </Link>
              ))}
            </section>

            <section className="co-grid co-grid--hero">
              <article className="co-card co-card--dark">
                <header className="co-card__head">
                  <div>
                    <p className="co-eyebrow">Taux de placement</p>
                    <div className="co-bigstat">
                      <strong><Compteur valeur={d.tauxPlacement} decimales={1} suffixe=" %" /></strong>
                      <span className="co-trend"><i>{CI.trend}</i> {d.kpis.signees} / {d.kpis.etudiants} étudiants avec convention signée</span>
                    </div>
                  </div>
                  <span className="co-pill">{d.annee}</span>
                </header>
                {mois.length >= 2 ? (
                  <>
                    <p className="co-eyebrow" style={{ marginTop: "0.6rem" }}>Candidatures par mois</p>
                    <LineChart labels={mois.map((m) => m.label)} values={mois.map((m) => m.value)} unit="" max={maxMois} id={`lc-${d.anneeId}`} />
                  </>
                ) : (
                  <p className="co-empty" style={{ color: "#f3d6d6" }}>{d.anneeCloturee ? "Trop peu de candidatures cette année-là pour tracer leur évolution." : "Pas encore assez de candidatures pour tracer leur évolution."}</p>
                )}
                <ul className="co-kpis">
                  <li><strong><Compteur valeur={d.kpis.etudiants} /></strong><span>Étudiants</span></li>
                  <li><strong><Compteur valeur={d.kpis.entreprises} /></strong><span>Entreprises validées</span></li>
                  <li><strong><Compteur valeur={d.kpis.offres} /></strong><span>Offres publiées</span></li>
                  <li><strong><Compteur valeur={d.kpis.candidatures} /></strong><span>Candidatures</span></li>
                  <li><strong><Compteur valeur={d.kpis.conventions} /></strong><span>Conventions</span></li>
                </ul>
              </article>

              {/* Un coordinateur de filière n'a qu'une filière : son taux est déjà affiché à gauche */}
              {moi?.filiere ? secteurs : <article className="co-card">
                <header className="co-card__head"><h3>Placement par filière</h3><small>conventions signées / étudiants</small></header>
                <BarList
                  items={d.placementParFiliere.map((f) => ({ label: f.nom, value: f.taux, signees: f.signees, total: f.total }))}
                  max={100}
                  format={(v, it) => (it.total ? `${v.toLocaleString("fr-FR")} %` : "—")}
                  sub={(it) => (it.total ? `${it.signees} / ${it.total} étudiants avec convention signée` : "aucun étudiant inscrit cette année")}
                />
              </article>}
            </section>

            <section className={`co-grid ${moi?.filiere ? "co-grid--two" : "co-grid--three"}`}>
              {!moi?.filiere && secteurs}
              <article className="co-card">
                <header className="co-card__head"><h3>Offres par ville</h3></header>
                {d.repartitionVille.length ? <BarList items={regrouper(d.repartitionVille, 6, "Autres villes")} /> : <p className="co-empty">Aucune offre publiée.</p>}
              </article>
              <article className="co-card">
                <header className="co-card__head"><h3>Charge des encadrants</h3><small>maximum {d.chargeEncadrants[0]?.max ?? 8}</small></header>
                {d.chargeEncadrants.length ? (
                  <BarList items={d.chargeEncadrants.slice(0, 7).map((e) => ({ label: e.nom, value: e.charge, warn: e.charge >= e.max }))} max={d.chargeEncadrants[0]?.max || 8} format={(v) => `${v} / ${d.chargeEncadrants[0]?.max || 8}`} />
                ) : <p className="co-empty">Aucun enseignant.</p>}
              </article>
            </section>

            <section className="co-grid co-grid--two">
              <article className="co-card">
                <header className="co-card__head"><h3>Conventions en attente</h3><span className="co-count">{t.conventions}</span></header>
                {d.conventionsEnAttente.length === 0 ? (
                  <p className="co-empty">Aucune convention à valider.</p>
                ) : (
                  <ul className="co-list">
                    {d.conventionsEnAttente.map((c) => (
                      <li key={c.id}>
                        <span className="co-list__icon convention">{CI.file}</span>
                        <div><p>{c.titre} · {c.sousTitre}</p><small>Début du stage le {new Date(c.date).toLocaleDateString("fr-FR")}</small></div>
                      </li>
                    ))}
                  </ul>
                )}
              </article>
              <article className="co-card">
                <header className="co-card__head"><h3>Alertes</h3><span className="co-count">{d.alertes.length}</span></header>
                {d.alertes.length === 0 ? (
                  <p className="co-empty">Aucune alerte.</p>
                ) : (
                  <ParEtapes lignes={d.alertes} parPage={5}>{(affichees) => <ul className="co-list">
                    {affichees.map((a) => (
                      <li key={a.texte}>
                        <span className={`co-list__icon ${a.type}`}>{a.type === "convention" ? CI.file : CI.clock}</span>
                        <div><p>{a.texte}</p><small>{a.detail}</small></div>
                      </li>
                    ))}
                  </ul>}</ParEtapes>
                )}
              </article>
            </section>

            <article className="co-card">
              <header className="co-card__head"><h3>Exporter (CSV / Excel)</h3><span className="co-pill">{d.annee}{moi?.filiere ? ` · ${moi.filiere}` : ""}</span></header>
              <div className="co-exports">
                {EXPORTS.map((x) => (
                  <button key={x.id} type="button" className="co-btn co-btn--ghost" onClick={() => exporter(x.id)}>
                    <i>{CI.download}</i> {x.label}
                  </button>
                ))}
              </div>
              {element}
            </article>

            <article className="co-card">
              <header className="co-card__head"><h3>Activité récente</h3><Link to={`${BASE}/journal`} className="co-btn co-btn--ghost">Journal complet</Link></header>
              {d.activite.length === 0 ? <p className="co-empty">Aucune activité.</p> : (
                <ul className="co-timeline">
                  {d.activite.map((a, i) => (
                    <li key={i}><p>{a.texte}</p><small>{a.auteur} · {new Date(a.quand).toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" })}</small></li>
                  ))}
                </ul>
              )}
            </article>
          </>
        );
      }}
    </Chargement>
  );
}
