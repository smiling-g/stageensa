// F1.5, F1.6 : profil de l'utilisateur, CV (étudiant), tuteurs (entreprise), mot de passe.
import { useEffect, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { SECTEURS, VILLES } from "../../services/register";
import { confirmer } from "./confirmer";
import { CarteSignatures } from "./Signatures";
import { Bouton, BoutonPdf, Carte, Champ, Chargement, EnTete, Fenetre, Recherche, Tableau, useApi, useToast } from "./ui";
import { anneeCycle } from "./libelles";

function MotDePasse({ action }) {
  const [f, setF] = useState({ ancien: "", nouveau: "", confirmation: "" });
  const [err, setErr] = useState("");
  const envoyer = async (e) => {
    e.preventDefault();
    if (f.nouveau.length < 8) return setErr("Au moins 8 caractères.");
    if (f.nouveau !== f.confirmation) return setErr("Les mots de passe ne correspondent pas.");
    setErr("");
    if (await action(() => api.put("/api/profil/mot-de-passe", { ancien: f.ancien, nouveau: f.nouveau }), "Mot de passe modifié."))
      setF({ ancien: "", nouveau: "", confirmation: "" });
  };
  return (
    <Carte titre="Mot de passe" extra={<small>stocké haché (BCrypt)</small>}>
      <form className="es-form es-form--one" onSubmit={envoyer}>
        <Champ label="Mot de passe actuel"><input type="password" autoComplete="current-password" value={f.ancien} onChange={(e) => setF({ ...f, ancien: e.target.value })} required /></Champ>
        <Champ label="Nouveau mot de passe" erreur={err}><input type="password" autoComplete="new-password" value={f.nouveau} onChange={(e) => setF({ ...f, nouveau: e.target.value })} required /></Champ>
        <Champ label="Confirmation"><input type="password" autoComplete="new-password" value={f.confirmation} onChange={(e) => setF({ ...f, confirmation: e.target.value })} required /></Champ>
        <div><button className="co-btn co-btn--primary" type="submit">Changer le mot de passe</button></div>
      </form>
    </Carte>
  );
}

function ProfilEtudiant({ moi, setMoi, action, montrer }) {
  const competences = useApi("/api/referentiel/competences");
  const [choix, setChoix] = useState(moi?.competenceIds || []);
  const [liens, setLiens] = useState(moi?.liensProfessionnels || "");
  useEffect(() => {
    setChoix(moi?.competenceIds || []);
    setLiens(moi?.liensProfessionnels || "");
  }, [moi]);
  const enregistrer = async () => {
    const r = await action(() => api.put("/api/profil/etudiant", { competenceIds: choix, liensProfessionnels: liens }), "Profil enregistré.");
    if (r) setMoi(r);
  };
  const cv = async (e) => {
    const fichier = e.target.files[0];
    if (!fichier) return;
    const r = await action(() => api.envoyer("/api/profil/cv", { fichier }), "CV enregistré : il sera joint à vos candidatures.");
    if (r) setMoi(r);
    e.target.value = "";
  };
  return (
    <div className="es-grid2">
      <Carte titre="Mes informations" extra={<small>issues de la liste de l'école</small>}>
        <dl className="co-dl">
          {[["Nom", moi?.nomComplet], ["Numéro étudiant", moi?.numeroEtudiant], ["E-mail", moi?.email], ["Filière", moi?.filiere],
            ["Année", moi?.anneeEtude ? `${anneeCycle(moi.anneeEtude)}${moi.derniereAnnee ? " (PFE possible)" : ""}` : "—"]].map(([k, v]) => (
            <div key={k}><dt>{k}</dt><dd>{v || "—"}</dd></div>
          ))}
        </dl>
        <div className="es-section">
          <h4>CV (PDF, {LIMITE_MO} Mo maximum)</h4>
          <div className="es-inline">
            {moi?.cvDisponible && <BoutonPdf chemin="/api/profil/cv" onErreur={(m) => montrer(m, true)}>Voir mon CV</BoutonPdf>}
            <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>
              {moi?.cvDisponible ? "Remplacer le CV" : "Déposer mon CV"}
              <input type="file" accept="application/pdf" hidden onChange={cv} />
            </label>
          </div>
        </div>
      </Carte>
      <Carte titre="Compétences et liens">
        <div className="es-checks">
          {(competences.data || []).map((c) => (
            <label key={c.id} className={`es-check ${choix.includes(c.id) ? "is-on" : ""}`}>
              <input type="checkbox" checked={choix.includes(c.id)} onChange={() => setChoix((l) => (l.includes(c.id) ? l.filter((x) => x !== c.id) : [...l, c.id]))} />
              {c.nom}
            </label>
          ))}
        </div>
        <div className="es-section">
          <Champ label="Liens professionnels" aide="LinkedIn, GitHub, portfolio…">
            <textarea rows={3} value={liens} onChange={(e) => setLiens(e.target.value)} />
          </Champ>
        </div>
        <div className="es-actions"><Bouton variante="primary" icone="check" onClick={enregistrer}>Enregistrer</Bouton></div>
      </Carte>
    </div>
  );
}

// Logo de l'entreprise : affiché en haut à droite du PDF de la convention (sinon, logo NIStage ENSAKH)
function LogoEntreprise({ moi, setMoi, action }) {
  const [apercu, setApercu] = useState(null);
  const present = moi?.logoDisponible;
  useEffect(() => {
    if (!present) return undefined;
    let url = null;
    api.image("/api/profil/logo").then((u) => { url = u; setApercu(u); }).catch(() => setApercu(null));
    return () => url && URL.revokeObjectURL(url);
  }, [present, moi]);
  const deposer = async (e) => {
    const fichier = e.target.files[0];
    if (!fichier) return;
    const r = await action(() => api.envoyer("/api/profil/logo", { fichier }, "POST", 1), "Logo enregistré : il figurera sur vos prochaines conventions.");
    if (r) setMoi(r);
    e.target.value = "";
  };
  const retirer = async () => {
    const r = await action(() => api.del("/api/profil/logo"), "Logo retiré.");
    if (r) { setMoi(r); setApercu(null); }
  };
  return (
    <div className="es-section">
      <h4>Logo (PNG ou JPG, 1 Mo maximum)</h4>
      <p className="es-muted" style={{ margin: "0 0 10px" }}>Il apparaît en haut des conventions de stage validées après son dépôt.</p>
      <div className="es-inline" style={{ alignItems: "center", gap: 12 }}>
        {present && apercu && (
          <img src={apercu} alt="Logo de l'entreprise" style={{ height: 56, maxWidth: 140, objectFit: "contain", background: "#fff", border: "1px solid var(--es-bord, #e3d3d3)", borderRadius: 8, padding: 4 }} />
        )}
        <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>
          {present ? "Remplacer le logo" : "Déposer un logo"}
          <input type="file" accept="image/png,image/jpeg" hidden onChange={deposer} />
        </label>
        {present && <Bouton icone="x" onClick={retirer}>Retirer</Bouton>}
      </div>
    </div>
  );
}

function ProfilEntreprise({ moi, setMoi, action }) {
  const [f, setF] = useState({ raisonSociale: "", secteur: "", ville: "", responsable: "" });
  useEffect(() => {
    if (moi) setF({ raisonSociale: moi.raisonSociale || "", secteur: moi.secteur || "", ville: moi.ville || "", responsable: moi.responsable || "" });
  }, [moi]);
  const secteurs = SECTEURS.includes(f.secteur) || !f.secteur ? SECTEURS : [f.secteur, ...SECTEURS];
  const villes = VILLES.includes(f.ville) || !f.ville ? VILLES : [f.ville, ...VILLES];
  return (
    <div className="es-grid2">
      <Carte titre="Informations de l'entreprise">
        <div className="es-form">
          <Champ label="Raison sociale" large><input value={f.raisonSociale} onChange={(e) => setF({ ...f, raisonSociale: e.target.value })} /></Champ>
          <Champ label="Secteur"><select value={f.secteur} onChange={(e) => setF({ ...f, secteur: e.target.value })}>{secteurs.map((s) => <option key={s}>{s}</option>)}</select></Champ>
          <Champ label="Ville"><select value={f.ville} onChange={(e) => setF({ ...f, ville: e.target.value })}>{villes.map((s) => <option key={s}>{s}</option>)}</select></Champ>
          <Champ label="Responsable" large><input value={f.responsable} onChange={(e) => setF({ ...f, responsable: e.target.value })} /></Champ>
        </div>
        <div className="es-actions">
          <Bouton variante="primary" icone="check" onClick={async () => { const r = await action(() => api.put("/api/profil/entreprise", f), "Profil enregistré."); if (r) setMoi(r); }}>Enregistrer</Bouton>
        </div>
        <LogoEntreprise moi={moi} setMoi={setMoi} action={action} />
      </Carte>
      <Tuteurs action={action} />
    </div>
  );
}

const TUTEUR_VIDE = { nom: "", prenom: "", email: "", telephone: "", fonction: "" };

/** Tuteurs de l'entreprise : ajout sans doublon, correction, suppression (refusée pendant un stage). */
function Tuteurs({ action }) {
  const tuteurs = useApi("/api/tuteurs");
  const [form, setForm] = useState(null); // null : fermé ; sans id : ajout ; avec id : correction
  const [q, setQ] = useState("");
  const liste = (tuteurs.data || []).filter((x) => [x.prenom, x.nom, x.email, x.fonction].join(" ").toLowerCase().includes(q.trim().toLowerCase()));
  const supprimer = async (x) => {
    const nom = `${x.prenom || ""} ${x.nom}`.trim();
    if (!(await confirmer("S'il a déjà suivi des stages terminés, il quitte seulement votre liste : ses anciennes conventions gardent son nom.", { titre: `Supprimer ${nom} ?`, libelle: "Supprimer", danger: true }))) return;
    if (await action(() => api.del(`/api/tuteurs/${x.id}`), "Tuteur supprimé de votre liste.")) tuteurs.recharger();
  };
  return (
    <Carte titre="Tuteurs en entreprise" extra={<Bouton variante="primary" onClick={() => setForm({ ...TUTEUR_VIDE })}>Ajouter un tuteur</Bouton>}>
      {(tuteurs.data || []).length > 5 && <Recherche valeur={q} onChange={setQ} placeholder="Nom, fonction…" />}
      <Chargement etat={tuteurs}>
        {() => (
          <Tableau
            colonnes={[
              { label: "Tuteur", cell: (x) => <><strong>{x.prenom} {x.nom}</strong><small>{[x.fonction, x.email, x.telephone].filter(Boolean).join(" · ") || "—"}</small></> },
              { label: "Actions", cell: (x) => <div className="es-inline"><Bouton onClick={() => setForm({ ...TUTEUR_VIDE, ...Object.fromEntries(Object.entries(x).map(([k, v]) => [k, v ?? ""])) })}>Modifier</Bouton><Bouton variante="danger" onClick={() => supprimer(x)}>Supprimer</Bouton></div> },
            ]}
            lignes={liste}
            compact
            vide="Aucun tuteur : ajoutez-en un pour compléter vos conventions."
          />
        )}
      </Chargement>
      {form && (
        <FormTuteur tuteur={form} onFermer={() => setForm(null)}
          onValider={async ({ id, ...corps }) => {
            const ok = await action(() => (id ? api.put(`/api/tuteurs/${id}`, corps) : api.post("/api/tuteurs", corps)), id ? "Tuteur modifié." : "Tuteur ajouté.");
            if (ok) (setForm(null), tuteurs.recharger());
          }} />
      )}
    </Carte>
  );
}

function FormTuteur({ tuteur, onFermer, onValider }) {
  const [t, setT] = useState(tuteur);
  const [erreur, setErreur] = useState("");
  const maj = (k) => (e) => (setT({ ...t, [k]: e.target.value }), setErreur(""));
  const valider = () => (!t.nom.trim() || !t.prenom.trim() || !t.email.trim() ? setErreur("Le prénom, le nom et l'e-mail sont obligatoires.") : onValider(t));
  return (
    <Fenetre titre={t.id ? "Modifier le tuteur" : "Nouveau tuteur"} onFermer={onFermer}
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" icone="check" onClick={valider}>{t.id ? "Enregistrer" : "Ajouter"}</Bouton></>}>
      <div className="es-form">
        <Champ label="Prénom"><input value={t.prenom} onChange={maj("prenom")} /></Champ>
        <Champ label="Nom"><input value={t.nom} onChange={maj("nom")} /></Champ>
        <Champ label="E-mail"><input type="email" value={t.email} onChange={maj("email")} /></Champ>
        <Champ label="Téléphone"><input value={t.telephone} onChange={maj("telephone")} /></Champ>
        <Champ label="Fonction" large erreur={erreur}><input value={t.fonction} onChange={maj("fonction")} /></Champ>
      </div>
    </Fenetre>
  );
}

export default function Profil() {
  const { moi, setMoi, role } = useOutletContext();
  const { action, montrer, element } = useToast();
  return (
    <>
      <EnTete titre="Mon profil" sous={moi?.email} />
      {role === "etudiant" && <ProfilEtudiant moi={moi} setMoi={setMoi} action={action} montrer={montrer} />}
      {role === "entreprise" && <ProfilEntreprise moi={moi} setMoi={setMoi} action={action} />}
      {(role === "enseignant" || role === "coordinateur") && (
        <Carte titre="Mes informations">
          <dl className="co-dl">
            {[["Nom", moi?.nomComplet], ["E-mail", moi?.email], ["Rôle", role === "coordinateur" ? (moi?.filiere ? `Coordinateur de la filière ${moi.filiere}` : "Coordinateur général (toutes les filières)") : "Enseignant"]].map(([k, v]) => (
              <div key={k}><dt>{k}</dt><dd>{v || "—"}</dd></div>
            ))}
          </dl>
        </Carte>
      )}
      <div className="es-section"><CarteSignatures moi={moi} setMoi={setMoi} role={role} action={action} /></div>
      <div className="es-section"><MotDePasse action={action} /></div>
      {element}
    </>
  );
}
