// Valeur ajoutée : mot de passe oublié (demande du lien par e-mail, puis choix du nouveau mot de passe).
import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import Navbar from "../home/Navbar";
import { UI } from "../home/icons";
import { api } from "../../services/api";
import "../home/Home.css";
import "./Login.css";
import imgCoordinateur from "./images/coordinateur.webp";

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function Cadre({ titre, sous, children }) {
  return (
    <div className="home auth">
      <Navbar base="/" />
      <main className="auth__main">
        <section className="auth__form-side">
          <div className="auth__wrap">
            <h1>{titre}</h1>
            <p className="auth__sub">{sous}</p>
            {children}
            <p className="auth__foot">
              <Link className="auth__link" to="/login">← Retour à la connexion</Link>
            </p>
          </div>
        </section>
        <aside className="auth__visual">
          <figure className="slide slide--cover is-active">
            <img className="slide__img" src={imgCoordinateur} alt="" style={{ objectPosition: "center 20%" }} />
            <figcaption className="slide__copy slide__copy--bottom">
              <span className="slide__bar" />
              <h2>Un oubli, ça arrive</h2>
              <p>Le lien reçu par e-mail ne sert qu'une fois et expire au bout de 30 minutes.</p>
            </figcaption>
          </figure>
        </aside>
      </main>
    </div>
  );
}

function Bouton({ charge, bloque, texte, enCours }) {
  return (
    <button className="submit" type="submit" disabled={charge || bloque}>
      {charge ? <><span className="spinner" aria-hidden="true" /> {enCours}</> : <>{texte} <span className="submit__arrow">{UI.arrow}</span></>}
    </button>
  );
}

/** Étape 1 : saisir son adresse e-mail. */
export function MotDePasseOublie() {
  const [email, setEmail] = useState("");
  const [erreur, setErreur] = useState("");
  const [envoye, setEnvoye] = useState("");
  const [charge, setCharge] = useState(false);
  const envoyer = async (e) => {
    e.preventDefault();
    if (!EMAIL_RE.test(email.trim())) return setErreur("Saisissez une adresse e-mail valide.");
    setErreur("");
    setCharge(true);
    try {
      const r = await api.post("/api/auth/mot-de-passe-oublie", { email: email.trim() });
      setEnvoye(r.message);
    } catch (err) {
      setErreur(err.message);
    } finally {
      setCharge(false);
    }
  };
  return (
    <Cadre titre="Mot de passe oublié" sous="Indiquez l'adresse de votre compte : nous vous envoyons un lien pour en choisir un nouveau.">
      {envoye ? (
        <div className="auth__card">
          <div className="auth__alert auth__alert--ok" role="status">{envoye}</div>
          <p className="auth__hint">Pensez à regarder dans les courriers indésirables. Pas reçu ? Vous pouvez refaire une demande.</p>
          <button className="submit" type="button" onClick={() => setEnvoye("")}>Refaire une demande</button>
        </div>
      ) : (
        <form className="auth__card" onSubmit={envoyer} noValidate>
          {erreur && <div className="auth__alert" role="alert">{erreur}</div>}
          <div className="field">
            <label htmlFor="email">Adresse e-mail du compte</label>
            <div className="field__box">
              <span className="field__icon">{UI.mail}</span>
              <input id="email" type="email" autoComplete="username" placeholder="prenom.nom@exemple.ma" value={email} onChange={(e) => setEmail(e.target.value)} />
            </div>
          </div>
          <Bouton charge={charge} texte="Recevoir le lien" enCours="Envoi…" />
        </form>
      )}
    </Cadre>
  );
}

/** Étape 2 : depuis le lien de l'e-mail, choisir le nouveau mot de passe. */
export function ReinitialiserMotDePasse() {
  const [params] = useSearchParams();
  const jeton = params.get("jeton") || "";
  const [mdp, setMdp] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [voir, setVoir] = useState(false);
  const [erreur, setErreur] = useState(jeton ? "" : "Lien incomplet : ouvrez le lien reçu par e-mail.");
  const [fini, setFini] = useState("");
  const [charge, setCharge] = useState(false);
  const valider = async (e) => {
    e.preventDefault();
    if (mdp.length < 8) return setErreur("Le mot de passe doit contenir au moins 8 caractères.");
    if (mdp !== confirmation) return setErreur("Les deux mots de passe ne sont pas identiques.");
    setErreur("");
    setCharge(true);
    try {
      const r = await api.post("/api/auth/reinitialiser-mot-de-passe", { jeton, motDePasse: mdp });
      setFini(r.message);
    } catch (err) {
      setErreur(err.message);
    } finally {
      setCharge(false);
    }
  };
  return (
    <Cadre titre="Nouveau mot de passe" sous="Choisissez un mot de passe d'au moins 8 caractères.">
      {fini ? (
        <div className="auth__card">
          <div className="auth__alert auth__alert--ok" role="status">{fini}</div>
          <Link className="submit" to="/login" style={{ textDecoration: "none", display: "flex", justifyContent: "center" }}>Se connecter <span className="submit__arrow">{UI.arrow}</span></Link>
        </div>
      ) : (
        <form className="auth__card" onSubmit={valider} noValidate>
          {erreur && <div className="auth__alert" role="alert">{erreur} {erreur.includes("plus valable") && <Link className="auth__link" to="/mot-de-passe-oublie">Nouvelle demande</Link>}</div>}
          <div className="field">
            <label htmlFor="mdp">Nouveau mot de passe</label>
            <div className="field__box">
              <span className="field__icon">{UI.lock}</span>
              <input id="mdp" type={voir ? "text" : "password"} autoComplete="new-password" value={mdp} onChange={(e) => setMdp(e.target.value)} />
              <button type="button" className="field__toggle" onClick={() => setVoir((v) => !v)} aria-label={voir ? "Masquer" : "Afficher"}>{voir ? UI.eyeOff : UI.eye}</button>
            </div>
          </div>
          <div className="field">
            <label htmlFor="confirmation">Confirmer le mot de passe</label>
            <div className="field__box">
              <span className="field__icon">{UI.lock}</span>
              <input id="confirmation" type={voir ? "text" : "password"} autoComplete="new-password" value={confirmation} onChange={(e) => setConfirmation(e.target.value)} />
            </div>
          </div>
          <Bouton charge={charge} bloque={!jeton} texte="Enregistrer" enCours="Enregistrement…" />
        </form>
      )}
    </Cadre>
  );
}
