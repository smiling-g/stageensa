// Mise en page commune aux 4 espaces (barre latérale, en-tête, notifications F7.1, déconnexion).
import { useCallback, useEffect, useMemo, useState } from "react";
import { Link, NavLink, Navigate, Outlet, useLocation, useNavigate } from "react-router-dom";
import Logo from "../home/Logo";
import { CI } from "../coordinator/coordIcons";
import { api, getSession } from "../../services/api";
import { logout } from "../../services/auth";
import { Bouton, Confirmations, Fenetre, fmtDateHeure, ondeAuClic } from "./ui";
import { anneeCycle } from "./libelles";
import "../coordinator/Coordinator.css";
import "./Espace.css";

const TITRES = { etudiant: "Espace Étudiant", entreprise: "Espace Entreprise", enseignant: "Espace Enseignant", coordinateur: "Espace Coordinateur" };

const b = (r) => `/espace/${r}`;
export const NAV = {
  etudiant: [
    { group: "Mon parcours", items: [
      { to: b("etudiant"), label: "Tableau de bord", icon: "dash", end: true },
      { to: b("etudiant") + "/offres", label: "Offres de stage", icon: "offer" },
      { to: b("etudiant") + "/candidatures", label: "Mes candidatures", icon: "file" },
      { to: b("etudiant") + "/convention", label: "Ma convention", icon: "check" },
      { to: b("etudiant") + "/suivi", label: "Suivi et soutenance", icon: "calendar" },
    ] },
    { group: "Compte", items: [
      { to: b("etudiant") + "/notifications", label: "Notifications", icon: "bell", badge: "notifs" },
      { to: b("etudiant") + "/profil", label: "Mon profil", icon: "student" },
    ] },
  ],
  entreprise: [
    { group: "Recrutement", items: [
      { to: b("entreprise"), label: "Tableau de bord", icon: "dash", end: true },
      { to: b("entreprise") + "/offres", label: "Mes offres", icon: "offer" },
      { to: b("entreprise") + "/candidatures", label: "Candidatures", icon: "users", badge: "nouvelles" },
      { to: b("entreprise") + "/conventions", label: "Conventions", icon: "file" },
      { to: b("entreprise") + "/suivi", label: "Suivi des stagiaires", icon: "supervise" },
    ] },
    { group: "Compte", items: [
      { to: b("entreprise") + "/notifications", label: "Notifications", icon: "bell", badge: "notifs" },
      { to: b("entreprise") + "/profil", label: "Profil et tuteurs", icon: "building" },
    ] },
  ],
  enseignant: [
    { group: "Encadrement", items: [
      { to: b("enseignant"), label: "Tableau de bord", icon: "dash", end: true },
      { to: b("enseignant") + "/etudiants", label: "Mes étudiants", icon: "supervise" },
      { to: b("enseignant") + "/soutenances", label: "Soutenances et notes", icon: "calendar" },
    ] },
    { group: "Exclusivités NIStage", special: true, items: [
      { to: b("enseignant") + "/anti-plagiat", label: "Centre anti-plagiat", icon: "search" },
      { to: b("enseignant") + "/verifier", label: "Vérifier un document", icon: "check" },
    ] },
    { group: "Compte", items: [
      { to: b("enseignant") + "/notifications", label: "Notifications", icon: "bell", badge: "notifs" },
      { to: b("enseignant") + "/profil", label: "Mon profil", icon: "teacher" },
    ] },
  ],
  coordinateur: [
    { group: "Pilotage", items: [{ to: b("coordinateur"), label: "Tableau de bord", icon: "dash", end: true }] },
    // Fonctionnalités propres à la plateforme (hors cahier des charges), regroupées pour les mettre en avant
    { group: "Exclusivités NIStage", special: true, items: [
      { to: b("coordinateur") + "/observatoire", label: "Observatoire des compétences", icon: "trend" },
      { to: b("coordinateur") + "/anti-plagiat", label: "Centre anti-plagiat", icon: "search" },
      { to: b("coordinateur") + "/verifier", label: "Vérifier un document", icon: "check" },
    ] },
    { group: "Validations", items: [
      { to: b("coordinateur") + "/comptes", label: "Comptes entreprises", icon: "building", badge: "comptes" },
      { to: b("coordinateur") + "/offres", label: "Offres", icon: "offer", badge: "offres" },
      { to: b("coordinateur") + "/conventions", label: "Conventions", icon: "file", badge: "conventions" },
    ] },
    { group: "Suivi", items: [
      { to: b("coordinateur") + "/encadrement", label: "Encadrement", icon: "supervise", badge: "sansEncadrant" },
      { to: b("coordinateur") + "/soutenances", label: "Soutenances", icon: "calendar", badge: "soutenances" },
    ] },
    { group: "Gestion", items: [
      { to: b("coordinateur") + "/utilisateurs", label: "Utilisateurs", icon: "users" },
      { to: b("coordinateur") + "/liste-ecole", label: "Liste de l'école", icon: "student" },
      { to: b("coordinateur") + "/parametres", label: "Paramètres", icon: "settings" },
      { to: b("coordinateur") + "/annees", label: "Années universitaires", icon: "lock" },
      { to: b("coordinateur") + "/journal", label: "Journal", icon: "log" },
    ] },
    { group: "Compte", items: [
      { to: b("coordinateur") + "/notifications", label: "Notifications", icon: "bell", badge: "notifs" },
      { to: b("coordinateur") + "/profil", label: "Mon profil", icon: "teacher" },
    ] },
  ],
};

export default function EspaceLayout({ role }) {
  const session = getSession();
  // Valeur ajoutée : mode sombre, mémorisé sur cet appareil (par défaut : réglage du système)
  const [sombre, setSombre] = useState(() => {
    const choix = localStorage.getItem("stageniensakh.theme");
    return choix ? choix === "sombre" : !!window.matchMedia?.("(prefers-color-scheme: dark)").matches;
  });
  const basculerTheme = () => {
    localStorage.setItem("stageniensakh.theme", sombre ? "clair" : "sombre");
    setSombre(!sombre);
  };
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [menu, setMenu] = useState(false);
  const [moi, setMoi] = useState(session?.utilisateur || null);
  const [badges, setBadges] = useState({});
  const [cloche, setCloche] = useState(false);
  const [notifs, setNotifs] = useState([]);
  const [annees, setAnnees] = useState([]);
  const [anneeId, setAnneeId] = useState(null);

  const autorise = session && session.role === role;
  const filiere = session?.utilisateur?.filiere;

  const rafraichir = useCallback(async () => {
    if (!autorise) return;
    try {
      const n = await api.get("/api/notifications/non-lues");
      const extra = {};
      if (role === "coordinateur") {
        const t = (await api.get(`/api/tableau-de-bord/coordinateur${anneeId ? `?anneeId=${anneeId}` : ""}`)).aTraiter;
        // Le coordinateur général ne décide que des comptes entreprises : pas de compteur sur ce que les filières traitent
        Object.assign(extra, filiere ? { ...t, conventions: t.conventions + (t.signatures || 0) } : { comptes: t.comptes });
      }
      if (role === "entreprise") extra.nouvelles = (await api.get("/api/tableau-de-bord/entreprise")).candidaturesANouveau;
      setBadges({ notifs: n.nonLues, ...extra });
    } catch {
      /* le message d'erreur s'affiche dans la page */
    }
  }, [autorise, role, anneeId, filiere]);

  useEffect(() => {
    if (!autorise) return;
    api.get("/api/auth/moi").then(setMoi).catch(() => {});
    if (role === "coordinateur") {
      api.get("/api/referentiel/annees").then((l) => {
        setAnnees(l);
        // Année en cours : la plus récente déjà commencée (une année ouverte à l'avance attend son premier jour)
        const ouvertes = l.filter((a) => !a.cloturee).sort((x, y) => x.dateDebut.localeCompare(y.dateDebut));
        const ouverte = ouvertes.filter((a) => a.dateDebut <= new Date().toLocaleDateString("sv")).at(-1) || ouvertes[0];
        setAnneeId((ouverte || l[0])?.id ?? null);
      });
    }
  }, [autorise, role]);

  useEffect(() => {
    rafraichir();
  }, [pathname, rafraichir]);
  useEffect(() => {
    setMenu(false);
    setCloche(false);
  }, [pathname]);
  // Petit écran : la page ouverte reste visible dans le menu
  useEffect(() => {
    document.querySelector(".co-nav .co-link.is-active")?.scrollIntoView({ block: "nearest" });
  }, [pathname]);

  // Compteurs et état du compte à jour quand on revient sur l'onglet, et chaque minute
  useEffect(() => {
    if (!autorise) return undefined;
    let dernier = Date.now();
    const actualiser = () => {
      if (document.visibilityState !== "visible" || Date.now() - dernier < 5000) return;
      dernier = Date.now();
      rafraichir();
      if (role === "entreprise") api.get("/api/auth/moi").then((m) => setMoi((a) => (a?.statutCompte === m.statutCompte ? a : m))).catch(() => {});
    };
    const t = setInterval(actualiser, 60000);
    window.addEventListener("focus", actualiser);
    return () => (clearInterval(t), window.removeEventListener("focus", actualiser));
  }, [autorise, role, rafraichir]);

  const ouvrirCloche = async () => {
    setCloche((c) => !c);
    if (!cloche) setNotifs((await api.get("/api/notifications").catch(() => [])).slice(0, 6));
  };

  // finReelle : veille de l'année suivante (les vacances comptent dans l'année qui se termine)
  const annee = useMemo(() => {
    const a = annees.find((x) => x.id === anneeId);
    if (!a) return null;
    const suivante = annees.map((x) => x.dateDebut).filter((d) => d > a.dateDebut).sort()[0];
    return { ...a, finReelle: suivante || "9999-12-31" };
  }, [annees, anneeId]);
  // Déconnexion après confirmation
  const [confirmerSortie, setConfirmerSortie] = useState(false);

  if (!autorise) return <Navigate to={`/login?role=${role}`} replace />;

  const nav = NAV[role];
  const courant = nav.flatMap((g) => g.items).find((i) => (i.end ? pathname === i.to : pathname.startsWith(i.to)));
  const nom = moi?.raisonSociale || moi?.nomComplet || moi?.email || "";
  const sousNom =
    role === "etudiant" ? `${moi?.filiere || ""} · ${anneeCycle(moi?.anneeEtude)}`
      : role === "coordinateur" ? (moi?.filiere ? `Filière ${moi.filiere}` : "Coordinateur général")
        : role === "entreprise" ? (moi?.statutCompte === "VALIDE" ? "Compte validé" : "Compte en attente de validation")
          : "Enseignant";

  const deconnexion = () => {
    logout();
    navigate(`/login?role=${role}`);
  };

  return (
    <div className={`coord ${sombre ? "es-sombre" : ""}`}>
      <div className={`co-overlay ${menu ? "is-on" : ""}`} onClick={() => setMenu(false)} />
      <aside className={`co-side ${menu ? "is-open" : ""}`}>
        <Link to="/" className="co-brand" aria-label="NIStage ENSAKH, accueil">
          <Logo height={38} />
          <span>
            <strong>NIStage ENSAKH</strong>
            <small>{TITRES[role]}</small>
          </span>
        </Link>
        <nav className="co-nav" aria-label="Navigation">
          {nav.map((g) => (
            <div key={g.group} className={`co-nav__group ${g.special ? "co-nav__group--innov" : ""}`}>
              <p>{g.special && <span className="co-nav__etoile" aria-hidden="true">✦</span>}{g.group}</p>
              {g.items.map((it) => (
                <NavLink key={it.to} to={it.to} end={it.end} className={({ isActive }) => `co-link ${isActive ? "is-active" : ""}`}>
                  <span className="co-link__icon">{CI[it.icon]}</span>
                  <span className="co-link__label">{it.label}</span>
                  {it.badge && badges[it.badge] > 0 && <em className="co-badge">{badges[it.badge]}</em>}
                </NavLink>
              ))}
            </div>
          ))}
        </nav>
        {/* Place de Nis, le guide 3D (il s'y installe sur ordinateur, voir GuideNis) */}
        <div className="co-nis" aria-hidden="true" />
        <div className="co-user">
          <span className="co-avatar">{(nom[0] || "?").toUpperCase()}</span>
          <div>
            <strong>{nom}</strong>
            <small>{sousNom}</small>
          </div>
          <button className="co-logout" onClick={() => setConfirmerSortie(true)} aria-label="Se déconnecter" title="Se déconnecter">
            {CI.logout}
          </button>
        </div>
      </aside>

      <div className="co-main">
        <header className="co-top">
          <button className="co-burger" onClick={() => setMenu(true)} aria-label="Ouvrir le menu">{CI.menu}</button>
          <div className="co-top__title">
            <h1>{courant ? courant.label : "Tableau de bord"}</h1>
            <small>{TITRES[role]}</small>
          </div>
          {role === "coordinateur" && annees.length > 0 && (
            <div className="co-year" role="group" aria-label="Année universitaire">
              {[...annees].sort((x, y) => x.dateDebut.localeCompare(y.dateDebut)).map((a) => (
                <button key={a.id} className={a.id === anneeId ? "is-on" : ""} onClick={() => setAnneeId(a.id)} title={a.cloturee ? "Année clôturée (lecture seule)" : "Année ouverte"}>
                  {a.cloturee && <span className="es-lock">{CI.lock}</span>}
                  {a.libelle}
                </button>
              ))}
            </div>
          )}
          <button className="co-icon-btn es-theme" aria-label={sombre ? "Passer en mode clair" : "Passer en mode sombre"} title={sombre ? "Mode clair" : "Mode sombre"} onClick={basculerTheme}>
            {sombre ? CI.sun : CI.moon}
          </button>
          <div className={`es-bell ${badges.notifs > 0 ? "es-bell--ring" : ""}`}>
            <button className="co-icon-btn" aria-label="Notifications" onClick={ouvrirCloche}>
              {CI.bell}
              {badges.notifs > 0 && <i />}
            </button>
            {cloche && (
              <div className="es-bell__menu">
                <header>
                  <strong>Notifications</strong>
                  <Link to={`${b(role)}/notifications`}>Tout voir</Link>
                </header>
                {notifs.length === 0 ? (
                  <p className="co-empty">Aucune notification.</p>
                ) : (
                  <ul>
                    {notifs.map((n) => (
                      <li key={n.id} className={n.lue ? "" : "is-unread"}>
                        <p>{n.message}</p>
                        <small>{fmtDateHeure(n.dateCreation)}</small>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            )}
          </div>
        </header>

        {annee?.cloturee && (
          <div className="co-banner" role="status">
            <span>{CI.lock}</span>
            Année {annee.libelle} clôturée : données archivées, consultation en lecture seule.
          </div>
        )}
        {role === "entreprise" && moi?.statutCompte && moi.statutCompte !== "VALIDE" && (
          <div className="co-banner" role="status">
            <span>{CI.clock}</span>
            {moi.statutCompte === "REFUSE"
              ? "Votre inscription a été refusée par le coordinateur."
              : "Votre compte attend la validation du coordinateur : vous pouvez préparer vos offres, mais pas les publier."}
          </div>
        )}

        <main className="co-content" onClick={ondeAuClic}>
          <div key={pathname} className="es-page">
          <Outlet context={{ moi, setMoi, rafraichir, annee, anneeId, lectureSeule: !!annee?.cloturee, role }} />
          </div>
        </main>
        {confirmerSortie && (
          <Fenetre titre="Se déconnecter ?" onFermer={() => setConfirmerSortie(false)}
            pied={<><Bouton onClick={() => setConfirmerSortie(false)}>Rester connecté</Bouton><Bouton variante="primary" icone="logout" onClick={deconnexion}>Se déconnecter</Bouton></>}>
            <p>Vous allez quitter votre espace {TITRES[role]?.replace("Espace ", "").toLowerCase()}. Pour y revenir, il faudra vous reconnecter.</p>
          </Fenetre>
        )}
        <Confirmations />
      </div>
    </div>
  );
}
