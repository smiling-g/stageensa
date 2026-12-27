// F1.5, F1.6 : profil de l'utilisateur, CV (étudiant), tuteurs (entreprise), mot de passe.
import { useEffect, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { SECTEURS, VILLES } from "../../services/register";
import { Bouton, BoutonPdf, Carte, Champ, EnTete, Tableau, useApi, useToast } from "./ui";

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
            ["Année", moi?.anneeEtude ? `${moi.anneeEtude}e année${moi.derniereAnnee ? " (dernière année : PFE possible)" : ""}` : "—"]].map(([k, v]) => (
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
  const tuteurs = useApi("/api/tuteurs");
  const [t, setT] = useState({ nom: "", prenom: "", email: "", telephone: "", fonction: "" });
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
      <Carte titre="Tuteurs en entreprise" extra={<small>désignés dans les conventions</small>}>
        <Tableau
          colonnes={[{ label: "Tuteur", cell: (x) => <><strong>{x.prenom} {x.nom}</strong><small>{x.email}</small></> }, { label: "Fonction", cell: (x) => x.fonction || "—" }]}
          lignes={tuteurs.data}
          compact
          vide="Aucun tuteur : ajoutez-en un pour compléter vos conventions."
        />
        <form
          className="es-form es-section"
          onSubmit={async (e) => {
            e.preventDefault();
            if (await action(() => api.post("/api/tuteurs", t), "Tuteur ajouté.")) {
              setT({ nom: "", prenom: "", email: "", telephone: "", fonction: "" });
              tuteurs.recharger();
            }
          }}
        >
          <Champ label="Prénom"><input required value={t.prenom} onChange={(e) => setT({ ...t, prenom: e.target.value })} /></Champ>
          <Champ label="Nom"><input required value={t.nom} onChange={(e) => setT({ ...t, nom: e.target.value })} /></Champ>
          <Champ label="E-mail"><input type="email" required value={t.email} onChange={(e) => setT({ ...t, email: e.target.value })} /></Champ>
          <Champ label="Téléphone"><input value={t.telephone} onChange={(e) => setT({ ...t, telephone: e.target.value })} /></Champ>
          <Champ label="Fonction" large><input value={t.fonction} onChange={(e) => setT({ ...t, fonction: e.target.value })} /></Champ>
          <div><button className="co-btn co-btn--primary" type="submit">Ajouter le tuteur</button></div>
        </form>
      </Carte>
    </div>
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
      <div className="es-section"><MotDePasse action={action} /></div>
      {element}
    </>
  );
}
