import { useEffect, useLayoutEffect, useRef, useState } from "react";
import Logo from "./Logo";
import Navbar from "./Navbar";
import Diaporama from "./Diaporama";
import { ICONS } from "./icons";
import "./Home.css";
import { api, getSession } from "../../services/api";

/* ---------- Données ---------- */

const ACTORS = [
  {
    id: "etudiant",
    name: "Étudiant",
    tag: "Candidat & Stagiaire",
    text: "Recherchez des offres, postulez et suivez vos candidatures. Votre convention PDF est générée automatiquement, puis vous déposez vos rapports et votre rapport final.",
    canRegister: true,
  },
  {
    id: "entreprise",
    name: "Entreprise",
    tag: "Recruteur & Tuteur",
    text: "Publiez vos offres de stage et de PFE, recevez les candidatures et organisez vos entretiens. Complétez la convention et évaluez votre stagiaire.",
    canRegister: true,
  },
  {
    id: "enseignant",
    name: "Enseignant",
    tag: "Encadrant & Jury",
    text: "Encadrez vos étudiants, commentez leurs rapports d'avancement et participez aux jurys de soutenance. Saisissez vos notes en toute sécurité.",
    canRegister: false,
    note: "Compte créé par le coordinateur.",
  },
  {
    id: "coordinateur",
    name: "Coordinateur",
    tag: "Pilote de la Filière",
    text: "Validez comptes, offres et conventions, affectez les encadrants et planifiez les soutenances. Pilotez tout avec tableaux de bord et statistiques.",
    canRegister: false,
    note: "Compte créé par l'administration.",
  },
];

const FLOW = [
  { title: "Publication & Validation", sub: "Entreprise & Coordinateur" },
  { title: "Candidature & Entretien", sub: "Étudiant & Entreprise" },
  { title: "Convention Générée PDF", sub: "Validation & Signature" },
  { title: "Suivi & Encadrement", sub: "Étudiant & Enseignant" },
  { title: "Soutenance & Note Finale", sub: "Jury & Attribution" },
];

// Chiffres réels lus dans la base (/api/statistiques-publiques)
const STATS = [
  { cle: "etudiants", label: "Étudiants inscrits" },
  { cle: "entreprises", label: "Entreprises partenaires" },
  { cle: "offres", label: "Offres publiées" },
  { cle: "conventions", label: "Conventions validées" },
];

/* ---------- Compteur animé ---------- */

function useInView(threshold = 0.35) {
  const ref = useRef(null);
  const [seen, setSeen] = useState(false);
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    if (typeof IntersectionObserver === "undefined") {
      setSeen(true);
      return;
    }
    const io = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          setSeen(true);
          io.disconnect();
        }
      },
      { threshold }
    );
    io.observe(el);
    return () => io.disconnect();
  }, [threshold]);
  return [ref, seen];
}

function Counter({ to, suffix, run }) {
  const [n, setN] = useState(0);

  useEffect(() => {
    if (!run) return;
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      setN(to);
      return;
    }
    let raf;
    const start = performance.now();
    const tick = (now) => {
      const p = Math.min((now - start) / 1600, 1);
      setN(Math.round(to * (1 - Math.pow(1 - p, 3))));
      if (p < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [run, to]);

  return (
    <>
      {n}
      {suffix}
    </>
  );
}

function Stats() {
  const [ref, seen] = useInView();
  const [chiffres, setChiffres] = useState(null);
  useEffect(() => {
    api.get("/api/statistiques-publiques").then(setChiffres).catch(() => setChiffres({}));
  }, []);
  return (
    <ul className={`stats ${seen ? "is-seen" : ""}`} id="statistiques" ref={ref}>
      {STATS.map((s, i) => (
        <li key={s.label} style={{ "--i": i }}>
          <strong className="stat__value">
            <Counter to={chiffres?.[s.cle] ?? 0} suffix="" run={seen && chiffres !== null} />
          </strong>
          <span className="stat__label">{s.label}</span>
        </li>
      ))}
    </ul>
  );
}

/* ---------- Liaisons animées entre le logo et les cartes ---------- */

function Wires({ boxRef }) {
  const [wires, setWires] = useState({ w: 0, h: 0, items: [] });

  useLayoutEffect(() => {
    const box = boxRef.current;
    if (!box) return;

    const compute = () => {
      if (window.innerWidth < 980) {
        setWires({ w: 0, h: 0, items: [] });
        return;
      }
      const r = box.getBoundingClientRect();
      const hubEl = box.querySelector("[data-node='hub']");
      if (!hubEl) return;
      const hub = hubEl.getBoundingClientRect();
      const hx = hub.left - r.left + hub.width / 2;
      const hy = hub.top - r.top + hub.height / 2;

      const items = [...box.querySelectorAll("[data-node='actor']")].map((el) => {
        const b = el.getBoundingClientRect();
        const isLeft = b.left - r.left + b.width / 2 < hx;
        const ex = isLeft ? b.right - r.left : b.left - r.left;
        const ey = b.top - r.top + b.height / 2;
        const d = hx - ex;
        return {
          ex,
          ey,
          path: `M${hx},${hy} C${hx - d * 0.5},${hy} ${ex + d * 0.5},${ey} ${ex},${ey}`,
        };
      });
      setWires({ w: r.width, h: r.height, items });
    };

    compute();
    const ro = new ResizeObserver(compute);
    ro.observe(box);
    window.addEventListener("resize", compute);
    return () => {
      ro.disconnect();
      window.removeEventListener("resize", compute);
    };
  }, [boxRef]);

  if (!wires.items.length) return null;

  return (
    <svg
      className="wires"
      width={wires.w}
      height={wires.h}
      viewBox={`0 0 ${wires.w} ${wires.h}`}
      aria-hidden="true"
    >
      {wires.items.map((it, i) => (
        <g key={i}>
          <path className="wire-base" d={it.path} />
          <path
            className="wire-flow"
            d={it.path}
            pathLength="100"
            style={{ animationDelay: `${i * 0.55}s` }}
          />
          <circle className="wire-dot" cx={it.ex} cy={it.ey} r="5" />
        </g>
      ))}
    </svg>
  );
}

/* ---------- Carte acteur (se retourne au survol / au toucher) ---------- */

function ActorCard({ actor, pos }) {
  const session = getSession();
  return (
    <div className={`slot ${pos}`} data-node="actor" tabIndex={0}>
      <div className="flip">
        {/* Face avant */}
        <div className="face face--front">
          <span className="icon icon--lg">{ICONS[actor.id]}</span>
          <span className="front__name">{actor.name}</span>
          <span className="tag">{actor.tag}</span>
          <span className="cue" aria-hidden="true">
            Voir le rôle <i>+</i>
          </span>
        </div>

        {/* Face arrière */}
        <div className="face face--back">
          <div className="back__head">
            <span className="icon icon--sm">{ICONS[actor.id]}</span>
            <strong>{actor.name}</strong>
          </div>
          <p>{actor.text}</p>
          {/* Connecté : pas de bouton dans les cartes, « Mon espace » reste dans l'en-tête */}
          {!session && (
            <div className="back__actions">
              <a className="btn btn--white" href={`/login?role=${actor.id}`}>
                Se connecter
              </a>
              {actor.canRegister && (
                <a className="btn btn--line" href={`/register/${actor.id}`}>
                  Créer un compte
                </a>
              )}
            </div>
          )}
          {!actor.canRegister && <span className="back__note">{actor.note}</span>}
        </div>
      </div>
    </div>
  );
}

/* ---------- En-tête 3D : les étapes d'un stage tournent autour du logo ---------- */
const ETAPES_3D = [
  { titre: "Offre publiée", detail: "PFE · Data Engineering", couleur: "#f3d9a4" },
  { titre: "Candidature acceptée", detail: "Compatibilité 92 %", couleur: "#ffd0c8" },
  { titre: "Convention signée", detail: "CONV-2027-0042", couleur: "#d9f2e3" },
  { titre: "Encadrant affecté", detail: "Suivi tous les 15 jours", couleur: "#dfe7ff" },
  { titre: "Rapport final déposé", detail: "PDF · 2,4 Mo", couleur: "#f6e0ff" },
  { titre: "Soutenance", detail: "16,5 / 20 · Très bien", couleur: "#fff1c9" },
];

function Scene3D() {
  const ref = useRef(null);
  // La scène suit doucement la souris (parallaxe) ; rien ne bouge si l'utilisateur préfère moins d'animations
  useEffect(() => {
    const scene = ref.current;
    if (!scene || window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return;
    let image = 0;
    const suivre = (e) => {
      cancelAnimationFrame(image);
      image = requestAnimationFrame(() => {
        scene.style.setProperty("--mx", ((e.clientX / window.innerWidth) * 2 - 1).toFixed(3));
        scene.style.setProperty("--my", ((e.clientY / window.innerHeight) * 2 - 1).toFixed(3));
      });
    };
    window.addEventListener("pointermove", suivre, { passive: true });
    return () => (window.removeEventListener("pointermove", suivre), cancelAnimationFrame(image));
  }, []);
  return (
    <div className="scene3d" ref={ref} aria-hidden="true">
      <div className="scene3d__monde">
        <div className="scene3d__sol" />
        <div className="scene3d__anneau">
          {ETAPES_3D.map((e, i) => (
            <div key={e.titre} className="scene3d__carte" style={{ "--i": i, "--n": ETAPES_3D.length, "--c": e.couleur }}>
              {/* la face tourne en sens inverse de l'anneau : la carte reste toujours face à nous */}
              <div className="scene3d__face">
                <span className="scene3d__puce">{i + 1}</span>
                <strong>{e.titre}</strong>
                <small>{e.detail}</small>
              </div>
            </div>
          ))}
        </div>
        <div className="scene3d__noyau">
          <span className="scene3d__halo" />
          <div className="scene3d__medaillon">
            <Logo height={92} />
          </div>
        </div>
      </div>
    </div>
  );
}

/* ---------- Les exclusivités NIStage (fonctionnalités propres à la plateforme, hors cahier des charges) ---------- */

const EXCLUSIVITES = [
  {
    cle: "qr",
    nom: "Documents vérifiables",
    accroche: "QR code et code unique",
    probleme: "Une convention ou un procès-verbal peut être retouché avant d'être présenté à une entreprise ou à une administration.",
    solution: "Chaque document émis porte un QR code et un code unique : n'importe qui vérifie en quelques secondes qu'il est authentique et toujours valable, sans compte.",
    points: ["QR code en bas de chaque page", "Un seul caractère modifié dans le PDF est détecté", "État en direct : signée, annulée, remplacée"],
    icone: (
      <>
        <rect x="3.5" y="3.5" width="6" height="6" rx="1" />
        <rect x="14.5" y="3.5" width="6" height="6" rx="1" />
        <rect x="3.5" y="14.5" width="6" height="6" rx="1" />
        <path d="M14.5 14.5h2.5v2.5M20.5 14.5v.01M17 20.5h3.5V18M14.5 20.5v-2" />
      </>
    ),
  },
  {
    cle: "plagiat",
    nom: "Anti-plagiat des rapports",
    accroche: "Comparaison automatique",
    probleme: "Reprendre le rapport d'une promotion précédente est presque impossible à repérer à la main.",
    solution: "Chaque rapport final est comparé à tous ceux déposés avant lui sur la plateforme : taux de ressemblance, sources et passages repris surlignés.",
    points: ["Formules courantes et bibliographie ignorées", "Alerte à l'encadrant au-delà du seuil", "Centre anti-plagiat pour l'école"],
    icone: (
      <>
        <path d="M7 3.5h7l4 4v6" />
        <path d="M14 3.5v4h4" />
        <path d="M7 3.5a1.5 1.5 0 0 0-1.5 1.5v14A1.5 1.5 0 0 0 7 20.5h4" />
        <circle cx="16" cy="16.5" r="3.2" />
        <path d="M18.4 18.9l2.1 2.1" />
      </>
    ),
  },
  {
    cle: "observatoire",
    nom: "Observatoire des compétences",
    accroche: "Le marché vu par l'école",
    probleme: "L'école ne sait pas toujours quelles compétences les entreprises attendent de ses lauréats.",
    solution: "Les offres des entreprises sont comparées aux compétences des étudiants, par filière et par année, pour adapter les enseignements.",
    points: ["Compétences les plus demandées", "Écarts à combler dans les cours", "Entreprises qui recrutent le plus"],
    icone: (
      <>
        <path d="M4 20.5h16" />
        <rect x="5.5" y="12" width="3" height="6" rx="0.8" />
        <rect x="10.5" y="8" width="3" height="10" rx="0.8" />
        <rect x="15.5" y="4.5" width="3" height="13.5" rx="0.8" />
      </>
    ),
  },
  {
    cle: "nis",
    nom: "Nis, l'assistant intelligent",
    accroche: "Chatbot des 4 espaces",
    probleme: "Les règles d'un stage sont nombreuses : délais, conventions, rapports, notes. On ne sait pas toujours où chercher la réponse.",
    solution: "Posez votre question à Nis avec vos mots : il répond à partir des règles de la plateforme et de votre propre dossier, puis indique où cliquer.",
    points: ["Réponses adaptées à votre profil et à votre dossier", "Fiches utilisées affichées sous la réponse", "Il guide, mais n'agit jamais à votre place"],
    icone: (
      <>
        <path d="M5.5 4.5h13a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H12l-4.5 4v-4h-2a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z" />
        <path d="M9 9v1.2M15 9v1.2" />
        <path d="M9.5 12.6c1.4 1.2 3.6 1.2 5 0" />
      </>
    ),
  },
];

/** Où mène le bouton de chaque exclusivité, selon la personne connectée. */
function lienExclusivite(cle, session) {
  const role = session?.role;
  if (cle === "qr") {
    return role === "coordinateur" || role === "enseignant"
      ? { href: `/espace/${role}/verifier`, texte: "Vérifier un document" }
      : { href: "/verifier", texte: "Vérifier un document", note: "Accessible à tous, sans compte" };
  }
  if (cle === "plagiat" && (role === "coordinateur" || role === "enseignant")) {
    return { href: `/espace/${role}/anti-plagiat`, texte: "Ouvrir le centre anti-plagiat" };
  }
  if (cle === "observatoire" && role === "coordinateur") {
    return { href: "/espace/coordinateur/observatoire", texte: "Ouvrir l'observatoire" };
  }
  if (cle === "nis") {
    // « #nis » : la discussion s'ouvre toute seule en arrivant dans l'espace (voir GuideNis)
    return session
      ? { href: `/espace/${role}#nis`, texte: "Poser une question à Nis" }
      : { href: "/login", texte: "Se connecter", note: "Pour tous les profils, une fois connecté" };
  }
  return {
    href: session ? `/espace/${role}` : "/login",
    texte: session ? "Mon espace" : "Se connecter",
    note: cle === "plagiat" ? "Réservé aux enseignants et aux coordinateurs" : "Réservé aux coordinateurs",
  };
}

function Exclusivites() {
  const session = getSession();
  return (
    <section className="innov" id="exclusivites" aria-labelledby="innov-titre">
      <p className="innov__eyebrow">Uniquement sur NIStage</p>
      <h2 id="innov-titre">Les exclusivités NIStage</h2>
      <p className="innov__intro">
        Quatre outils pensés pour l'école : protéger ses documents officiels, garantir l'originalité des rapports,
        adapter ses cours aux besoins des entreprises et répondre aux questions de chacun.
      </p>
      <ol className="innov__grid">
        {EXCLUSIVITES.map((x, i) => {
          const lien = lienExclusivite(x.cle, session);
          return (
            <li key={x.cle} className="innov__card" style={{ "--i": i }}>
              <div className="innov__head">
                <span className="innov__icon" aria-hidden="true">
                  <svg viewBox="0 0 24 24">{x.icone}</svg>
                </span>
                <span className="innov__num">0{i + 1}</span>
              </div>
              <p className="innov__accroche">{x.accroche}</p>
              <h3>{x.nom}</h3>
              <p className="innov__probleme"><strong>Le problème</strong>{x.probleme}</p>
              <p className="innov__solution"><strong>Notre solution</strong>{x.solution}</p>
              <ul className="innov__points">
                {x.points.map((p) => <li key={p}>{p}</li>)}
              </ul>
              <a className="btn btn--red innov__cta" href={lien.href}>{lien.texte} →</a>
              {lien.note && <small className="innov__note">{lien.note}</small>}
            </li>
          );
        })}
      </ol>
    </section>
  );
}

/* ---------- Page ---------- */

export default function Home() {
  const diagramRef = useRef(null);

  return (
    <div className="home" id="accueil">
      <Navbar />

      <main>
        {/* ===== Hero ===== */}
        <Diaporama>
        <div className="hero-3d">
        <section className="hero">
          <span className="pill">Plateforme officielle • ENSA Khouribga</span>
          <h1>Tout l'écosystème stages &amp; PFE connecté</h1>
          <p>
            Une plateforme unique où étudiants, entreprises, enseignants et
            coordinateurs collaborent en temps réel, de la publication de
            l'offre à la soutenance finale.
          </p>
          <div className="hero__cta">
            <a className="btn btn--light" href={getSession() ? `/espace/${getSession().role}` : "/login"}>
              Accéder à l'espace
            </a>
            <a className="btn btn--outline" href="#processus">
              Découvrir le fonctionnement
            </a>
          </div>
        </section>
        <Scene3D />
        </div>
        </Diaporama>

        {/* ===== Écosystème ===== */}
        <section className="ecosystem" id="ecosysteme">
          <div className="diagram" id="acteurs" ref={diagramRef}>
            <Wires boxRef={diagramRef} />

            <ActorCard actor={ACTORS[0]} pos="pos-a" />
            <ActorCard actor={ACTORS[1]} pos="pos-b" />

            <div className="hub" data-node="hub">
              <span className="hub__ring" />
              <span className="hub__pulse" />
              <div className="hub__shadow">
                <div className="hub__hex">
                  <Logo height={150} />
                </div>
              </div>
            </div>

            <ActorCard actor={ACTORS[2]} pos="pos-c" />
            <ActorCard actor={ACTORS[3]} pos="pos-d" />
          </div>
          <p className="caption">
            Survolez ou touchez un profil pour découvrir son rôle.
          </p>
        </section>

        {/* ===== Parcours ===== */}
        <section className="journey">
          <h2 className="section-title">Le parcours d'un stage</h2>
          <ol className="stepper" id="processus">
            {FLOW.map((s, i) => (
              <li key={s.title} style={{ "--i": i }}>
                <span className="stepper__dot">{i + 1}</span>
                <strong>{s.title}</strong>
                <span className="stepper__sub">{s.sub}</span>
              </li>
            ))}
          </ol>
        </section>

        {/* ===== Les exclusivités NIStage ===== */}
        <Exclusivites />

        {/* ===== Chiffres clés ===== */}
        <section className="figures">
          <Stats />
        </section>
      </main>

      <footer className="footer" id="apropos">
        <div className="footer__colonnes">
          <div>
            <div className="footer__marque"><Logo height={34} /> NIStage ENSAKH</div>
            <p>École Nationale des Sciences Appliquées de Khouribga, Université Sultan Moulay Slimane.</p>
            <p className="footer__ni">« NI » : les initiales de Nouhaila et Ichraq, qui ont conçu la plateforme.</p>
          </div>
          <nav aria-label="La plateforme">
            <h2>La plateforme</h2>
            <ul>
              <li><a href="#acteurs">Les acteurs</a></li>
              <li><a href="#processus">Le parcours d'un stage</a></li>
              <li><a href="#exclusivites">Les exclusivités</a></li>
            </ul>
          </nav>
          <nav aria-label="Accès rapide">
            <h2>Accès rapide</h2>
            <ul>
              {getSession()
                ? <li><a href={`/espace/${getSession().role}`}>Mon espace</a></li>
                : <><li><a href="/login">Se connecter</a></li><li><a href="/register">Créer un compte</a></li></>}
              <li><a href="/verifier">Vérifier un document</a></li>
            </ul>
          </nav>
        </div>
        <p className="footer__bas">© {new Date().getFullYear()} NIStage ENSAKH</p>
      </footer>
    </div>
  );
}