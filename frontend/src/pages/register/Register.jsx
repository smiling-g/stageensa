import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import Navbar from "../home/Navbar";
import { ICONS, UI } from "../home/icons";
import { registerCompany, registerStudent, verifyStudent, SECTEURS, VILLES } from "../../services/register";
import "../home/Home.css";
import "../login/Login.css"; // styles communs : champs, onglets, visuel
import "./Register.css";

import imgEtudiant from "../login/images/etudiant.webp";
import imgEntreprise from "../login/images/entreprise.webp";
import { anneeCycle } from "../espace/libelles";

const ROLES = [
  {
    id: "etudiant",
    label: "Étudiant",
    hint: "Utilisez votre numéro étudiant et votre e-mail universitaire : vos informations sont vérifiées automatiquement.",
    headline: "Rejoignez votre parcours",
    sub: "Votre espace stages et PFE en quelques minutes.",
    image: imgEtudiant,
    objectPos: "center 10%",
    copyPos: "bottom",
  },
  {
    id: "entreprise",
    label: "Entreprise",
    hint: "Créez le compte de votre entreprise. Il sera validé par le coordinateur avant la publication d'offres.",
    headline: "Recrutez les talents de demain",
    sub: "Publiez vos offres et encadrez vos stagiaires.",
    image: imgEntreprise,
    objectPos: "center 62%",
    copyPos: "tr",
  },
];

const EMAIL_RE = /^\S+@\S+\.\S+$/;

/* ----- Force du mot de passe ----- */
function strength(pwd) {
  let score = 0;
  if (pwd.length >= 8) score++;
  if (/[a-z]/.test(pwd) && /[A-Z]/.test(pwd)) score++;
  if (/\d/.test(pwd)) score++;
  if (/[^A-Za-z0-9]/.test(pwd) || pwd.length >= 12) score++;
  return pwd ? Math.max(score, 1) : 0;
}
const STRENGTH_LABELS = ["", "Faible", "Moyen", "Bon", "Excellent"];

function PasswordMeter({ value }) {
  const s = strength(value);
  return (
    <div className="meter" data-level={s} aria-live="polite">
      <div className="meter__bars">
        {[1, 2, 3, 4].map((i) => (
          <i key={i} className={i <= s ? "on" : ""} />
        ))}
      </div>
      <span>{s ? `Mot de passe : ${STRENGTH_LABELS[s]}` : "Au moins 8 caractères"}</span>
    </div>
  );
}

/* ----- Champ réutilisable ----- */
function Field({ id, label, icon, error, hint, children }) {
  return (
    <div className={`field ${error ? "has-error" : ""}`}>
      <label htmlFor={id}>{label}</label>
      <div className="field__box">
        {icon && <span className="field__icon">{icon}</span>}
        {children}
      </div>
      {error ? <span className="field__error">{error}</span> : hint && <span className="field__hint">{hint}</span>}
    </div>
  );
}

/* ----- Liste déroulante personnalisée (accessible au clavier) ----- */
function Dropdown({ id, label, icon, value, options, onChange, placeholder = "Choisir…", error }) {
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const wrapRef = useRef(null);
  const listRef = useRef(null);

  // fermeture au clic à l'extérieur
  useEffect(() => {
    if (!open) return;
    const onDown = (e) => {
      if (!wrapRef.current?.contains(e.target)) setOpen(false);
    };
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, [open]);

  // garde l'option active visible dans la liste
  useEffect(() => {
    const list = listRef.current;
    const el = list?.children[active];
    if (!open || !el) return;
    if (el.offsetTop < list.scrollTop) list.scrollTop = el.offsetTop - 4;
    else if (el.offsetTop + el.offsetHeight > list.scrollTop + list.clientHeight)
      list.scrollTop = el.offsetTop + el.offsetHeight - list.clientHeight + 4;
  }, [open, active]);

  const openList = () => {
    setActive(Math.max(options.indexOf(value), 0));
    setOpen(true);
  };
  const choose = (opt) => {
    onChange(opt);
    setOpen(false);
  };

  const onKeyDown = (e) => {
    if (!open) {
      if (["ArrowDown", "ArrowUp", "Enter", " "].includes(e.key)) {
        e.preventDefault();
        openList();
      }
      return;
    }
    switch (e.key) {
      case "Escape":
        e.preventDefault();
        setOpen(false);
        break;
      case "ArrowDown":
        e.preventDefault();
        setActive((i) => Math.min(i + 1, options.length - 1));
        break;
      case "ArrowUp":
        e.preventDefault();
        setActive((i) => Math.max(i - 1, 0));
        break;
      case "Home":
        e.preventDefault();
        setActive(0);
        break;
      case "End":
        e.preventDefault();
        setActive(options.length - 1);
        break;
      case "Enter":
      case " ":
        e.preventDefault();
        if (active >= 0) choose(options[active]);
        break;
      case "Tab":
        setOpen(false);
        break;
      default:
        if (e.key.length === 1) {
          const k = e.key.toLowerCase();
          const next = options.findIndex((o, i) => i > active && o.toLowerCase().startsWith(k));
          const first = options.findIndex((o) => o.toLowerCase().startsWith(k));
          const idx = next >= 0 ? next : first;
          if (idx >= 0) setActive(idx);
        }
    }
  };

  return (
    <div className={`field ${error ? "has-error" : ""}`}>
      <label id={`${id}-label`} htmlFor={id}>
        {label}
      </label>
      <div className="dd" ref={wrapRef}>
        <button
          type="button"
          id={id}
          className={`field__box dd__trigger ${open ? "is-open" : ""}`}
          aria-haspopup="listbox"
          aria-expanded={open}
          aria-labelledby={`${id}-label`}
          aria-activedescendant={open && active >= 0 ? `${id}-opt-${active}` : undefined}
          aria-invalid={!!error}
          onClick={() => (open ? setOpen(false) : openList())}
          onKeyDown={onKeyDown}
        >
          {icon && <span className="field__icon">{icon}</span>}
          <span className={`dd__value ${value ? "" : "is-placeholder"}`}>{value || placeholder}</span>
          <svg className="dd__chev" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 9l6 6 6-6" />
          </svg>
        </button>

        {open && (
          <ul className="dd__list" role="listbox" aria-labelledby={`${id}-label`} ref={listRef}>
            {options.map((opt, i) => (
              <li
                key={opt}
                id={`${id}-opt-${i}`}
                role="option"
                aria-selected={opt === value}
                className={`dd__opt ${i === active ? "is-active" : ""} ${opt === value ? "is-selected" : ""} ${opt === "Autre" ? "is-other" : ""}`}
                onMouseEnter={() => setActive(i)}
                onMouseDown={(e) => e.preventDefault()}
                onClick={() => choose(opt)}
              >
                <span>{opt === "Autre" ? "Autre (préciser)" : opt}</span>
                {opt === value && <span className="dd__tick">{UI.check}</span>}
              </li>
            ))}
          </ul>
        )}
      </div>
      {error && <span className="field__error">{error}</span>}
    </div>
  );
}

function PasswordField({ id, label, value, onChange, error, show, onToggle, autoComplete }) {
  return (
    <Field id={id} label={label} icon={UI.lock} error={error}>
      <input
        id={id}
        type={show ? "text" : "password"}
        autoComplete={autoComplete}
        placeholder="••••••••"
        value={value}
        onChange={onChange}
        aria-invalid={!!error}
      />
      <button
        type="button"
        className="field__toggle"
        onClick={onToggle}
        aria-label={show ? "Masquer le mot de passe" : "Afficher le mot de passe"}
      >
        {show ? UI.eyeOff : UI.eye}
      </button>
    </Field>
  );
}

/* ----- Écran de succès ----- */
function Success({ role, email }) {
  const isStudent = role === "etudiant";
  return (
    <div className="done">
      <svg className="done__check" viewBox="0 0 52 52" aria-hidden="true">
        <circle cx="26" cy="26" r="23" />
        <path d="M15 27l8 8 14-16" />
      </svg>
      <h2>{isStudent ? "Compte créé !" : "Demande envoyée !"}</h2>
      {isStudent ? (
        <p>
          Votre compte <strong>{email}</strong> est prêt : connectez-vous dès maintenant pour chercher votre stage.
        </p>
      ) : (
        <p>
          Votre compte est <strong>en attente de validation</strong> par le coordinateur. Vous pouvez vous connecter dès
          maintenant, mais vous pourrez publier des offres seulement après validation.
        </p>
      )}
      <Link className="submit done__btn" to={`/login?role=${role}`}>
        Aller à la connexion <span className="submit__arrow">{UI.arrow}</span>
      </Link>
    </div>
  );
}

export default function Register() {
  const { role: roleParam } = useParams();
  const navigate = useNavigate();
  const role = ROLES.find((r) => r.id === roleParam) ?? ROLES[0];

  const [student, setStudent] = useState({ numero: "", email: "", password: "", confirm: "", terms: false });
  const [company, setCompany] = useState({
    nom: "", secteur: "", secteurAutre: "", ville: "", villeAutre: "", responsable: "", email: "", password: "", confirm: "", terms: false,
  });
  const [showPwd, setShowPwd] = useState(false);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [loading, setLoading] = useState(false);
  const [done, setDone] = useState(null); // { role, email }
  const [check, setCheck] = useState({ status: "idle" }); // vérification en direct (étudiant)

  const setS = (k) => (e) => setStudent((s) => ({ ...s, [k]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));
  const setC = (k) => (e) => setCompany((s) => ({ ...s, [k]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  const chooseRole = (id) => {
    navigate(`/register/${id}`, { replace: true });
    setErrors({});
    setServerError("");
  };

  /* Vérification en direct : numéro + e-mail contre la liste de l'école */
  useEffect(() => {
    if (role.id !== "etudiant") return;
    const numero = student.numero.trim();
    const email = student.email.trim();
    if (!numero || !EMAIL_RE.test(email)) {
      setCheck({ status: "idle" });
      return;
    }
    setCheck({ status: "loading" });
    let cancelled = false;
    const t = setTimeout(async () => {
      const info = await verifyStudent({ numero, email });
      if (!cancelled) setCheck(info ? { status: "ok", info } : { status: "fail" });
    }, 500);
    return () => {
      cancelled = true;
      clearTimeout(t);
    };
  }, [student.numero, student.email, role.id]);

  const validate = () => {
    const e = {};
    const f = role.id === "etudiant" ? student : company;
    if (role.id === "etudiant") {
      if (!student.numero.trim()) e.numero = "Saisissez votre numéro étudiant.";
    } else {
      if (!company.nom.trim()) e.nom = "Saisissez la raison sociale.";
      if (!company.secteur) e.secteur = "Choisissez un secteur.";
      if (!company.ville) e.ville = "Choisissez une ville.";
      if (company.secteur === "Autre" && !company.secteurAutre.trim()) e.secteurAutre = "Précisez votre secteur d'activité.";
      if (company.ville === "Autre" && !company.villeAutre.trim()) e.villeAutre = "Précisez la ville.";
      if (!company.responsable.trim()) e.responsable = "Saisissez le nom du responsable.";
    }
    if (!EMAIL_RE.test(f.email.trim())) e.email = "Saisissez une adresse e-mail valide.";
    if (f.password.length < 8) e.password = "Au moins 8 caractères.";
    if (f.confirm !== f.password) e.confirm = "Les mots de passe ne correspondent pas.";
    if (!f.terms) e.terms = "Vous devez accepter les conditions d'utilisation.";
    return e;
  };

  const onSubmit = async (ev) => {
    ev.preventDefault();
    const e = validate();
    setErrors(e);
    setServerError("");
    if (Object.keys(e).length) return;

    setLoading(true);
    try {
      if (role.id === "etudiant") {
        const r = await registerStudent({ numero: student.numero, email: student.email, password: student.password });
        setDone({ role: "etudiant", email: r.email });
      } else {
        const r = await registerCompany({
          ...company,
          secteur: company.secteur === "Autre" ? company.secteurAutre.trim() : company.secteur,
          ville: company.ville === "Autre" ? company.villeAutre.trim() : company.ville,
        });
        setDone({ role: "entreprise", email: r.email });
      }
    } catch (err) {
      setServerError(err.message || "Inscription impossible. Réessayez dans un instant.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="home auth register">
      <Navbar base="/" />

      <main className="auth__main">
        {/* ===== Formulaire ===== */}
        <section className="auth__form-side">
          <div className="auth__wrap auth__wrap--wide">
            {done ? (
              <div className="auth__card">
                <Success role={done.role} email={done.email} />
              </div>
            ) : (
              <>
                <h1>Créer un compte</h1>
                <p className="auth__sub">Rejoignez la plateforme NIStage ENSAKH • ENSA Khouribga</p>

                <div className="roles roles--two" role="tablist" aria-label="Type de compte">
                  {ROLES.map((r) => (
                    <button
                      key={r.id}
                      type="button"
                      role="tab"
                      aria-selected={r.id === role.id}
                      className={`roles__btn ${r.id === role.id ? "is-active" : ""}`}
                      onClick={() => chooseRole(r.id)}
                    >
                      <span className="roles__icon">{ICONS[r.id]}</span>
                      {r.label}
                    </button>
                  ))}
                </div>
                <p className="auth__hint" key={role.id}>
                  {role.hint}
                </p>

                <form className="auth__card" onSubmit={onSubmit} noValidate>
                  {serverError && (
                    <div className="auth__alert" role="alert">
                      {serverError}
                    </div>
                  )}

                  {role.id === "etudiant" ? (
                    <>
                      <Field id="numero" label="Numéro étudiant" icon={UI.id} error={errors.numero}>
                        <input
                          id="numero"
                          inputMode="numeric"
                          autoComplete="off"
                          placeholder="ex. 2201234"
                          value={student.numero}
                          onChange={setS("numero")}
                          aria-invalid={!!errors.numero}
                        />
                      </Field>

                      <Field
                        id="s-email"
                        label="E-mail universitaire"
                        icon={UI.mail}
                        error={errors.email || (check.status === "fail" ? "Numéro étudiant ou e-mail non reconnu. Vérifiez vos informations ou contactez votre coordinateur." : "")}
                      >
                        <input
                          id="s-email"
                          type="email"
                          autoComplete="username"
                          placeholder="prenom.nom@usms.ac.ma"
                          value={student.email}
                          onChange={setS("email")}
                          aria-invalid={!!errors.email}
                        />
                      </Field>

                      {/* Vérification en direct */}
                      {check.status === "loading" && (
                        <div className="verify verify--loading" role="status">
                          <span className="spinner spinner--dark" aria-hidden="true" /> Vérification dans la liste de l'école…
                        </div>
                      )}
                      {check.status === "ok" && (
                        <div className="verify verify--ok" role="status">
                          <span className="verify__badge">{UI.check}</span>
                          <div className="verify__body">
                            <strong>
                              {check.info.prenom} {check.info.nom}
                            </strong>
                            <div className="verify__chips">
                              <span>Filière {check.info.filiere}</span>
                              <span>{anneeCycle(check.info.annee)}</span>
                              {check.info.derniereAnnee && <span className="chip-red">Dernière année · accès PFE</span>}
                            </div>
                            <small>Informations fournies par l'école, non modifiables.</small>
                          </div>
                        </div>
                      )}

                      <PasswordField
                        id="s-pwd"
                        label="Mot de passe"
                        value={student.password}
                        onChange={setS("password")}
                        error={errors.password}
                        show={showPwd}
                        onToggle={() => setShowPwd((v) => !v)}
                        autoComplete="new-password"
                      />
                      <PasswordMeter value={student.password} />
                      <PasswordField
                        id="s-confirm"
                        label="Confirmer le mot de passe"
                        value={student.confirm}
                        onChange={setS("confirm")}
                        error={errors.confirm}
                        show={showPwd}
                        onToggle={() => setShowPwd((v) => !v)}
                        autoComplete="new-password"
                      />
                    </>
                  ) : (
                    <>
                      <p className="section-label">L'entreprise</p>
                      <Field id="nom" label="Raison sociale" icon={ICONS.entreprise} error={errors.nom}>
                        <input
                          id="nom"
                          autoComplete="organization"
                          placeholder="ex. OCP Group"
                          value={company.nom}
                          onChange={setC("nom")}
                          aria-invalid={!!errors.nom}
                        />
                      </Field>

                      <div className="grid2">
                        <Dropdown
                          id="secteur"
                          label="Secteur d'activité"
                          value={company.secteur}
                          options={SECTEURS}
                          onChange={(v) => setCompany((c) => ({ ...c, secteur: v }))}
                          error={errors.secteur}
                        />
                        <Dropdown
                          id="ville"
                          label="Ville"
                          icon={UI.pin}
                          value={company.ville}
                          options={VILLES}
                          onChange={(v) => setCompany((c) => ({ ...c, ville: v }))}
                          error={errors.ville}
                        />
                      </div>

                      {company.secteur === "Autre" && (
                        <div className="reveal">
                          <Field id="secteurAutre" label="Précisez votre secteur" error={errors.secteurAutre}>
                            <input
                              id="secteurAutre"
                              autoFocus
                              placeholder="ex. Aéronautique"
                              value={company.secteurAutre}
                              onChange={setC("secteurAutre")}
                              aria-invalid={!!errors.secteurAutre}
                            />
                          </Field>
                        </div>
                      )}
                      {company.ville === "Autre" && (
                        <div className="reveal">
                          <Field id="villeAutre" label="Précisez la ville" icon={UI.pin} error={errors.villeAutre}>
                            <input
                              id="villeAutre"
                              autoFocus
                              placeholder="ex. Safi"
                              value={company.villeAutre}
                              onChange={setC("villeAutre")}
                              aria-invalid={!!errors.villeAutre}
                            />
                          </Field>
                        </div>
                      )}

                      <p className="section-label">Le responsable</p>
                      <Field id="responsable" label="Nom du responsable" icon={UI.user} error={errors.responsable}>
                        <input
                          id="responsable"
                          autoComplete="name"
                          placeholder="Prénom Nom"
                          value={company.responsable}
                          onChange={setC("responsable")}
                          aria-invalid={!!errors.responsable}
                        />
                      </Field>
                      <Field id="c-email" label="E-mail professionnel" icon={UI.mail} error={errors.email}>
                        <input
                          id="c-email"
                          type="email"
                          autoComplete="username"
                          placeholder="contact@entreprise.ma"
                          value={company.email}
                          onChange={setC("email")}
                          aria-invalid={!!errors.email}
                        />
                      </Field>

                      <PasswordField
                        id="c-pwd"
                        label="Mot de passe"
                        value={company.password}
                        onChange={setC("password")}
                        error={errors.password}
                        show={showPwd}
                        onToggle={() => setShowPwd((v) => !v)}
                        autoComplete="new-password"
                      />
                      <PasswordMeter value={company.password} />
                      <PasswordField
                        id="c-confirm"
                        label="Confirmer le mot de passe"
                        value={company.confirm}
                        onChange={setC("confirm")}
                        error={errors.confirm}
                        show={showPwd}
                        onToggle={() => setShowPwd((v) => !v)}
                        autoComplete="new-password"
                      />

                      <div className="note">
                        <span className="note__icon">{UI.shield}</span>
                        <p>
                          Votre compte sera <strong>validé par le coordinateur</strong>. Tant qu'il n'est pas validé, vous
                          pouvez vous connecter mais pas publier d'offres.
                        </p>
                      </div>
                    </>
                  )}

                  <label className={`remember terms ${errors.terms ? "has-error" : ""}`}>
                    <input
                      type="checkbox"
                      checked={role.id === "etudiant" ? student.terms : company.terms}
                      onChange={role.id === "etudiant" ? setS("terms") : setC("terms")}
                    />
                    <span>
                      J'accepte les <a className="auth__link" href="#conditions">conditions d'utilisation</a>
                    </span>
                  </label>
                  {errors.terms && <span className="field__error terms__error">{errors.terms}</span>}

                  <button className="submit" type="submit" disabled={loading}>
                    {loading ? (
                      <>
                        <span className="spinner" aria-hidden="true" /> Création…
                      </>
                    ) : (
                      <>
                        {role.id === "etudiant" ? "Créer mon compte" : "Envoyer ma demande"}{" "}
                        <span className="submit__arrow">{UI.arrow}</span>
                      </>
                    )}
                  </button>
                </form>

                <p className="auth__foot">
                  Déjà un compte ?{" "}
                  <Link className="auth__link" to={`/login?role=${role.id}`}>
                    Se connecter
                  </Link>
                </p>
              </>
            )}
          </div>
        </section>

        {/* ===== Visuel ===== */}
        <aside className="auth__visual" data-parallaxe>
          {ROLES.map((r) => (
            <figure
              key={r.id}
              className={`slide slide--cover ${r.id === role.id ? "is-active" : ""}`}
              aria-hidden={r.id !== role.id}
            >
              <img className="slide__img" src={r.image} alt="" style={{ objectPosition: r.objectPos }} />
              <figcaption className={`slide__copy slide__copy--${r.copyPos}`}>
                <span className="slide__bar" />
                <h2>{r.headline}</h2>
                <p>{r.sub}</p>
              </figcaption>
            </figure>
          ))}
        </aside>
      </main>
    </div>
  );
}