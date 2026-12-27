import { useEffect, useLayoutEffect, useRef, useState } from "react";
import Logo from "./Logo";
import Navbar from "./Navbar";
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

/* ---------- Page ---------- */

export default function Home() {
  const diagramRef = useRef(null);

  return (
    <div className="home" id="accueil">
      <Navbar />

      <main>
        {/* ===== Hero ===== */}
        <div className="hero-bg">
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
        </div>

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

        {/* ===== Chiffres clés ===== */}
        <section className="figures">
          <Stats />
        </section>
      </main>

      <footer className="footer" id="apropos">
        <Logo height={30} />
        <p>
          © {new Date().getFullYear()} NIStage ENSAKH — École Nationale des Sciences
          Appliquées de Khouribga, Université Sultan Moulay Slimane.
        </p>
        <p className="footer__ni">« NI » : les initiales de Nouhaila et Ichraq, qui ont conçu la plateforme.</p>
      </footer>
    </div>
  );
}