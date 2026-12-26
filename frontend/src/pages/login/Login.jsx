import { useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import Navbar from "../home/Navbar";
import { ICONS, UI } from "../home/icons";
import { login } from "../../services/auth";
import "../home/Home.css"; // jetons de couleur, navbar et boutons communs
import "./Login.css";

import imgEtudiant from "./images/etudiant.jpg";
import imgEntreprise from "./images/entreprise.jpg";
import imgEnseignant from "./images/enseignant.jpg";
import imgCoordinateur from "./images/coordinateur.jpg";
import { direNis } from "../../components/nis";

const ROLES = [
  {
    id: "etudiant",
    label: "Étudiant",
    emailLabel: "Adresse e-mail académique",
    placeholder: "nom.prenom@ensa.ac.ma",
    hint: "Suivez vos candidatures, votre convention et vos rapports.",
    headline: "Entrez dans votre parcours",
    sub: "L'accès direct à votre avenir professionnel.",
    image: imgEtudiant,
    fit: "cover",
    objectPos: "center 10%",
    copyPos: "bottom",
    canRegister: true,
  },
  {
    id: "entreprise",
    label: "Entreprise",
    emailLabel: "Adresse e-mail professionnelle",
    placeholder: "contact@entreprise.ma",
    hint: "Publiez vos offres, gérez vos candidats et vos stagiaires.",
    headline: "Trouvez vos futurs talents",
    sub: "Publiez, recrutez et encadrez dans un seul espace.",
    image: imgEntreprise,
    fit: "cover",
    objectPos: "center 62%",
    copyPos: "tr",
    canRegister: true,
  },
  {
    id: "enseignant",
    label: "Enseignant",
    emailLabel: "Adresse e-mail académique",
    placeholder: "prenom.nom@ensa.ac.ma",
    hint: "Encadrez vos étudiants et suivez vos jurys de soutenance.",
    headline: "Accompagnez chaque projet",
    sub: "Rapports, encadrement et notes au même endroit.",
    image: imgEnseignant,
    fit: "contain",
    objectPos: "center",
    copyPos: "bottom",
    canRegister: false,
    creator: "le coordinateur de la filière",
  },
  {
    id: "coordinateur",
    label: "Coordinateur",
    emailLabel: "Adresse e-mail académique",
    placeholder: "coordinateur@ensa.ac.ma",
    hint: "Validez, planifiez et pilotez votre filière.",
    headline: "Pilotez votre filière",
    sub: "Comptes, conventions, soutenances et statistiques.",
    image: imgCoordinateur,
    fit: "contain",
    objectPos: "center",
    copyPos: "bottom",
    canRegister: false,
    creator: "l'administration",
  },
];

export default function Login() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();

  const requested = params.get("role");
  const role = ROLES.find((r) => r.id === requested) ?? ROLES[0];

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPwd, setShowPwd] = useState(false);
  const [remember, setRemember] = useState(false);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(params.get("expire") ? "Votre session a expiré : reconnectez-vous." : "");
  const [loading, setLoading] = useState(false);

  const chooseRole = (id) => {
    setParams({ role: id }, { replace: true });
    setErrors({});
    setServerError("");
  };

  const onSubmit = async (e) => {
    e.preventDefault();
    const next = {};
    if (!/^\S+@\S+\.\S+$/.test(email.trim())) next.email = "Saisissez une adresse e-mail valide.";
    if (!password) next.password = "Saisissez votre mot de passe.";
    setErrors(next);
    setServerError("");
    if (Object.keys(next).length) return;

    setLoading(true);
    try {
      const session = await login({ role: role.id, email: email.trim(), password, remember });
      navigate(`/espace/${role.id}`, { state: { session } });
    } catch (err) {
      setServerError(err.message || "Connexion impossible. Réessayez dans un instant.");
      // Conseil seulement si le serveur a répondu (identifiants refusés), pas s'il est injoignable
      const conseil = err.status >= 400 && err.status < 500 ? " Vérifie ton e-mail, ton mot de passe et le profil choisi." : "";
      direNis({ erreur: true, geste: "reflexion", texte: (err.message || "Connexion impossible.") + conseil, duree: 8000 });
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="home auth">
      <Navbar base="/" />

      <main className="auth__main">
        {/* ===== Côté formulaire ===== */}
        <section className="auth__form-side">
          <div className="auth__wrap">
            <h1>Connexion à la plateforme</h1>
            <p className="auth__sub">Accédez à votre espace NIStage ENSAKH • ENSA Khouribga</p>

            <div className="roles" role="tablist" aria-label="Type de compte">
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

            <form className="auth__card" data-incliner="doux" onSubmit={onSubmit} noValidate>
              {serverError && (
                <div className="auth__alert" role="alert">
                  {serverError}
                </div>
              )}

              <div className={`field ${errors.email ? "has-error" : ""}`}>
                <label htmlFor="email">{role.emailLabel}</label>
                <div className="field__box">
                  <span className="field__icon">{UI.mail}</span>
                  <input
                    id="email"
                    type="email"
                    autoComplete="username"
                    placeholder={role.placeholder}
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    aria-invalid={!!errors.email}
                  />
                </div>
                {errors.email && <span className="field__error">{errors.email}</span>}
              </div>

              <div className={`field ${errors.password ? "has-error" : ""}`}>
                <div className="field__row">
                  <label htmlFor="password">Mot de passe</label>
                  <a className="auth__link" href="/mot-de-passe-oublie">
                    Mot de passe oublié ?
                  </a>
                </div>
                <div className="field__box">
                  <span className="field__icon">{UI.lock}</span>
                  <input
                    id="password"
                    type={showPwd ? "text" : "password"}
                    autoComplete="current-password"
                    placeholder="••••••••"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    aria-invalid={!!errors.password}
                  />
                  <button
                    type="button"
                    className="field__toggle"
                    onClick={() => setShowPwd((v) => !v)}
                    aria-label={showPwd ? "Masquer le mot de passe" : "Afficher le mot de passe"}
                  >
                    {showPwd ? UI.eyeOff : UI.eye}
                  </button>
                </div>
                {errors.password && <span className="field__error">{errors.password}</span>}
              </div>

              <label className="remember">
                <input
                  type="checkbox"
                  checked={remember}
                  onChange={(e) => setRemember(e.target.checked)}
                />
                Se souvenir de moi
              </label>

              <button className="submit" type="submit" disabled={loading}>
                {loading ? (
                  <>
                    <span className="spinner" aria-hidden="true" /> Connexion…
                  </>
                ) : (
                  <>
                    Se connecter <span className="submit__arrow">{UI.arrow}</span>
                  </>
                )}
              </button>
            </form>

            <p className="auth__foot">
              {role.canRegister ? (
                <>
                  Pas encore de compte ?{" "}
                  <a className="auth__link" href={`/register/${role.id}`}>
                    Créer un compte
                  </a>
                </>
              ) : (
                <>Votre compte est créé par {role.creator}.</>
              )}
            </p>
          </div>
        </section>

        {/* ===== Côté visuel : une image + un slogan par profil ===== */}
        <aside className="auth__visual" data-parallaxe>
          {ROLES.map((r) => (
            <figure
              key={r.id}
              className={`slide slide--${r.fit} ${r.id === role.id ? "is-active" : ""}`}
              aria-hidden={r.id !== role.id}
            >
              <img
                className="slide__img"
                src={r.image}
                alt=""
                style={{ objectPosition: r.objectPos }}
              />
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