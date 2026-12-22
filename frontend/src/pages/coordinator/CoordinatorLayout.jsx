import { useCallback, useMemo, useState } from "react";
import { Link, NavLink, Outlet, useLocation } from "react-router-dom";
import Logo from "../home/Logo";
import { CI } from "./coordIcons";
import { CURRENT_YEAR, INITIAL_ROWS, YEARS } from "../../services/coordinatorData";
import "./Coordinator.css";

const BASE = "/espace/coordinateur";

const NAV = [
  { group: "Pilotage", items: [{ to: BASE, label: "Tableau de bord", icon: "dash", end: true }] },
  {
    group: "Validations",
    items: [
      { to: `${BASE}/comptes`, label: "Comptes entreprises", icon: "building", badge: "comptes" },
      { to: `${BASE}/offres`, label: "Offres", icon: "offer", badge: "offres" },
      { to: `${BASE}/conventions`, label: "Conventions", icon: "file", badge: "conventions" },
    ],
  },
  {
    group: "Suivi",
    items: [
      { to: `${BASE}/encadrement`, label: "Encadrement", icon: "supervise", soon: true },
      { to: `${BASE}/soutenances`, label: "Soutenances", icon: "calendar", soon: true },
    ],
  },
  {
    group: "Gestion",
    items: [
      { to: `${BASE}/etudiants`, label: "Étudiants", icon: "student", soon: true },
      { to: `${BASE}/enseignants`, label: "Enseignants", icon: "teacher", soon: true },
      { to: `${BASE}/parametres`, label: "Paramètres", icon: "settings", soon: true },
      { to: `${BASE}/journal`, label: "Journal", icon: "log", soon: true },
    ],
  },
];

const ALL_ITEMS = NAV.flatMap((g) => g.items);

export function ComingSoon() {
  const { pathname } = useLocation();
  const item = ALL_ITEMS.find((i) => i.to === pathname);
  return (
    <div className="co-soon">
      <span className="co-soon__icon">{item ? CI[item.icon] : CI.clock}</span>
      <h2>{item ? item.label : "Page introuvable"}</h2>
      <p>Cet écran sera construit prochainement.</p>
      <Link className="co-btn co-btn--primary" to={BASE}>
        Retour au tableau de bord
      </Link>
    </div>
  );
}

export default function CoordinatorLayout() {
  const { pathname } = useLocation();
  const [year, setYear] = useState(CURRENT_YEAR);
  const [rows, setRows] = useState(INITIAL_ROWS);
  const [menuOpen, setMenuOpen] = useState(false);

  const readOnly = year !== CURRENT_YEAR; // année archivée (RG48)

  const pending = useMemo(
    () => ({
      comptes: readOnly ? 0 : rows.comptes.filter((r) => r.status === "EN_ATTENTE").length,
      offres: readOnly ? 0 : rows.offres.filter((r) => r.status === "EN_ATTENTE").length,
      conventions: readOnly ? 0 : rows.conventions.filter((r) => r.status === "EN_ATTENTE").length,
    }),
    [rows, readOnly]
  );

  // Valider / refuser : historisé avec qui, quand, motif (RG45)
  const decide = useCallback((type, id, decision, motif = "") => {
    setRows((prev) => {
      const maxNum = Math.max(
        40,
        ...prev.conventions.map((c) => parseInt((c.numero || "").split("-").pop(), 10) || 0)
      );
      return {
        ...prev,
        [type]: prev[type].map((r) => {
          if (r.id !== id) return r;
          const entry = {
            qui: "Coordinateur",
            quand: new Date().toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" }),
            action: decision === "VALIDEE" ? "Validée" : "Refusée",
            motif,
          };
          const next = { ...r, status: decision, history: [entry, ...(r.history || [])] };
          // numéro unique de la forme CONV-ANNEE-NNNN (RG30)
          if (type === "conventions" && decision === "VALIDEE") {
            next.numero = `CONV-2026-${String(maxNum + 1).padStart(4, "0")}`;
          }
          return next;
        }),
      };
    });
  }, []);

  const current = ALL_ITEMS.find((i) => i.to === pathname);

  return (
    <div className="coord">
      <div className={`co-overlay ${menuOpen ? "is-on" : ""}`} onClick={() => setMenuOpen(false)} />

      {/* ===== Barre latérale ===== */}
      <aside className={`co-side ${menuOpen ? "is-open" : ""}`}>
        <Link to="/" className="co-brand" aria-label="Stage-NI-ENSAKH, accueil">
          <Logo height={38} />
          <span>
            <strong>Stage-NI-ENSAKH</strong>
            <small>Espace Coordinateur</small>
          </span>
        </Link>

        <nav className="co-nav" aria-label="Navigation coordinateur">
          {NAV.map((g) => (
            <div key={g.group} className="co-nav__group">
              <p>{g.group}</p>
              {g.items.map((it) => (
                <NavLink
                  key={it.to}
                  to={it.to}
                  end={it.end}
                  className={({ isActive }) => `co-link ${isActive ? "is-active" : ""}`}
                  onClick={() => setMenuOpen(false)}
                >
                  <span className="co-link__icon">{CI[it.icon]}</span>
                  <span className="co-link__label">{it.label}</span>
                  {it.badge && pending[it.badge] > 0 && <em className="co-badge">{pending[it.badge]}</em>}
                  {it.soon && <em className="co-soon-tag">bientôt</em>}
                </NavLink>
              ))}
            </div>
          ))}
        </nav>

        <div className="co-user">
          <span className="co-avatar">C</span>
          <div>
            <strong>Coordinateur</strong>
            <small>Filière IID</small>
          </div>
          <Link to="/login?role=coordinateur" className="co-logout" aria-label="Se déconnecter">
            {CI.logout}
          </Link>
        </div>
      </aside>

      {/* ===== Contenu ===== */}
      <div className="co-main">
        <header className="co-top">
          <button className="co-burger" onClick={() => setMenuOpen(true)} aria-label="Ouvrir le menu">
            {CI.menu}
          </button>
          <div className="co-top__title">
            <h1>{current ? current.label : "Tableau de bord"}</h1>
            <small>Espace Coordinateur</small>
          </div>

          <div className="co-year" role="group" aria-label="Année universitaire">
            {YEARS.map((y) => (
              <button key={y} className={y === year ? "is-on" : ""} onClick={() => setYear(y)}>
                {y}
              </button>
            ))}
          </div>

          <button className="co-icon-btn" aria-label="Notifications">
            {CI.bell}
            {pending.comptes + pending.offres + pending.conventions > 0 && <i />}
          </button>
        </header>

        {readOnly && (
          <div className="co-banner" role="status">
            <span>{CI.lock}</span>
            Année {year} clôturée : données archivées, consultation en lecture seule.
          </div>
        )}

        <main className="co-content">
          <Outlet context={{ year, rows, decide, pending, readOnly }} />
        </main>
      </div>
    </div>
  );
}