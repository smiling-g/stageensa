// Ajout hors cahier des charges : page publique « Vérifier un document ».
// On y arrive en scannant le QR code d'une convention, d'une fiche d'évaluation, d'une attestation ou d'un procès-verbal, ou en saisissant son code.
// Déposer le PDF contrôle qu'il est identique, octet par octet, au document émis (empreinte SHA-256).
import { useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import Navbar from "../home/Navbar";
import { UI } from "../home/icons";
import { api, getSession } from "../../services/api";
import { controleTaille, LIMITE_MO, tailleLisible } from "../../services/fichiers";
import "../home/Home.css";
import "../login/Login.css";
import "./Verifier.css";
import imgEntreprise from "../login/images/entreprise.webp";

const fmtJour = (d) => (d ? new Date(d).toLocaleDateString("fr-FR", { day: "2-digit", month: "long", year: "numeric" }) : null);

/** « 7kq2m9xa3pld » → « 7KQ2-M9XA-3PLD » pendant la saisie. */
function formaterCode(v) {
  const s = v.toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 12);
  return s.match(/.{1,4}/g)?.join("-") || "";
}

const ICONES = {
  ok: <path d="M7 12.5l3.2 3.2L17.5 8.5" />,
  attention: <><path d="M12 7.5v6" /><path d="M12 16.8v.2" /></>,
  ko: <><path d="M8.5 8.5l7 7" /><path d="M15.5 8.5l-7 7" /></>,
};

/** Page publique : on y arrive en scannant le QR code (/verifier/CODE), sans compte. */
export default function Verifier() {
  const { code } = useParams();
  const session = getSession();
  return (
    <div className="home auth">
      <Navbar base="/" />
      <main className="auth__main">
        <section className="auth__form-side">
          <div className="auth__wrap">
            <h1>Vérifier un document</h1>
            <p className="auth__sub">Convention, fiche d'évaluation, attestation de fin de stage ou procès-verbal de soutenance : vérifiez que le document est authentique et toujours valable.</p>
            <VerificationDocument key={code || ""} codeUrl={code} majUrl />
            <p className="auth__foot">
              {session ? (
                <Link className="auth__link" to={`/espace/${session.role}`}>← Retour à mon espace</Link>
              ) : (
                <Link className="auth__link" to="/">← Retour à l'accueil</Link>
              )}
            </p>
          </div>
        </section>
        <aside className="auth__visual">
          <figure className="slide slide--cover is-active">
            <img className="slide__img" src={imgEntreprise} alt="" style={{ objectPosition: "center 30%" }} />
            <figcaption className="slide__copy slide__copy--bottom">
              <span className="slide__bar" />
              <h2>Un document, une preuve</h2>
              <p>Chaque convention, fiche d'évaluation, attestation et procès-verbal porte un QR code unique. Si une seule lettre du PDF change, il n'est plus reconnu.</p>
            </figcaption>
          </figure>
        </aside>
      </main>
    </div>
  );
}

/**
 * L'outil de vérification (par le code ou par le fichier), utilisé sur la page publique et dans l'espace
 * du coordinateur et de l'enseignant. majUrl : sur la page publique, l'adresse devient /verifier/CODE.
 */
export function VerificationDocument({ codeUrl, majUrl = false }) {
  const [mode, setMode] = useState("code");
  const [code, setCode] = useState(codeUrl ? formaterCode(codeUrl) : "");
  const [fichier, setFichier] = useState(null);
  const [survol, setSurvol] = useState(false);
  const [resultat, setResultat] = useState(null);
  const [erreur, setErreur] = useState("");
  const [charge, setCharge] = useState(Boolean(codeUrl));
  const choix = useRef(null);

  // QR code scanné : la page s'ouvre sur /verifier/CODE et vérifie tout de suite
  useEffect(() => {
    if (!codeUrl) return undefined;
    let actif = true;
    api.get(`/api/public/verification/${encodeURIComponent(codeUrl)}`)
      .then((r) => actif && setResultat(r))
      .catch((e) => actif && setErreur(e.message))
      .finally(() => actif && setCharge(false));
    return () => {
      actif = false;
    };
  }, [codeUrl]);

  const lancer = async (requete) => {
    setErreur("");
    setResultat(null);
    setCharge(true);
    try {
      setResultat(await requete());
    } catch (e) {
      setErreur(e.message);
    } finally {
      setCharge(false);
    }
  };

  const verifierCode = (e) => {
    e.preventDefault();
    const brut = code.replace(/-/g, "");
    if (brut.length !== 12) return setErreur("Le code compte 12 caractères : il est imprimé en bas de chaque page du document.");
    if (majUrl) window.history.replaceState(null, "", `/verifier/${brut}`);
    lancer(() => api.get(`/api/public/verification/${brut}`));
  };

  const verifierFichier = (e) => {
    e.preventDefault();
    if (!fichier) return setErreur("Choisissez le fichier PDF à contrôler.");
    const trop = controleTaille([fichier]);
    if (trop) return setErreur(trop);
    lancer(() => api.envoyer("/api/public/verification", { fichier }));
  };

  // Le fichier choisi est contrôlé tout de suite : l'utilisateur sait avant d'envoyer s'il est trop lourd
  const choisir = (f) => {
    setFichier(f);
    setResultat(null);
    setErreur(controleTaille([f]) || "");
  };

  const changerMode = (m) => {
    setMode(m);
    setErreur("");
    setResultat(null);
  };

  return (
    <div className="verif-outil">
      <div className="verif-modes" role="tablist" aria-label="Méthode de vérification">
        <button type="button" role="tab" aria-selected={mode === "code"} className={mode === "code" ? "is-active" : ""} onClick={() => changerMode("code")}>Par le code</button>
        <button type="button" role="tab" aria-selected={mode === "fichier"} className={mode === "fichier" ? "is-active" : ""} onClick={() => changerMode("fichier")}>Par le fichier PDF</button>
      </div>

      {mode === "code" ? (
        <form className="auth__card" onSubmit={verifierCode} noValidate>
          {erreur && <div className="auth__alert" role="alert">{erreur}</div>}
          <div className="field">
            <label htmlFor="code">Code de vérification</label>
            <div className="field__box">
              <span className="field__icon">{UI.lock}</span>
              <input id="code" className="verif-code" inputMode="text" autoComplete="off" spellCheck={false} placeholder="7KQ2-M9XA-3PLD" value={code} onChange={(e) => setCode(formaterCode(e.target.value))} />
            </div>
            <p className="verif-aide">Imprimé en bas de chaque page, à côté du QR code.</p>
          </div>
          <BoutonEnvoi charge={charge} />
        </form>
      ) : (
        <form className="auth__card" onSubmit={verifierFichier} noValidate>
          {erreur && <div className="auth__alert" role="alert">{erreur}</div>}
          <div
            className={`verif-depot ${survol ? "is-over" : ""} ${fichier ? "has-file" : ""}`}
            role="button"
            tabIndex={0}
            onClick={() => choix.current?.click()}
            onKeyDown={(e) => (e.key === "Enter" || e.key === " ") && (e.preventDefault(), choix.current?.click())}
            onDragOver={(e) => (e.preventDefault(), setSurvol(true))}
            onDragLeave={() => setSurvol(false)}
            onDrop={(e) => {
              e.preventDefault();
              setSurvol(false);
              if (e.dataTransfer.files[0]) choisir(e.dataTransfer.files[0]);
            }}
          >
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z" /><path d="M14 3v5h5" /><path d="M12 17v-6" /><path d="M9.5 13.5L12 11l2.5 2.5" /></svg>
            <strong>{fichier ? fichier.name : "Déposez le PDF ici"}</strong>
            <span>{fichier ? `${tailleLisible(fichier.size)} · cliquez pour en choisir un autre` : `ou cliquez pour le choisir (PDF, ${LIMITE_MO} Mo maximum)`}</span>
            <input ref={choix} type="file" accept="application/pdf,.pdf" hidden onChange={(e) => e.target.files[0] && choisir(e.target.files[0])} />
          </div>
          <p className="verif-aide">Le fichier n'est pas enregistré : le site calcule seulement son empreinte et la compare à celles des documents émis.</p>
          <BoutonEnvoi charge={charge} />
        </form>
      )}

      {charge && !resultat && mode === "code" && codeUrl && <p className="auth__hint">Vérification en cours…</p>}
      {resultat && <Resultat r={resultat} />}
    </div>
  );
}

function BoutonEnvoi({ charge }) {
  return (
    <button className="submit" type="submit" disabled={charge}>
      {charge ? <><span className="spinner" aria-hidden="true" /> Vérification…</> : <>Vérifier <span className="submit__arrow">{UI.arrow}</span></>}
    </button>
  );
}

function Resultat({ r }) {
  const ton = r.etat === "AUTHENTIQUE" ? "ok" : r.etat === "ATTENTION" ? "attention" : "ko";
  const note = r.noteFinale != null ? `${r.noteFinale.toFixed(2).replace(".", ",")} / 20` : null;
  const lignes = [
    ["Document", r.type === "CONVENTION" ? "Convention de stage" : r.type === "PROCES_VERBAL" ? "Procès-verbal de soutenance" : r.type === "ATTESTATION" ? "Attestation de fin de stage" : r.type === "FICHE_EVALUATION" ? "Fiche d'évaluation du stagiaire" : null],
    ["Numéro", r.numero],
    ["Année universitaire", r.anneeUniversitaire],
    ["Étudiant(e)", r.etudiant],
    ["Filière", r.filiere],
    ["Entreprise", r.entreprise],
    ["Stage", r.typeStage],
    ["Période", r.dateDebut && `du ${fmtJour(r.dateDebut)} au ${fmtJour(r.dateFin)}`],
    ["Soutenance", fmtJour(r.dateSoutenance)],
    ["Note finale", note],
    ["Mention", r.mention],
    ["Décision", r.admis == null ? null : r.admis ? "Admis(e)" : "Ajourné(e)"],
    ["Version signée déposée le", fmtJour(r.dateSignature)],
    ["Document émis le", fmtJour(r.dateEmission)],
  ].filter(([, v]) => v);
  return (
    <div className={`verif-res verif-res--${ton}`} role="status" aria-live="polite">
      <div className="verif-res__tete">
        <svg className="verif-res__icone" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="10" />{ICONES[ton]}</svg>
        <div>
          <h2>{r.titre}</h2>
          <p>{r.message}</p>
        </div>
      </div>
      {r.controleFichier && r.authentique && (
        <p className="verif-res__preuve">Empreinte SHA-256 identique : le fichier n'a pas été modifié d'un seul octet depuis son émission.</p>
      )}
      {lignes.length > 0 && (
        <dl className="verif-res__infos">
          {lignes.map(([k, v]) => (
            <div key={k}>
              <dt>{k}</dt>
              <dd>{v}</dd>
            </div>
          ))}
        </dl>
      )}
      {r.etudiant && <p className="verif-res__note">Le nom de l'étudiant est abrégé pour protéger sa vie privée.</p>}
    </div>
  );
}
