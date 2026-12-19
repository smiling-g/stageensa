import { Link, useOutletContext } from "react-router-dom";
import { CI } from "./coordIcons";
import { BarList, Donut, LineChart } from "./Charts";
import { DASHBOARD } from "../../services/coordinatorData";

const BASE = "/espace/coordinateur";

export default function Dashboard() {
  const { year, pending, readOnly } = useOutletContext();
  const d = DASHBOARD[year];
  const today = new Date().toLocaleDateString("fr-FR", { weekday: "long", day: "numeric", month: "long", year: "numeric" });

  const tiles = [
    { label: "Comptes entreprises", sub: "à valider", value: pending.comptes, to: "comptes", icon: "building" },
    { label: "Offres", sub: "à valider", value: pending.offres, to: "offres", icon: "offer" },
    { label: "Conventions", sub: "à valider", value: pending.conventions, to: "conventions", icon: "file" },
    { label: "Stages", sub: "sans encadrant", value: d.sansEncadrant, to: "encadrement", icon: "supervise" },
    { label: "Soutenances", sub: "à planifier", value: d.soutenances, to: "soutenances", icon: "calendar" },
  ];

  return (
    <>
      <section className="co-hello">
        <div>
          <h2>Bonjour, Coordinateur</h2>
          <p>{today}</p>
        </div>
        <p className="co-hello__msg">
          {readOnly
            ? "Vous consultez une année archivée."
            : pending.comptes + pending.offres + pending.conventions > 0
              ? `Vous avez ${pending.comptes + pending.offres + pending.conventions} validations en attente.`
              : "Aucune validation en attente. Bien joué !"}
        </p>
      </section>

      {/* ----- À traiter ----- */}
      <section className="co-tiles" aria-label="À traiter">
        {tiles.map((t, i) => (
          <Link
            key={t.label}
            to={`${BASE}/${t.to}`}
            className={`co-tile ${t.value > 0 ? "has-items" : ""}`}
            style={{ "--i": i }}
          >
            <span className="co-tile__icon">{CI[t.icon]}</span>
            <strong>{t.value}</strong>
            <span className="co-tile__label">
              {t.label} <em>{t.sub}</em>
            </span>
            <span className="co-tile__go">
              Traiter <i>{CI.arrow}</i>
            </span>
          </Link>
        ))}
      </section>

      {/* ----- Taux de placement ----- */}
      <section className="co-grid co-grid--hero">
        <article className="co-card co-card--dark">
          <header className="co-card__head">
            <div>
              <p className="co-eyebrow">Taux de placement</p>
              <div className="co-bigstat">
                <strong>{d.placement}%</strong>
                <span className="co-trend">
                  <i>{CI.trend}</i> étudiants avec convention signée
                </span>
              </div>
            </div>
            <span className="co-pill">{year}</span>
          </header>

          <LineChart labels={d.evolution.labels} values={d.evolution.values} id={`lc-${year}`} />

          <ul className="co-kpis">
            <li><strong>{d.kpis.etudiants}</strong><span>Étudiants</span></li>
            <li><strong>{d.kpis.entreprises}</strong><span>Entreprises</span></li>
            <li><strong>{d.kpis.offres}</strong><span>Offres publiées</span></li>
            <li><strong>{d.kpis.conventions}</strong><span>Conventions</span></li>
          </ul>
        </article>

        <article className="co-card">
          <header className="co-card__head">
            <h3>Placement par filière</h3>
          </header>
          <BarList
            items={d.filieres.map((f) => ({ label: f.nom, value: f.taux, signees: f.signees, total: f.total }))}
            max={100}
            format={(v) => `${v}%`}
            sub={(it) => `${it.signees} / ${it.total} étudiants avec convention signée`}
          />
        </article>
      </section>

      {/* ----- Répartitions ----- */}
      <section className="co-grid co-grid--three">
        <article className="co-card">
          <header className="co-card__head">
            <h3>Répartition par secteur</h3>
          </header>
          <Donut items={d.secteurs} />
        </article>

        <article className="co-card">
          <header className="co-card__head">
            <h3>Offres par ville</h3>
          </header>
          <BarList items={d.villes} />
        </article>

        <article className="co-card">
          <header className="co-card__head">
            <h3>Charge des encadrants</h3>
            <small>maximum 8 étudiants</small>
          </header>
          <BarList
            items={d.encadrants.map((e) => ({ label: e.nom, value: e.charge, warn: e.charge >= 8 }))}
            max={8}
            format={(v) => `${v} / 8`}
          />
        </article>
      </section>

      {/* ----- Alertes + activité ----- */}
      <section className="co-grid co-grid--two">
        <article className="co-card">
          <header className="co-card__head">
            <h3>Alertes</h3>
            <span className="co-count">{d.alertes.length}</span>
          </header>
          {d.alertes.length === 0 ? (
            <p className="co-empty">Aucune alerte pour cette année.</p>
          ) : (
            <ul className="co-list">
              {d.alertes.map((a) => (
                <li key={a.texte}>
                  <span className={`co-list__icon ${a.type}`}>{a.type === "convention" ? CI.file : CI.clock}</span>
                  <div>
                    <p>{a.texte}</p>
                    <small>{a.delai}</small>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </article>

        <article className="co-card">
          <header className="co-card__head">
            <h3>Activité récente</h3>
          </header>
          <ul className="co-timeline">
            {d.activite.map((a) => (
              <li key={a.texte}>
                <p>{a.texte}</p>
                <small>{a.quand}</small>
              </li>
            ))}
          </ul>
        </article>
      </section>
    </>
  );
}