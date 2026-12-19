import { useEffect, useMemo, useRef, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { CI } from "./coordIcons";

const TYPE_LABELS = { STAGE_INITIATION: "Stage d'initiation", STAGE_ETE: "Stage d'été", PFE: "PFE" };
const STATUS = {
  EN_ATTENTE: { label: "En attente", cls: "wait" },
  VALIDEE: { label: "Validée", cls: "ok" },
  REFUSEE: { label: "Refusée", cls: "ko" },
};
const money = (v) => (v ? `${v.toLocaleString("fr-FR")} MAD / mois` : "Non rémunéré");

const TYPES = {
  comptes: {
    title: "Comptes entreprises",
    subtitle: "Une entreprise validée peut publier des offres (RG3).",
    reasonRequired: false,
    search: (r) => [r.nom, r.email, r.responsable, r.ville].join(" "),
    columns: [
      { label: "Entreprise", cell: (r) => (<><strong>{r.nom}</strong><small>{r.email}</small></>) },
      { label: "Secteur", cell: (r) => r.secteur },
      { label: "Ville", cell: (r) => r.ville },
      { label: "Inscription", cell: (r) => r.date },
    ],
    heading: (r) => r.nom,
    detail: (r) => [
      ["Raison sociale", r.nom],
      ["Secteur", r.secteur],
      ["Ville", r.ville],
      ["Responsable", r.responsable],
      ["E-mail", r.email],
      ["Inscrit le", r.date],
    ],
    ok: "Compte validé : l'entreprise peut publier des offres.",
    ko: "Compte refusé : l'entreprise est notifiée.",
  },
  offres: {
    title: "Offres de stage et de PFE",
    subtitle: "Un refus exige un motif visible de l'entreprise (RG9).",
    reasonRequired: true,
    search: (r) => [r.titre, r.entreprise, r.ville, r.competences].join(" "),
    columns: [
      { label: "Offre", cell: (r) => (<><strong>{r.titre}</strong><small>{r.entreprise}</small></>) },
      { label: "Type", cell: (r) => <span className={`co-type co-type--${r.type}`}>{TYPE_LABELS[r.type]}</span> },
      { label: "Durée", cell: (r) => r.duree },
      { label: "Places", cell: (r) => r.places },
      { label: "Date limite", cell: (r) => r.limite },
    ],
    heading: (r) => r.titre,
    detail: (r) => [
      ["Entreprise", r.entreprise],
      ["Type", TYPE_LABELS[r.type]],
      ["Durée", r.duree],
      ["Période", r.dates],
      ["Lieu", r.ville],
      ["Places", r.places],
      ["Date limite", r.limite],
      ["Filières", r.filieres],
      ["Compétences", r.competences],
    ],
    ok: "Offre validée : elle est maintenant visible des étudiants.",
    ko: "Offre refusée : l'entreprise peut la corriger et la soumettre à nouveau.",
  },
  conventions: {
    title: "Conventions de stage",
    subtitle: "À la validation, le PDF est généré avec un numéro unique (RG30).",
    reasonRequired: true,
    search: (r) => [r.numero, r.etudiant, r.entreprise, r.sujet].join(" "),
    columns: [
      { label: "Convention", cell: (r) => (<><strong>{r.numero || "N° attribué à la validation"}</strong><small>{r.etudiant} → {r.entreprise}</small></>) },
      { label: "Sujet", cell: (r) => <span className="co-clamp">{r.sujet}</span> },
      { label: "Type", cell: (r) => <span className={`co-type co-type--${r.type}`}>{TYPE_LABELS[r.type]}</span> },
      { label: "Période", cell: (r) => r.periode.split(" → ")[0] },
    ],
    heading: (r) => `${r.etudiant} · ${r.entreprise}`,
    detail: (r) => [
      ["N° de convention", r.numero || "Attribué à la validation"],
      ["Étudiant", r.etudiant],
      ["Entreprise", r.entreprise],
      ["Tuteur", r.tuteur],
      ["Type", TYPE_LABELS[r.type]],
      ["Période", r.periode],
      ["Sujet", r.sujet],
      ["Gratification", money(r.gratification)],
    ],
    ok: "Convention validée : le PDF a été généré.",
    ko: "Convention refusée : l'entreprise et l'étudiant sont notifiés.",
  },
};

const FILTERS = [
  { id: "EN_ATTENTE", label: "En attente" },
  { id: "VALIDEE", label: "Validées" },
  { id: "REFUSEE", label: "Refusées" },
  { id: "ALL", label: "Toutes" },
];

export default function Validations({ type }) {
  const cfg = TYPES[type];
  const { rows, decide, readOnly } = useOutletContext();
  const list = rows[type];

  const [filter, setFilter] = useState("EN_ATTENTE");
  const [query, setQuery] = useState("");
  const [selectedId, setSelectedId] = useState(null);
  const [refusing, setRefusing] = useState(false);
  const [reason, setReason] = useState("");
  const [reasonError, setReasonError] = useState("");
  const [toast, setToast] = useState("");
  const timer = useRef(null);

  // on repart de zéro quand on change d'écran
  useEffect(() => {
    setFilter("EN_ATTENTE");
    setQuery("");
    setSelectedId(null);
    setRefusing(false);
    setReason("");
    setReasonError("");
  }, [type]);

  useEffect(() => () => clearTimeout(timer.current), []);

  const counts = useMemo(() => {
    const c = { ALL: list.length, EN_ATTENTE: 0, VALIDEE: 0, REFUSEE: 0 };
    list.forEach((r) => (c[r.status] += 1));
    return c;
  }, [list]);

  const shown = list.filter(
    (r) =>
      (filter === "ALL" || r.status === filter) &&
      cfg.search(r).toLowerCase().includes(query.trim().toLowerCase())
  );
  const selected = list.find((r) => r.id === selectedId) || null;

  const select = (id) => {
    setSelectedId(id);
    setRefusing(false);
    setReason("");
    setReasonError("");
  };

  const notify = (msg) => {
    setToast(msg);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setToast(""), 3800);
  };

  const approve = () => {
    decide(type, selected.id, "VALIDEE", "");
    notify(cfg.ok);
  };
  const confirmRefuse = () => {
    if (cfg.reasonRequired && !reason.trim()) {
      setReasonError("Le motif du refus est obligatoire.");
      return;
    }
    decide(type, selected.id, "REFUSEE", reason.trim());
    setRefusing(false);
    setReason("");
    notify(cfg.ko);
  };

  return (
    <>
      <section className="co-pagehead">
        <div>
          <h2>{cfg.title}</h2>
          <p>{cfg.subtitle}</p>
        </div>
      </section>

      <div className="co-toolbar">
        <div className="co-filters" role="tablist">
          {FILTERS.map((f) => (
            <button
              key={f.id}
              role="tab"
              aria-selected={filter === f.id}
              className={filter === f.id ? "is-on" : ""}
              onClick={() => setFilter(f.id)}
            >
              {f.label} <em>{counts[f.id]}</em>
            </button>
          ))}
        </div>
        <label className="co-search">
          <span>{CI.search}</span>
          <input placeholder="Rechercher…" value={query} onChange={(e) => setQuery(e.target.value)} />
        </label>
      </div>

      <div className="co-split">
        {/* ----- Tableau ----- */}
        <div className="co-card co-tablecard">
          {shown.length === 0 ? (
            <p className="co-empty co-empty--big">Aucun élément dans cette vue.</p>
          ) : (
            <div className="co-tablewrap">
              <table className="co-table">
                <thead>
                  <tr>
                    {cfg.columns.map((c) => (
                      <th key={c.label}>{c.label}</th>
                    ))}
                    <th>Statut</th>
                  </tr>
                </thead>
                <tbody>
                  {shown.map((r) => (
                    <tr
                      key={r.id}
                      className={r.id === selectedId ? "is-selected" : ""}
                      onClick={() => select(r.id)}
                      tabIndex={0}
                      onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && (e.preventDefault(), select(r.id))}
                    >
                      {cfg.columns.map((c) => (
                        <td key={c.label}>{c.cell(r)}</td>
                      ))}
                      <td>
                        <span className={`co-status co-status--${STATUS[r.status].cls}`}>{STATUS[r.status].label}</span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        {/* ----- Panneau de détail ----- */}
        <div className={`co-sheet-wrap ${selected ? "is-open" : ""}`}>
          <div className="co-sheet-overlay" onClick={() => setSelectedId(null)} />
          <aside className="co-sheet co-card" aria-live="polite">
            {!selected ? (
              <div className="co-sheet__empty">
                <span>{CI[type === "comptes" ? "building" : type === "offres" ? "offer" : "file"]}</span>
                <p>Sélectionnez une ligne pour voir le détail et agir.</p>
              </div>
            ) : (
              <>
                <header className="co-sheet__head">
                  <div>
                    <span className={`co-status co-status--${STATUS[selected.status].cls}`}>{STATUS[selected.status].label}</span>
                    <h3>{cfg.heading(selected)}</h3>
                  </div>
                  <button className="co-x" onClick={() => setSelectedId(null)} aria-label="Fermer">
                    {CI.x}
                  </button>
                </header>

                <dl className="co-dl">
                  {cfg.detail(selected).map(([k, v]) => (
                    <div key={k}>
                      <dt>{k}</dt>
                      <dd>{v}</dd>
                    </div>
                  ))}
                </dl>

                {type === "conventions" && selected.status === "VALIDEE" && (
                  <button className="co-btn co-btn--ghost co-pdf" type="button" disabled title="Disponible avec le backend">
                    {CI.file} Télécharger le PDF {selected.numero} (démo)
                  </button>
                )}

                {selected.history.length > 0 && (
                  <div className="co-history">
                    <h4>Historique</h4>
                    <ul>
                      {selected.history.map((h, i) => (
                        <li key={i}>
                          <strong>{h.action}</strong> par {h.qui} · {h.quand}
                          {h.motif && <p>« {h.motif} »</p>}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}

                {selected.status === "EN_ATTENTE" && !readOnly && (
                  <footer className="co-actions">
                    {refusing ? (
                      <div className="co-reason">
                        <label htmlFor="motif">
                          Motif du refus {cfg.reasonRequired ? <em>obligatoire</em> : <em>facultatif</em>}
                        </label>
                        <textarea
                          id="motif"
                          rows={3}
                          autoFocus
                          placeholder="Expliquez la raison du refus…"
                          value={reason}
                          onChange={(e) => {
                            setReason(e.target.value);
                            setReasonError("");
                          }}
                        />
                        {reasonError && <span className="co-error">{reasonError}</span>}
                        <div className="co-actions__row">
                          <button className="co-btn co-btn--danger" onClick={confirmRefuse}>
                            Confirmer le refus
                          </button>
                          <button className="co-btn co-btn--ghost" onClick={() => setRefusing(false)}>
                            Annuler
                          </button>
                        </div>
                      </div>
                    ) : (
                      <div className="co-actions__row">
                        <button className="co-btn co-btn--primary" onClick={approve}>
                          {CI.check} Valider
                        </button>
                        <button className="co-btn co-btn--ghost" onClick={() => setRefusing(true)}>
                          Refuser
                        </button>
                      </div>
                    )}
                  </footer>
                )}
                {readOnly && selected.status === "EN_ATTENTE" && (
                  <p className="co-readonly">Année archivée : aucune action possible.</p>
                )}
              </>
            )}
          </aside>
        </div>
      </div>

      <div className={`co-toast ${toast ? "is-on" : ""}`} role="status">
        <span>{CI.check}</span>
        {toast}
      </div>
    </>
  );
}