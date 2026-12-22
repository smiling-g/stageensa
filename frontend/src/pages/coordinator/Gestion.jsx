// Écrans de gestion du coordinateur : utilisateurs (F1.3, RG5), liste de l'école (F1.1), paramètres (RG46),
// années universitaires (RG48) et journal des actions (F7.5).
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { Bouton, Carte, Champ, Chargement, EnTete, Fenetre, Filtres, Recherche, Statut, Tableau, fmtDate, fmtDateHeure, useApi, useToast } from "../espace/ui";

/* ---------------- Utilisateurs ---------------- */
const ROLES = [{ id: "ETUDIANT", label: "Étudiants" }, { id: "ENSEIGNANT", label: "Enseignants" }, { id: "ENTREPRISE", label: "Entreprises" }, { id: "COORDINATEUR", label: "Coordinateurs" }];

export function Utilisateurs() {
  const { moi } = useOutletContext();
  const [role, setRole] = useState("ETUDIANT");
  const [q, setQ] = useState("");
  const [creation, setCreation] = useState(null);
  const etat = useApi(`/api/comptes?role=${role}`);
  const { action, element } = useToast();
  const principal = role === "COORDINATEUR" ? Math.min(...(etat.data || []).filter((u) => !u.filiere).map((u) => u.id)) : null;
  const lignes = (etat.data || []).filter((u) => [u.nomComplet, u.email, u.filiere, u.numeroEtudiant].join(" ").toLowerCase().includes(q.toLowerCase()));
  const faire = async (fn, msg) => (await action(fn, msg)) && etat.recharger();
  return (
    <>
      <EnTete titre="Utilisateurs" sous="Un compte désactivé ne peut plus se connecter ; un compte lié à des candidatures ou conventions ne peut pas être supprimé (RG5).">
        <Bouton variante="primary" onClick={() => setCreation("ENSEIGNANT")}>Créer un enseignant</Bouton>
        {!moi?.filiere && <Bouton onClick={() => setCreation("COORDINATEUR")}>Créer un coordinateur</Bouton>}
      </EnTete>
      <div className="co-toolbar">
        <Filtres options={ROLES} valeur={role} onChange={setRole} />
        <Recherche valeur={q} onChange={setQ} />
      </div>
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {() => (
            <Tableau
              colonnes={[
                { label: "Nom", cell: (u) => <><strong>{u.nomComplet}</strong><small>{u.email}</small></> },
                { label: role === "ETUDIANT" ? "Filière / année" : role === "ENTREPRISE" ? "Secteur" : "Détail", cell: (u) => (role === "ETUDIANT" ? `${u.filiere} · ${u.anneeEtude}e année · n° ${u.numeroEtudiant}` : role === "ENTREPRISE" ? `${u.secteur} · ${u.ville}` : role === "COORDINATEUR" ? (u.filiere ? `Filière ${u.filiere}` : "Général") : "Enseignant") },
                { label: "Créé le", cell: (u) => fmtDate(u.dateCreation) },
                { label: "État", cell: (u) => <Statut s={u.actif ? "ACTIF" : "INACTIF"} /> },
                {
                  label: "Actions",
                  cell: (u) =>
                    u.id === moi?.id ? <small>vous</small>
                      // Comptes coordinateurs : gérés par le coordinateur général seulement ; le principal est protégé
                      : role === "COORDINATEUR" && (moi?.filiere || (!u.filiere && u.id === principal)) ? <small>{moi?.filiere ? "géré par le coordinateur général" : "coordinateur principal (protégé)"}</small> : (
                      <div className="es-inline">
                        {u.actif ? <Bouton onClick={() => faire(() => api.post(`/api/comptes/${u.id}/desactiver`), "Compte désactivé (RG5).")}>Désactiver</Bouton>
                          : <Bouton onClick={() => faire(() => api.post(`/api/comptes/${u.id}/activer`), "Compte réactivé.")}>Activer</Bouton>}
                        <Bouton variante="danger" onClick={() => window.confirm(`Supprimer définitivement le compte de ${u.nomComplet} ?`) && faire(() => api.del(`/api/comptes/${u.id}`), "Compte supprimé.")}>Supprimer</Bouton>
                      </div>
                    ),
                },
              ]}
              lignes={lignes}
              vide="Aucun compte."
            />
          )}
        </Chargement>
      </Carte>
      {creation && <FormCompte role={creation} onFermer={() => setCreation(null)} onValider={async (corps) => (await action(() => api.post(creation === "ENSEIGNANT" ? "/api/comptes/enseignants" : "/api/comptes/coordinateurs", corps), "Compte créé : communiquez le mot de passe provisoire à son titulaire.")) && (setCreation(null), setRole(creation), etat.recharger())} />}
      {element}
    </>
  );
}

function FormCompte({ role, onFermer, onValider }) {
  const filieres = useApi("/api/referentiel/filieres");
  const [f, setF] = useState({ email: "", nom: "", prenom: "", motDePasse: "", filiereId: "" });
  return (
    <Fenetre titre={role === "ENSEIGNANT" ? "Nouvel enseignant" : "Nouveau coordinateur"} onFermer={onFermer}
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" onClick={() => onValider({ ...f, filiereId: f.filiereId ? Number(f.filiereId) : null })}>Créer</Bouton></>}>
      <div className="es-form">
        <Champ label="Prénom"><input value={f.prenom} onChange={(e) => setF({ ...f, prenom: e.target.value })} /></Champ>
        <Champ label="Nom"><input value={f.nom} onChange={(e) => setF({ ...f, nom: e.target.value })} /></Champ>
        <Champ label="E-mail" large><input type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} /></Champ>
        <Champ label="Mot de passe provisoire" aide="8 caractères minimum ; stocké haché (RG1)." large><input type="password" autoComplete="new-password" value={f.motDePasse} onChange={(e) => setF({ ...f, motDePasse: e.target.value })} /></Champ>
        {role === "COORDINATEUR" && (
          <Champ label="Filière" aide="Vide = coordinateur général (toutes les filières)." large>
            <select value={f.filiereId} onChange={(e) => setF({ ...f, filiereId: e.target.value })}><option value="">Toutes les filières</option>{(filieres.data || []).map((x) => <option key={x.id} value={x.id}>{x.code} · {x.nom}</option>)}</select>
          </Champ>
        )}
      </div>
    </Fenetre>
  );
}

/* ---------------- Liste de l'école ---------------- */
export function ListeEcole() {
  const etat = useApi("/api/comptes/liste-ecole");
  const [q, setQ] = useState("");
  const [rapport, setRapport] = useState(null);
  const { action, element } = useToast();
  const importer = async (e) => {
    const fichier = e.target.files[0];
    e.target.value = "";
    if (!fichier) return;
    const r = await action(() => api.envoyer("/api/comptes/liste-ecole", { fichier }), "Import terminé.");
    if (r) (setRapport(r), etat.recharger());
  };
  const principal = role === "COORDINATEUR" ? Math.min(...(etat.data || []).filter((u) => !u.filiere).map((u) => u.id)) : null;
  const lignes = (etat.data || []).filter((r) => [r.nom, r.prenom, r.email, r.numeroEtudiant, r.filiere].join(" ").toLowerCase().includes(q.toLowerCase()));
  return (
    <>
      <EnTete titre="Liste de l'école" sous="Seuls les étudiants de cette liste peuvent créer leur compte (F1.1). Fichier CSV : numero;nom;prenom;email;filiere;annee">
        <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>Importer un CSV<input type="file" accept=".csv,text/csv" hidden onChange={importer} /></label>
      </EnTete>
      {rapport && (
        <p className={`es-alert ${rapport.erreurs.length ? "" : "es-alert--ok"}`}>
          {rapport.ajoutes} ajouté(s), {rapport.misAJour} mis à jour, {rapport.erreurs.length} erreur(s).
          {rapport.erreurs.map((er) => <span key={er} style={{ display: "block" }}>• {er}</span>)}
        </p>
      )}
      <div className="co-toolbar"><span className="es-muted">{etat.data?.length || 0} étudiants · {(etat.data || []).filter((r) => r.compteCree).length} comptes créés</span><Recherche valeur={q} onChange={setQ} /></div>
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {() => (
            <Tableau
              colonnes={[
                { label: "Étudiant", cell: (r) => <><strong>{r.prenom} {r.nom}</strong><small>{r.email}</small></> },
                { label: "Numéro", cell: (r) => r.numeroEtudiant },
                { label: "Filière", cell: (r) => `${r.filiere} · ${r.anneeEtude}e année${r.derniereAnnee ? " (dernière)" : ""}` },
                { label: "Compte", cell: (r) => <Statut s={r.compteCree ? "ACTIF" : "BROUILLON"} label={r.compteCree ? "Créé" : "Pas encore inscrit"} /> },
              ]}
              lignes={lignes}
            />
          )}
        </Chargement>
      </Carte>
      {element}
    </>
  );
}

/* ---------------- Paramètres (RG46) ---------------- */
export function Parametres() {
  const etat = useApi("/api/parametres");
  const [valeurs, setValeurs] = useState({});
  const { action, element } = useToast();
  return (
    <>
      <EnTete titre="Paramètres des règles" sous="Les valeurs numériques des règles ne sont pas écrites dans le code : elles sont modifiables ici (RG46)." />
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {(liste) => (
            <Tableau
              colonnes={[
                { label: "Paramètre", cell: (p) => <><strong>{p.description}</strong><small>{p.cle}</small></> },
                { label: "Valeur", cell: (p) => <input className="es-input es-note" type="number" value={valeurs[p.cle] ?? p.valeur} onChange={(e) => setValeurs({ ...valeurs, [p.cle]: e.target.value })} /> },
                {
                  label: "",
                  cell: (p) => (
                    <Bouton variante="primary" disabled={valeurs[p.cle] === undefined || String(valeurs[p.cle]) === String(p.valeur)}
                      onClick={async () => (await action(() => api.put(`/api/parametres/${encodeURIComponent(p.cle)}`, { valeur: String(valeurs[p.cle]) }), "Paramètre enregistré.")) && (setValeurs({ ...valeurs, [p.cle]: undefined }), etat.recharger())}>
                      Enregistrer
                    </Bouton>
                  ),
                },
              ]}
              lignes={liste.map((p) => ({ ...p, id: p.cle }))}
            />
          )}
        </Chargement>
      </Carte>
      {element}
    </>
  );
}

/* ---------------- Années universitaires (RG48) ---------------- */
export function Annees() {
  const { moi } = useOutletContext();
  const etat = useApi("/api/referentiel/annees");
  const [f, setF] = useState({ libelle: "", dateDebut: "", dateFin: "" });
  const { action, element } = useToast();
  const general = !moi?.filiere;
  return (
    <>
      <EnTete titre="Années universitaires" sous="À la clôture, les données de l'année sont archivées et restent consultables en lecture seule (RG48)." />
      <div className="es-grid2">
        <Carte titre="Années" className="co-tablecard">
          <Chargement etat={etat}>
            {(liste) => (
              <Tableau
                colonnes={[
                  { label: "Année", cell: (a) => <strong>{a.libelle}</strong> },
                  { label: "Période", cell: (a) => `${fmtDate(a.dateDebut)} → ${fmtDate(a.dateFin)}` },
                  { label: "État", cell: (a) => <Statut s={a.cloturee ? "CLOTUREE" : "PUBLIEE"} label={a.cloturee ? "Clôturée" : "Ouverte"} /> },
                  { label: "", cell: (a) => !a.cloturee && general && <Bouton variante="danger" onClick={() => window.confirm(`Clôturer ${a.libelle} ? Ses données passeront en lecture seule.`) && action(() => api.post(`/api/annees/${a.id}/cloturer`), "Année clôturée et archivée.").then((ok) => ok && window.location.reload())}>Clôturer</Bouton> },
                ]}
                lignes={[...liste].sort((x, y) => y.dateDebut.localeCompare(x.dateDebut))}
              />
            )}
          </Chargement>
          {!general && <p className="es-muted">Seul le coordinateur général peut clôturer une année.</p>}
        </Carte>
        <Carte titre="Ouvrir une nouvelle année">
          <div className="es-form">
            <Champ label="Libellé" aide="Exemple : 2027-2028" large><input value={f.libelle} onChange={(e) => setF({ ...f, libelle: e.target.value })} /></Champ>
            <Champ label="Début"><input type="date" value={f.dateDebut} onChange={(e) => setF({ ...f, dateDebut: e.target.value })} /></Champ>
            <Champ label="Fin"><input type="date" value={f.dateFin} onChange={(e) => setF({ ...f, dateFin: e.target.value })} /></Champ>
          </div>
          <div className="es-actions"><Bouton variante="primary" onClick={async () => (await action(() => api.post("/api/annees", f), "Année ouverte.")) && (setF({ libelle: "", dateDebut: "", dateFin: "" }), etat.recharger())}>Ouvrir l'année</Bouton></div>
        </Carte>
      </div>
      {element}
    </>
  );
}

/* ---------------- Journal (F7.5) ---------------- */
export function Journal() {
  const [q, setQ] = useState("");
  const [recherche, setRecherche] = useState("");
  const etat = useApi(`/api/journal${recherche ? `?recherche=${encodeURIComponent(recherche)}` : ""}`);
  return (
    <>
      <EnTete titre="Journal des actions" sous="Les actions importantes (inscriptions, validations, candidatures, conventions, soutenances, clôtures) avec leur auteur et leur date." />
      <div className="co-toolbar">
        <span className="es-muted">300 dernières actions</span>
        <form onSubmit={(e) => (e.preventDefault(), setRecherche(q))}><Recherche valeur={q} onChange={setQ} placeholder="Auteur, action, détail… puis Entrée" /></form>
      </div>
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {(liste) => (
            <Tableau
              colonnes={[
                { label: "Date", cell: (j) => fmtDateHeure(j.dateHeure) },
                { label: "Auteur", cell: (j) => <><strong>{j.auteur}</strong><small>{j.roleAuteur ? j.roleAuteur.toLowerCase() : "tâche planifiée"}</small></> },
                { label: "Action", cell: (j) => j.action },
                { label: "Détail", cell: (j) => <span className="co-clamp">{j.details}</span> },
              ]}
              lignes={liste}
              vide="Aucune action trouvée."
            />
          )}
        </Chargement>
      </Carte>
    </>
  );
}
