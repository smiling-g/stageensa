// Petits composants partagés par les espaces des 4 rôles (styles : Coordinator.css + Espace.css).
import { useCallback, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { CI } from "../coordinator/coordIcons";
import { api, getSession } from "../../services/api";
import { direNis } from "../../components/nis";
import { ecouterConfirmations } from "./confirmer";

/* ---------- formats ---------- */
export const fmtDate = (d) => (d ? new Date(d.length === 10 ? d + "T00:00" : d).toLocaleDateString("fr-FR") : "—");
export const fmtDateHeure = (d) =>
  d ? new Date(d).toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" }) : "—";
/** Note à la française : 15,2 (et non 15.2). */
export const fmtNote = (n) => (n == null ? "—" : Number(n).toLocaleString("fr-FR", { maximumFractionDigits: 2 }));
export const fmtTaille = (o) => (o > 1048576 ? `${(o / 1048576).toFixed(1)} Mo` : `${Math.ceil(o / 1024)} Ko`);
export const TYPES_OFFRE = { STAGE_INITIATION: "Stage d'initiation", STAGE_ETE: "Stage d'été", PFE: "PFE" };
export const DUREES = { STAGE_INITIATION: [1, 2], STAGE_ETE: [2, 3], PFE: [4, 6] }; // RG8

/* ---------- statuts (offre, candidature, convention, compte) ---------- */
const STATUTS = {
  BROUILLON: ["Brouillon", "draft"], EN_ATTENTE: ["En attente", "wait"], PUBLIEE: ["Publiée", "ok"],
  CLOTUREE: ["Clôturée", "draft"], REFUSEE: ["Refusée", "ko"], SOUMISE: ["Soumise", "wait"],
  EN_EXAMEN: ["En examen", "wait"], ENTRETIEN: ["Entretien", "info"], ACCEPTEE: ["Acceptée", "ok"],
  RETIREE: ["Retirée", "draft"], ANNULEE: ["Annulée", "draft"], EXPIREE: ["Expirée", "draft"],
  A_VALIDER: ["À valider", "wait"], VALIDEE: ["Validée", "ok"], SIGNEE: ["Signée", "ok"],
  VALIDE: ["Validé", "ok"], REFUSE: ["Refusé", "ko"], ACTIF: ["Actif", "ok"], INACTIF: ["Non actif", "ko"],
  CONFIRMEE: ["Confirmée", "ok"], SIGNATURE: ["Signature à vérifier", "wait"],
};
export function Statut({ s, label }) {
  const [txt, cls] = STATUTS[s] || [s, "draft"];
  return <span className={`co-status co-status--${cls}`}>{label || txt}</span>;
}
export const TypeOffre = ({ t }) => <span className={`co-type co-type--${t}`}>{TYPES_OFFRE[t] || t}</span>;

const ETAPES_CONVENTION = [["BROUILLON", "Brouillon"], ["A_VALIDER", "À valider"], ["VALIDEE", "Validée"], ["SIGNEE", "Signée"]];
/** Avancement d'une convention, du brouillon à la signature. */
export function EtapesConvention({ statut }) {
  const atteinte = ETAPES_CONVENTION.findIndex(([s]) => s === statut);
  // « Validée » et « Signée » sont des étapes obtenues (en vert) : une convention validée attend la signature (en rouge)
  const pos = statut === "VALIDEE" || statut === "SIGNEE" ? atteinte + 1 : atteinte;
  const faite = (i) => i < pos;
  return (
    <ol className="es-steps" aria-label="Avancement de la convention">
      {ETAPES_CONVENTION.map(([s, nom], i) => (
        <li key={s} className={`es-step ${faite(i) ? "is-done" : i === pos ? "is-now" : ""}`} aria-current={i === pos ? "step" : undefined}>
          <i aria-hidden="true">{faite(i) ? CI.check : i + 1}</i>
          {nom}
        </li>
      ))}
    </ol>
  );
}

/** « 1 offre », « 3 offres » : accorde le nom (et l'adjectif) avec le nombre. */
export const pluriel = (n, un, plusieurs) => `${n} ${n > 1 ? plusieurs : un}`;

/* ---------- animations ---------- */
/** Nombre qui défile de 0 à sa valeur (compteur animé). */
export function Compteur({ valeur, decimales = 0, suffixe = "" }) {
  const [n, setN] = useState(0);
  const cible = Number(valeur) || 0;
  useEffect(() => {
    if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return setN(cible);
    let raf;
    const debut = performance.now();
    const duree = 900;
    const pas = (t) => {
      const p = Math.min((t - debut) / duree, 1);
      setN(cible * (1 - Math.pow(1 - p, 3)));
      if (p < 1) raf = requestAnimationFrame(pas);
    };
    raf = requestAnimationFrame(pas);
    return () => cancelAnimationFrame(raf);
  }, [cible]);
  return <>{n.toLocaleString("fr-FR", { minimumFractionDigits: decimales, maximumFractionDigits: decimales })}{suffixe}</>;
}

/** Petite pluie de confettis pour célébrer une action réussie (stage confirmé, convention validée…). */
export function celebrer(x = window.innerWidth / 2, y = window.innerHeight / 3) {
  if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return;
  const couleurs = ["#b91f1f", "#e04b4b", "#f29a9a", "#ffd166", "#1f7a45", "#5a0c14"];
  for (let i = 0; i < 36; i++) {
    const c = document.createElement("span");
    c.className = "es-confetti";
    const angle = Math.random() * Math.PI * 2;
    const dist = 120 + Math.random() * 220;
    c.style.left = `${x}px`;
    c.style.top = `${y}px`;
    c.style.background = couleurs[i % couleurs.length];
    c.style.setProperty("--dx", `${Math.cos(angle) * dist}px`);
    c.style.setProperty("--dy", `${Math.sin(angle) * dist + 160}px`);
    c.style.setProperty("--r", `${Math.random() * 720 - 360}deg`);
    document.body.appendChild(c);
    setTimeout(() => c.remove(), 1200);
  }
}

/** Onde visuelle au clic sur tous les boutons de l'espace. */
export function ondeAuClic(e) {
  const b = e.target.closest?.(".co-btn");
  if (!b || b.disabled) return;
  const r = b.getBoundingClientRect();
  const o = document.createElement("span");
  o.className = "es-ripple";
  o.style.left = `${e.clientX - r.left}px`;
  o.style.top = `${e.clientY - r.top}px`;
  b.appendChild(o);
  setTimeout(() => o.remove(), 600);
}

/* ---------- valeurs ajoutées (hors cahier des charges) ---------- */
/** Compte à rebours vers une date (échéance) : « J-3 », « dans 5 h », « dépassé ». Mis à jour chaque minute. */
export function Rebours({ date, finDeJournee = true, prefixe = "" }) {
  const [maintenant, setMaintenant] = useState(() => Date.now());
  useEffect(() => {
    const t = setInterval(() => setMaintenant(Date.now()), 60000);
    return () => clearInterval(t);
  }, []);
  if (!date) return null;
  // Une date seule (AAAA-MM-JJ) vaut jusqu'à la fin de ce jour-là
  const cible = new Date(String(date).length <= 10 ? `${date}T${finDeJournee ? "23:59:59" : "00:00:00"}` : date).getTime();
  const reste = cible - maintenant;
  const heures = reste / 3600000;
  // Jours calendaires : le 25 vu le 22 donne J-3, quelle que soit l'heure
  const minuit = (t) => { const d = new Date(t); d.setHours(0, 0, 0, 0); return d.getTime(); };
  const jours = Math.round((minuit(cible) - minuit(maintenant)) / 86400000);
  let texte, niveau;
  if (reste <= 0) (texte = "dépassé"), (niveau = "passe");
  else if (heures < 1) (texte = `dans ${Math.max(1, Math.round(reste / 60000))} min`), (niveau = "urgent");
  else if (heures < 24) (texte = `dans ${Math.round(heures)} h`), (niveau = "urgent");
  else if (jours <= 0) (texte = "aujourd'hui"), (niveau = "urgent");
  else (texte = `J-${jours}`), (niveau = jours <= 3 ? "bientot" : "ok");
  return (
    <span className={`es-rebours es-rebours--${niveau}`} title={new Date(cible).toLocaleString("fr-FR")}>
      {CI.clock}
      {prefixe}{texte}
    </span>
  );
}

/** Part des compétences demandées par l'offre que l'étudiant possède (même calcul que le serveur). */
export function tauxCompatibilite(competenceIdsEtudiant, competencesOffre) {
  const demandees = (competencesOffre || []).map((c) => c.id ?? c);
  // Rien à comparer si l'offre ne demande rien ou si l'étudiant n'a pas encore renseigné ses compétences
  if (!demandees.length || !competenceIdsEtudiant?.length) return null;
  const possedees = new Set(competenceIdsEtudiant || []);
  return Math.round((100 * demandees.filter((id) => possedees.has(id)).length) / demandees.length);
}

/** Pastille circulaire du taux de compatibilité. */
export function Compatibilite({ taux, detail }) {
  if (taux == null) return null;
  const niveau = taux >= 70 ? "fort" : taux >= 40 ? "moyen" : "faible";
  return (
    <span className={`es-compat es-compat--${niveau}`} title={detail || "Part des compétences demandées que l'étudiant possède"} style={{ "--p": taux }}>
      <i><b>{taux}%</b></i>
      <span>compatible</span>
    </span>
  );
}

/** Bouton cœur des offres favorites. */
export function Coeur({ actif, onClick }) {
  return (
    <button type="button" className={`es-coeur ${actif ? "is-on" : ""}`} aria-pressed={actif} aria-label={actif ? "Retirer des favoris" : "Ajouter aux favoris"}
      title={actif ? "Retirer des favoris" : "Ajouter aux favoris"} onClick={(e) => (e.stopPropagation(), onClick())}>
      <svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true">
        <path d="M12 21s-7.5-4.6-9.6-9.2C1 8.6 3 5 6.6 5c2.1 0 3.6 1.2 5.4 3.2C13.8 6.2 15.3 5 17.4 5 21 5 23 8.6 21.6 11.8 19.5 16.4 12 21 12 21z" />
      </svg>
    </button>
  );
}

/* ---------- chargement des données ---------- */
// Référentiels et analyses lourdes : pas besoin de les redemander toutes les minutes
const FIXES = /^\/api\/(referentiel|plagiat|observatoire|parametres|suivi\/criteres)/;
const INTERVALLE = 60000;
// Dernières données reçues, pour réafficher aussitôt une page déjà visitée pendant que l'API répond.
// La clé contient le jeton : un autre compte ne voit jamais les données du précédent.
const memoire = new Map();
const cleMemoire = (chemin) => `${getSession()?.token} ${chemin}`;
function retenir(chemin, data) {
  const cle = cleMemoire(chemin);
  memoire.delete(cle);
  memoire.set(cle, data);
  if (memoire.size > 60) memoire.delete(memoire.keys().next().value);
}

/**
 * Charge une adresse de l'API. Les données restent à jour toutes seules : elles sont redemandées, sans
 * clignotement, quand on revient sur l'onglet et chaque minute (exemple : une offre qui vient d'être validée).
 */
export function useApi(chemin, deps = []) {
  const [etat, setEtat] = useState(() => ({ data: (chemin && memoire.get(cleMemoire(chemin))) ?? null, erreur: "", charge: true }));
  const demande = useRef(0); // une réponse en retard ne remplace jamais une plus récente
  const recharger = useCallback(async () => {
    const n = ++demande.current;
    if (!chemin) return setEtat({ data: null, erreur: "", charge: false });
    const connu = memoire.get(cleMemoire(chemin));
    setEtat((e) => ({ ...e, data: connu ?? e.data, charge: true }));
    try {
      const data = await api.get(chemin);
      retenir(chemin, data);
      if (n === demande.current) setEtat({ data, erreur: "", charge: false });
    } catch (err) {
      if (n === demande.current) setEtat({ data: null, erreur: err.message, charge: false });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [chemin, ...deps]);
  useEffect(() => {
    recharger();
  }, [recharger]);
  useEffect(() => {
    if (!chemin || FIXES.test(chemin)) return undefined;
    let dernier = Date.now();
    const actualiser = async () => {
      if (document.visibilityState !== "visible" || Date.now() - dernier < 5000) return;
      dernier = Date.now();
      const n = demande.current;
      try {
        const data = await api.get(chemin);
        retenir(chemin, data);
        // Rien de nouveau : on garde le même objet, la page ne se redessine pas
        if (n === demande.current) setEtat((e) => (JSON.stringify(e.data) === JSON.stringify(data) ? e : { data, erreur: "", charge: false }));
      } catch {
        /* coupure passagère : on garde les données affichées */
      }
    };
    const t = setInterval(actualiser, INTERVALLE);
    window.addEventListener("focus", actualiser);
    document.addEventListener("visibilitychange", actualiser);
    return () => {
      clearInterval(t);
      window.removeEventListener("focus", actualiser);
      document.removeEventListener("visibilitychange", actualiser);
    };
  }, [chemin]);
  return { ...etat, recharger };
}

export function Chargement({ etat, children }) {
  if (etat.charge && !etat.data)
    return (
      <div className="co-card es-skeleton" aria-busy="true" aria-label="Chargement">
        <span /><span /><span /><span />
      </div>
    );
  if (etat.erreur) return <p className="es-alert es-alert--ko">{etat.erreur}</p>;
  return children(etat.data);
}

/* ---------- message flottant ---------- */
export function useToast() {
  const [toast, setToast] = useState(null);
  const t = useRef();
  const montrer = useCallback((texte, ko = false) => {
    setToast({ texte, ko });
    clearTimeout(t.current);
    t.current = setTimeout(() => setToast(null), ko ? 6000 : 3800);
  }, []);
  useEffect(() => () => clearTimeout(t.current), []);
  const element = auPremierPlan(
    <div className={`co-toast ${toast ? "is-on" : ""} ${toast?.ko ? "es-toast--ko" : ""}`} role="status">
      <span>{toast?.ko ? CI.alert : CI.check}</span>
      {toast?.texte}
    </div>
  );
  /** Exécute une action de l'API et affiche le succès ou le message d'erreur du backend (règle de gestion). */
  const action = useCallback(
    async (fn, succes, fete = false) => {
      try {
        const r = await fn();
        if (succes) montrer(succes);
        if (fete) celebrer();
        if (succes) direNis({ geste: "joie" });
        return r ?? true;
      } catch (e) {
        montrer(e.message, true);
        // Nis explique pourquoi l'action est refusée
        direNis({ erreur: true, geste: "reflexion", texte: e.message, duree: 8000 });
        return false;
      }
    },
    [montrer]
  );
  return { montrer, action, element };
}

/* ---------- mise en page ---------- */
export function EnTete({ titre, sous, children }) {
  return (
    <section className="co-pagehead es-pagehead">
      <div>
        <h2>{titre}</h2>
        {sous && <p>{sous}</p>}
      </div>
      {children && <div className="es-pagehead__actions">{children}</div>}
    </section>
  );
}

export function Carte({ titre, extra, children, className = "" }) {
  return (
    <article className={`co-card ${className}`}>
      {titre && (
        <header className="co-card__head">
          <h3>{titre}</h3>
          {extra}
        </header>
      )}
      {children}
    </article>
  );
}

export function Filtres({ options, valeur, onChange, compte }) {
  return (
    <div className="co-filters" role="tablist">
      {options.map((o) => (
        <button key={o.id} role="tab" aria-selected={valeur === o.id} className={valeur === o.id ? "is-on" : ""} onClick={() => onChange(o.id)}>
          {o.label} {compte && <em>{compte(o.id)}</em>}
        </button>
      ))}
    </div>
  );
}

export function Recherche({ valeur, onChange, placeholder = "Rechercher…" }) {
  return (
    <label className="co-search">
      <span>{CI.search}</span>
      <input placeholder={placeholder} value={valeur} onChange={(e) => onChange(e.target.value)} />
    </label>
  );
}

/** Tableau cliquable : colonnes [{label, cell}] */
/** Sous une longue liste : combien de lignes sont affichées, et de quoi en voir plus. */
export function VoirPlus({ affichees, total, parPage = 10, onPlus, onMoins }) {
  if (total <= parPage) return null;
  const reste = total - affichees;
  return (
    <div className="es-plus">
      <span className="es-muted" role="status">1 à {affichees} sur {total}</span>
      {reste > 0 && <Bouton onClick={onPlus}>Afficher {Math.min(parPage, reste)} de plus</Bouton>}
      {affichees > parPage && <Bouton onClick={onMoins}>Revenir au début</Bouton>}
    </div>
  );
}

/**
 * Longue liste affichée par étapes : 10 lignes, puis 10 de plus à chaque clic.
 * La recherche, les filtres et les compteurs portent toujours sur la liste entière.
 * children : (lignes affichées) => contenu. parPage = 0 : tout afficher.
 */
export function ParEtapes({ lignes, parPage = 10, children }) {
  const [nombre, setNombre] = useState(parPage);
  const [total, setTotal] = useState(lignes.length);
  const debut = useRef(null);
  // Nouvelle recherche ou nouvel onglet : on repart du début (pas après l'ajout ou la suppression d'une seule ligne)
  if (lignes.length !== total) {
    setTotal(lignes.length);
    if (Math.abs(lignes.length - total) > 1) setNombre(parPage);
  }
  if (!parPage) return children(lignes);
  return (
    <>
      <span ref={debut} className="es-debut" />
      {children(lignes.slice(0, nombre))}
      <VoirPlus affichees={Math.min(nombre, lignes.length)} total={lignes.length} parPage={parPage} onPlus={() => setNombre(nombre + parPage)}
        onMoins={() => (setNombre(parPage), debut.current?.scrollIntoView({ block: "center" }))} />
    </>
  );
}

export function Tableau({ lignes, vide = "Aucun élément.", parPage = 10, ...reste }) {
  if (!lignes?.length) return <p className="co-empty co-empty--big">{vide}</p>;
  return <ParEtapes lignes={lignes} parPage={parPage}>{(affichees) => <Grille lignes={affichees} {...reste} />}</ParEtapes>;
}

function Grille({ colonnes, lignes, selection, onSelect, compact = false }) {
  return (
    <div className="co-tablewrap">
      <table className={`co-table ${compact ? "co-table--compact" : ""}`}>
        <thead>
          <tr>{colonnes.map((c) => <th key={c.label}>{c.label}</th>)}</tr>
        </thead>
        <tbody>
          {lignes.map((r, i) => (
            <tr
              style={{ "--r": i % 10, ...(onSelect ? {} : { cursor: "default" }) }}
              key={r.id ?? r.conventionId ?? r.cle}
              className={selection != null && (r.id ?? r.conventionId) === selection ? "is-selected" : ""}
              onClick={onSelect ? () => onSelect(r) : undefined}
              tabIndex={onSelect ? 0 : undefined}
              onKeyDown={onSelect ? (e) => e.key === "Enter" && onSelect(r) : undefined}
            >
              {colonnes.map((c) => <td key={c.label}>{c.cell(r)}</td>)}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

/** Tableau + panneau de détail à droite (même disposition que l'écran de validations). */
export function Maitre({ tableau, detail, ouvert, onFermer, icone = "file", vide = "Sélectionnez une ligne pour voir le détail et agir." }) {
  return (
    <div className="co-split">
      <div className="co-card co-tablecard">{tableau}</div>
      <div className={`co-sheet-wrap ${ouvert ? "is-open" : ""}`}>
        <div className="co-sheet-overlay" onClick={onFermer} />
        <aside className="co-sheet co-card" aria-live="polite">
          {ouvert ? (
            detail
          ) : (
            <div className="co-sheet__empty">
              <span>{CI[icone]}</span>
              <p>{vide}</p>
            </div>
          )}
        </aside>
      </div>
    </div>
  );
}

export function Fiche({ statut, titre, onFermer, lignes, children }) {
  return (
    <>
      <header className="co-sheet__head">
        <div>
          {statut}
          <h3>{titre}</h3>
        </div>
        <button className="co-x" onClick={onFermer} aria-label="Fermer">{CI.x}</button>
      </header>
      {lignes && (
        <dl className="co-dl">
          {lignes.filter(Boolean).map(([k, v]) => (
            <div key={k}>
              <dt>{k}</dt>
              <dd>{v == null || v === "" ? "—" : v}</dd>
            </div>
          ))}
        </dl>
      )}
      {children}
    </>
  );
}

/** Un bouton dont l'action attend le serveur est bloqué pendant l'envoi : un double clic n'envoie pas deux fois. */
export function Bouton({ variante = "ghost", icone, children, onClick, disabled, ...props }) {
  const [envoi, setEnvoi] = useState(false);
  const monte = useRef(true);
  useEffect(() => {
    monte.current = true;
    return () => { monte.current = false; };
  }, []);
  const cliquer = onClick && (async (e) => {
    if (envoi) return;
    const r = onClick(e);
    if (typeof r?.then !== "function") return;
    setEnvoi(true);
    try {
      await r;
    } finally {
      if (monte.current) setEnvoi(false);
    }
  });
  return (
    <button type="button" className={`co-btn co-btn--${variante}`} {...props} onClick={cliquer} disabled={disabled || envoi} aria-busy={envoi || undefined}>
      {icone && CI[icone]} {children}
    </button>
  );
}

/** Bouton qui ouvre un PDF protégé par le jeton. */
/** Les deux versions d'un document officiel : signée et cachetée en ligne, ou vierge à imprimer. */
export function VersionsPdf({ titre, chemin, onErreur, children }) {
  return (
    <div className="es-versions">
      {titre && <strong>{titre}</strong>}
      <BoutonPdf chemin={chemin} onErreur={onErreur}>Version électronique</BoutonPdf>
      <BoutonPdf chemin={`${chemin}?vierge=true`} onErreur={onErreur}>À imprimer, sans cachet</BoutonPdf>
      {children}
    </div>
  );
}

export function BoutonPdf({ chemin, nom, children, onErreur }) {
  const [charge, setCharge] = useState(false);
  return (
    <Bouton
      icone="file"
      disabled={charge}
      onClick={async () => {
        setCharge(true);
        try {
          await api.ouvrir(chemin, nom);
        } catch (e) {
          if (onErreur) onErreur(e.message);
          else direNis({ erreur: true, geste: "reflexion", texte: e.message, duree: 8000 });
        } finally {
          setCharge(false);
        }
      }}
    >
      {charge ? "Ouverture…" : children}
    </Bouton>
  );
}

/** Saisie d'un motif obligatoire (RG9, RG19, RG26, RG43…) puis confirmation. */
export function Motif({ libelle = "Motif du refus", obligatoire = true, bouton = "Confirmer le refus", onValider, onAnnuler }) {
  const [motif, setMotif] = useState("");
  const [erreur, setErreur] = useState("");
  return (
    <div className="co-reason">
      <label>
        {libelle} <em>{obligatoire ? "obligatoire" : "facultatif"}</em>
      </label>
      <textarea rows={3} autoFocus value={motif} onChange={(e) => (setMotif(e.target.value), setErreur(""))} placeholder="Expliquez la raison…" />
      {erreur && <span className="co-error">{erreur}</span>}
      <div className="co-actions__row">
        <Bouton
          variante="danger"
          onClick={() => (obligatoire && !motif.trim() ? setErreur("Le motif est obligatoire.") : onValider(motif.trim()))}
        >
          {bouton}
        </Bouton>
        <Bouton onClick={onAnnuler}>Annuler</Bouton>
      </div>
    </div>
  );
}

/* ---------- formulaires ---------- */
/** `groupe` : plusieurs cases dans le champ ; sans lui, cliquer sur le titre cocherait la première. */
export function Champ({ label, aide, erreur, children, large, groupe }) {
  const Balise = groupe ? "div" : "label";
  return (
    <Balise role={groupe ? "group" : undefined} aria-label={groupe ? label : undefined} className={`es-field ${large ? "es-field--wide" : ""}`}>
      <span className="es-field__label">{label}</span>
      {children}
      {aide && !erreur && <small className="es-field__help">{aide}</small>}
      {erreur && <small className="co-error">{erreur}</small>}
    </Balise>
  );
}

export function Fenetre({ titre, onFermer, children, pied, large }) {
  useEffect(() => {
    const f = (e) => e.key === "Escape" && onFermer();
    window.addEventListener("keydown", f);
    return () => window.removeEventListener("keydown", f);
  }, [onFermer]);
  return auPremierPlan(
    <div className="es-modal" role="dialog" aria-modal="true" aria-label={titre}>
      <div className="es-modal__overlay" onClick={onFermer} />
      <div className={`es-modal__box ${large ? "es-modal__box--large" : ""}`}>
        <header className="co-sheet__head">
          <h3>{titre}</h3>
          <button className="co-x" onClick={onFermer} aria-label="Fermer">{CI.x}</button>
        </header>
        <div className="es-modal__body">{children}</div>
        {pied && <footer className="es-modal__foot">{pied}</footer>}
      </div>
    </div>
  );
}

/** Affiche les demandes de confirmation (voir confirmer.js). À placer une fois dans l'espace. */
export function Confirmations() {
  const [demande, setDemande] = useState(null);
  useEffect(() => ecouterConfirmations(setDemande), []);
  if (!demande) return null;
  const fermer = (ok) => {
    demande.resoudre(ok);
    setDemande(null);
  };
  return (
    <Fenetre
      titre={demande.titre}
      onFermer={() => fermer(false)}
      pied={
        <>
          <Bouton onClick={() => fermer(false)}>Annuler</Bouton>
          <Bouton variante={demande.danger ? "danger" : "primary"} onClick={() => fermer(true)}>{demande.libelle}</Bouton>
        </>
      }
    >
      <p>{demande.message}</p>
    </Fenetre>
  );
}

export function Vide({ children }) {
  return <p className="co-empty">{children}</p>;
}

/** Affiche une fenêtre ou un message au premier plan de l'espace, hors des cartes :
 *  une carte en 3D (transform) enfermerait sinon l'élément « fixed » et le cacherait. */
function auPremierPlan(noeud) {
  if (typeof document === "undefined") return noeud;
  return createPortal(noeud, document.querySelector(".coord") || document.body);
}

/** Tuile chiffrée du tableau de bord. */
export function Tuile({ icone, valeur, label, sous, to, i = 0, Lien }) {
  const contenu = (
    <>
      <span className="co-tile__icon">{CI[icone]}</span>
      <strong><Compteur valeur={valeur} /></strong>
      <span className="co-tile__label">
        {label} {sous && <em>{sous}</em>}
      </span>
      {to && (
        <span className="co-tile__go">
          Voir <i>{CI.arrow}</i>
        </span>
      )}
    </>
  );
  return to ? (
    <Lien to={to} className={`co-tile ${valeur > 0 ? "has-items" : ""}`} style={{ "--i": i }}>
      {contenu}
    </Lien>
  ) : (
    <div className={`co-tile ${valeur > 0 ? "has-items" : ""}`} style={{ "--i": i }}>
      {contenu}
    </div>
  );
}

/** Liste des échéances (F7.2). */
export function Echeances({ items }) {
  if (!items?.length) return <Vide>Aucune échéance à venir.</Vide>;
  return (
    <ParEtapes lignes={items}>{(affichees) => <ul className="co-list">
      {affichees.map((e, i) => (
        <li key={i}>
          <span className={`co-list__icon ${e.libelle.includes("RETARD") ? "rapport" : "convention"}`}>
            {e.type === "SOUTENANCE" || e.type === "ENTRETIEN" ? CI.calendar : e.type === "RAPPORT" ? CI.clock : CI.file}
          </span>
          <div>
            <p>{e.libelle}</p>
            <small>{fmtDate(e.date)} {!e.libelle.includes("RETARD") && <Rebours date={e.date} />}</small>
          </div>
        </li>
      ))}
    </ul>}</ParEtapes>
  );
}
