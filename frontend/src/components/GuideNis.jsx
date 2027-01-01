// Nis accompagne l'utilisateur sur tout le site : il parle à chaque page, dit bonjour après la connexion,
// au revoir à la déconnexion, et réagit aux erreurs et aux réussites. On peut le ranger dans une pastille.
// Dans les espaces, on peut aussi lui poser une question (voir ChatNis).
import { lazy, Suspense, useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { api, getSession } from "../services/api";
import ChatNis from "./ChatNis";
import { messagePour } from "./messagesNis";
import "./Nis.css";

// three.js n'est chargé qu'après l'affichage de la page
const Avatar3D = lazy(() => import("./Avatar3D"));

const CLE_RANGE = "nistage.nis.range";
const DUREE_BULLE = 11000;
const CLE_VUES = "nistage.nis.pages";

/** L'aide d'une page s'affiche toute seule à la première visite seulement ; ensuite, un clic sur Nis la rappelle. */
function premiereVisite(pathname) {
  const vues = JSON.parse(localStorage.getItem(CLE_VUES) || "[]");
  if (vues.includes(pathname)) return false;
  localStorage.setItem(CLE_VUES, JSON.stringify([...vues, pathname]));
  return true;
}

export default function GuideNis() {
  const { pathname, hash } = useLocation();
  const navigate = useNavigate();
  const nis = useRef(null);
  const minuteur = useRef(0);
  const [range, setRange] = useState(() => localStorage.getItem(CLE_RANGE) === "1");
  const [bulle, setBulle] = useState(null); // { id, texte, geste, titre, erreur }
  const [visible, setVisible] = useState(false);
  const place = usePlaceDansLeMenu(pathname);
  const chat = useDiscussion(pathname);
  const { ouvert: chatOuvert, disponible: chatDisponible, setOuvert: ouvrirChat } = chat;
  const jouer = useCallback((geste) => nis.current?.jouer(geste), []);

  const parler = useCallback((m) => {
    if (!m) return setVisible(false);
    setBulle({ ...m, id: Date.now() + Math.random() });
    setVisible(true);
    nis.current?.jouer(m.geste);
    clearTimeout(minuteur.current);
    minuteur.current = setTimeout(() => setVisible(false), m.duree || DUREE_BULLE);
  }, []);

  // À chaque page : bonjour (juste après la connexion), au revoir (juste après la déconnexion), ou l'aide de la page
  // (petit délai : Nis parle une fois la nouvelle page affichée)
  useEffect(() => {
    const delai = setTimeout(() => {
      const session = getSession();
      const page = messagePour(pathname, session);
      const aurevoir = sessionStorage.getItem("nis.au-revoir");
      const bonjour = sessionStorage.getItem("nis.bonjour");
      if (aurevoir !== null) {
        sessionStorage.removeItem("nis.au-revoir");
        parler({ geste: "au-revoir", titre: "À bientôt", texte: `À bientôt${aurevoir ? " " + aurevoir : ""} ! Tout est bien enregistré : tu retrouveras ton espace à ta prochaine connexion.` });
      } else if (bonjour !== null && pathname.startsWith("/espace/")) {
        sessionStorage.removeItem("nis.bonjour");
        parler({ geste: "joie", titre: `Bonjour ${bonjour}`.trim(), texte: page ? page.texte : "Content de te revoir !" });
      } else if (page && premiereVisite(pathname)) {
        parler(page);
      } else {
        parler(null);
      }
    }, 250);
    return () => clearTimeout(delai);
  }, [pathname, parler]);

  // Messages envoyés par les pages (erreur d'une règle, réussite d'une action…)
  useEffect(() => {
    const ecouter = (e) => {
      const d = e.detail || {};
      if (d.texte) parler({ geste: d.geste || "reflexion", texte: d.texte, titre: d.titre, erreur: d.erreur, duree: d.duree });
      else if (d.geste) nis.current?.jouer(d.geste);
    };
    window.addEventListener("nis", ecouter);
    return () => window.removeEventListener("nis", ecouter);
  }, [parler]);

  // Lien « Poser une question à Nis » de l'accueil : /espace/…#nis ouvre la discussion, même si Nis était rangé
  useEffect(() => {
    if (hash !== "#nis" || !chatDisponible) return undefined;
    const t = setTimeout(() => {
      localStorage.setItem(CLE_RANGE, "0");
      setRange(false);
      ouvrirChat(true);
      navigate(pathname, { replace: true });
    }, 0);
    return () => clearTimeout(t);
  }, [hash, chatDisponible, ouvrirChat, navigate, pathname]);

  useEffect(() => () => clearTimeout(minuteur.current), []);

  const ranger = (oui) => {
    chat.setOuvert(false);
    localStorage.setItem(CLE_RANGE, oui ? "1" : "0");
    setRange(oui);
    if (!oui) setTimeout(() => parler({ geste: "salut", texte: "Me revoilà ! Clique sur moi pour revoir l'aide de la page." }), 500);
  };

  if (range) {
    const pastille = (
      <button className={`nis-pastille ${place ? "nis-pastille--menu" : ""}`} onClick={() => ranger(false)} title="Faire revenir Nis, le guide">
        <span aria-hidden="true">🎓</span> Nis
      </button>
    );
    return place ? <div className="nis-place" style={place}>{pastille}</div> : pastille;
  }

  const garder = () => clearTimeout(minuteur.current);
  const relancer = () => {
    clearTimeout(minuteur.current);
    minuteur.current = setTimeout(() => setVisible(false), 5000);
  };

  return (
    <aside
      className={`nis-guide ${place ? "nis-guide--menu" : ""} ${chatOuvert ? "nis-guide--chat" : ""}`}
      style={place || undefined}
      aria-label="Nis, le guide du site"
      onMouseEnter={garder}
      onMouseLeave={relancer}
    >
      {chatOuvert && (
        <ChatNis role={chat.role} service={chat.service} messages={chat.messages} setMessages={chat.setMessages} jouer={jouer} onFermer={() => chat.setOuvert(false)} />
      )}
      {visible && bulle && !chatOuvert && (
        <p key={bulle.id} className={`nis-bulle ${bulle.erreur ? "nis-bulle--erreur" : ""}`} role="status">
          {(bulle.titre || bulle.erreur) && <span className="nis-guide__titre">{bulle.titre || "Action impossible"}</span>}
          {bulle.texte}
          <button className="nis-guide__fermer" onClick={() => setVisible(false)} aria-label="Fermer la bulle">×</button>
        </p>
      )}
      <Suspense fallback={<div className="nis-guide__avatar" />}>
        <Avatar3D
          ref={nis}
          className="nis-guide__avatar"
          gesteInitial={bulle?.geste}
          onClick={() => (visible && !chatOuvert ? setVisible(false) : parler(messagePour(pathname, getSession()) || { geste: "joie", texte: "Coucou ! Je suis Nis, ton guide sur NIStage." }))}
        />
      </Suspense>
      {chat.disponible && !chatOuvert && (
        <button className="nis-guide__question" onClick={() => chat.setOuvert(true)}>
          {chat.role === "etudiant" ? "Pose-moi une question" : "Posez-moi une question"}
        </button>
      )}
      <button className="nis-guide__reduire" onClick={() => ranger(true)}>Ranger Nis</button>
    </aside>
  );
}

/** Discussion avec Nis : seulement dans les espaces, et si l'assistant est activé sur le serveur.
 *  Tout est rattaché au jeton de connexion : une autre personne qui se connecte ne voit jamais la discussion précédente. */
function useDiscussion(pathname) {
  const session = pathname.startsWith("/espace/") ? getSession() : null;
  const jeton = session?.token || null;
  const [etat, setEtat] = useState({ jeton: null, disponible: false, service: "" });
  const [ouvertPour, setOuvertPour] = useState(null);
  const [fil, setFil] = useState({ jeton: null, messages: [] });

  useEffect(() => {
    if (!jeton) return undefined;
    let actif = true;
    api.get("/api/assistant/etat")
      .then((r) => actif && setEtat({ jeton, disponible: Boolean(r?.disponible), service: r?.service || "" }))
      .catch(() => actif && setEtat({ jeton, disponible: false, service: "" }));
    return () => {
      actif = false;
    };
  }, [jeton]);

  const disponible = Boolean(jeton) && etat.jeton === jeton && etat.disponible;
  return {
    disponible,
    service: etat.service,
    role: String(session?.role || "").toLowerCase(),
    ouvert: disponible && ouvertPour === jeton,
    setOuvert: (oui) => setOuvertPour(oui ? jeton : null),
    messages: fil.jeton === jeton ? fil.messages : [],
    setMessages: (f) => setFil((x) => ({ jeton, messages: f(x.jeton === jeton ? x.messages : []) })),
  };
}

/** Dans les espaces, sur ordinateur, Nis s'installe dans la barre du menu (place .co-nis) :
 *  il ne cache plus les boutons de la page. Sur téléphone, il reste en bas à droite. */
function usePlaceDansLeMenu(pathname) {
  const [place, setPlace] = useState(null);
  useEffect(() => {
    let image = 0;
    const mesurer = () => {
      cancelAnimationFrame(image);
      image = requestAnimationFrame(() => {
        const r = document.querySelector(".co-nis")?.getBoundingClientRect();
        const ok = r && r.width > 60 && r.height > 60 && r.left >= 0;
        const n = ok ? { left: Math.round(r.left), top: Math.round(r.top), width: Math.round(r.width), height: Math.round(r.height) } : null;
        setPlace((p) => (JSON.stringify(p) === JSON.stringify(n) ? p : n));
      });
    };
    const premier = setTimeout(mesurer, 60);
    const observateur = new ResizeObserver(mesurer);
    observateur.observe(document.body);
    window.addEventListener("resize", mesurer);
    return () => {
      clearTimeout(premier);
      cancelAnimationFrame(image);
      observateur.disconnect();
      window.removeEventListener("resize", mesurer);
    };
  }, [pathname]);
  return place;
}
