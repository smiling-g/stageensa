// Écrans de gestion du coordinateur : utilisateurs (F1.3, RG5), liste de l'école (F1.1), paramètres (RG46),
// années universitaires (RG48) et journal des actions (F7.5).
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { confirmer } from "../espace/confirmer";
import { anneeCycle, libelle } from "../espace/libelles";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { Bouton, Carte, Champ, Chargement, EnTete, Fenetre, Filtres, Statut, Tableau, fmtDate, fmtDateHeure, useApi, useToast } from "../espace/ui";

/* ---------------- Utilisateurs ---------------- */
const ROLES = [{ id: "ETUDIANT", label: "Étudiants" }, { id: "ENSEIGNANT", label: "Enseignants" }, { id: "ENTREPRISE", label: "Entreprises" }, { id: "COORDINATEUR", label: "Coordinateurs" }];

export function Utilisateurs() {
  const { moi, anneeId, lectureSeule } = useOutletContext();
  const [role, setRole] = useState("ETUDIANT");
  // Le coordinateur général gère tous les comptes ; un coordinateur de filière, ceux de ses étudiants
  const general = !!moi && !moi.filiere;
  const roles = ROLES.filter((r) => r.id !== "COORDINATEUR" || general);
  const [creation, setCreation] = useState(null);
  const etat = useApi(`/api/comptes?role=${role}${anneeId ? `&anneeId=${anneeId}` : ""}`);
  const { action, element } = useToast();
  const principal = role === "COORDINATEUR" ? Math.min(...(etat.data || []).filter((u) => !u.filiere).map((u) => u.id)) : null;
  const f = useFiltrage(etat.data, {
    texte: (u) => [u.nomComplet, u.email, u.filiere, u.numeroEtudiant, u.secteur, u.ville].join(" "),
    champs: [
      ["ETUDIANT", "COORDINATEUR"].includes(role) && { id: "filiere", label: "Filière", tous: "Toutes", valeur: (u) => u.filiere },
      role === "ETUDIANT" && { id: "annee", label: "Année d'étude", tous: "Toutes", valeur: (u) => u.anneeEtude, libelle: anneeCycle },
      role === "ENTREPRISE" && { id: "secteur", label: "Secteur", valeur: (u) => u.secteur },
      role === "ENTREPRISE" && { id: "ville", label: "Ville", tous: "Toutes", valeur: (u) => u.ville },
      { id: "etat", label: "État du compte", valeur: (u) => (u.actif ? "ACTIF" : "INACTIF"), options: [["ACTIF", "Actif"], ["INACTIF", "Non actif"]] },
      { id: "date", label: "Date de création", type: "periode", valeur: (u) => u.dateCreation },
    ].filter(Boolean),
    tris: [{ id: "nom", label: "Nom de A à Z", compare: parTexte((u) => (u.nom ? `${u.nom} ${u.prenom}` : u.nomComplet)) }, { id: "recent", label: "Plus récents", compare: parDate((u) => u.dateCreation, -1) }],
  });
  const faire = async (fn, msg) => (await action(fn, msg)) && etat.recharger();
  return (
    <>
      <EnTete titre="Utilisateurs" sous="Un compte désactivé ne peut plus se connecter.">
        {general && <Bouton variante="primary" onClick={() => setCreation("ENSEIGNANT")}>Créer un enseignant</Bouton>}
        {general && <Bouton onClick={() => setCreation("COORDINATEUR")}>Créer un coordinateur</Bouton>}
      </EnTete>
      <BarreFiltres {...f.barre} placeholder="Nom, e-mail, numéro…">
        <Filtres options={roles} valeur={role} onChange={(r) => (setRole(r), f.barre.onEffacer())} />
      </BarreFiltres>
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {() => (
            <Tableau
              colonnes={[
                { label: "Nom", cell: (u) => <><strong>{u.nomComplet}</strong><small>{u.email}</small></> },
                { label: role === "ETUDIANT" ? "Filière / année" : role === "ENTREPRISE" ? "Secteur" : "Détail", cell: (u) => (role === "ETUDIANT" ? `${u.filiere} · ${anneeCycle(u.anneeEtude)} · n° ${u.numeroEtudiant}` : role === "ENTREPRISE" ? `${u.secteur} · ${u.ville}` : role === "COORDINATEUR" ? (u.filiere ? `Filière ${u.filiere}` : "Général") : "Enseignant") },
                { label: "Créé le", cell: (u) => fmtDate(u.dateCreation) },
                { label: "État", cell: (u) => <Statut s={u.actif ? "ACTIF" : "INACTIF"} /> },
                {
                  label: "Actions",
                  cell: (u) =>
                    u.id === moi?.id ? <small>vous</small>
                      : !general && role !== "ETUDIANT" ? <small>géré par le coordinateur général</small>
                      : role === "COORDINATEUR" && !u.filiere && u.id === principal ? <small>coordinateur principal (protégé)</small> : (
                      <div className="es-inline">
                        {u.actif ? <Bouton onClick={() => faire(() => api.post(`/api/comptes/${u.id}/desactiver`), "Compte désactivé.")}>Désactiver</Bouton>
                          : <Bouton onClick={() => faire(() => api.post(`/api/comptes/${u.id}/activer`), "Compte réactivé.")}>Activer</Bouton>}
                        {!(lectureSeule && role === "ETUDIANT") && <Bouton variante="danger" onClick={() => confirmer(`Supprimer définitivement le compte de ${u.nomComplet} ?`, { titre: "Supprimer le compte ?", libelle: "Supprimer", danger: true }).then((ok) => ok && faire(() => api.del(`/api/comptes/${u.id}`), "Compte supprimé."))}>Supprimer</Bouton>}
                      </div>
                    ),
                },
              ]}
              lignes={f.lignes}
              vide="Aucun compte dans cette vue."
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
        <Champ label="Mot de passe provisoire" aide="8 caractères minimum ; stocké haché." large><input type="password" autoComplete="new-password" value={f.motDePasse} onChange={(e) => setF({ ...f, motDePasse: e.target.value })} /></Champ>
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
  const { moi, anneeId, lectureSeule } = useOutletContext();
  const etat = useApi(`/api/comptes/liste-ecole${anneeId ? `?anneeId=${anneeId}` : ""}`);
  const [rapport, setRapport] = useState(null);
  const [edition, setEdition] = useState(null); // {} = ajout, ligne = correction
  const { action, element } = useToast();
  const enregistrer = async (corps) => {
    const ajout = !edition.id;
    const ok = await action(() => (ajout ? api.post("/api/comptes/liste-ecole/etudiants", corps) : api.put(`/api/comptes/liste-ecole/etudiants/${edition.id}`, corps)),
      ajout ? "Étudiant ajouté : il peut maintenant créer son compte." : "Informations corrigées.");
    if (ok) (setEdition(null), etat.recharger());
  };
  const retirer = async (r) => {
    const message = r.compteCree
      ? `Retirer ${r.prenom} ${r.nom} de la liste ? Son compte sera désactivé : il ne pourra plus se connecter, mais son historique est conservé.`
      : `Retirer ${r.prenom} ${r.nom} de la liste de l'école ?`;
    if (!(await confirmer(message, { titre: "Retirer de la liste ?", libelle: "Retirer", danger: true }))) return;
    const ok = await action(() => api.del(`/api/comptes/liste-ecole/etudiants/${r.id}`), r.compteCree ? "Étudiant retiré et compte désactivé." : "Étudiant retiré de la liste.");
    if (ok) etat.recharger();
  };
  const importer = async (e) => {
    const fichier = e.target.files[0];
    e.target.value = "";
    if (!fichier) return;
    const r = await action(() => api.envoyer("/api/comptes/liste-ecole", { fichier }), "Import terminé.");
    if (r) (setRapport(r), etat.recharger());
  };
  const f = useFiltrage(etat.data, {
    texte: (r) => [r.prenom, r.nom, r.email, r.numeroEtudiant, r.filiere].join(" "),
    champs: [
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (r) => r.filiere },
      { id: "annee", label: "Année d'étude", tous: "Toutes", valeur: (r) => r.anneeEtude, libelle: anneeCycle },
      { id: "compte", label: "Compte", valeur: (r) => String(r.compteCree), libelle: (v) => (v === "true" ? "Créé" : "Pas encore inscrit") },
    ],
    tris: [{ id: "nom", label: "Nom de A à Z", compare: parTexte((r) => r.nom) }, { id: "numero", label: "Par numéro", compare: parTexte((r) => r.numeroEtudiant) }],
  });
  return (
    <>
      <EnTete titre="Liste de l'école" sous={`Seuls ces étudiants peuvent créer leur compte. Fichier CSV (${LIMITE_MO} Mo maximum) : numero;nom;prenom;email;filiere;annee (1, 2 ou 3)`}>
        {!lectureSeule && <div className="es-inline">
          <Bouton icone="student" onClick={() => setEdition({})}>Ajouter un étudiant</Bouton>
          <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>Importer un CSV<input type="file" accept=".csv,text/csv" hidden onChange={importer} /></label>
        </div>}
      </EnTete>
      {rapport && (
        <p className={`es-alert ${rapport.erreurs.length ? "" : "es-alert--ok"}`}>
          {rapport.ajoutes} ajouté(s), {rapport.misAJour} mis à jour, {rapport.erreurs.length} erreur(s).
          {rapport.erreurs.map((er) => <span key={er} style={{ display: "block" }}>• {er}</span>)}
        </p>
      )}
      <BarreFiltres {...f.barre} placeholder="Nom, e-mail, numéro…"><span className="es-muted">{etat.data?.length || 0} étudiants · {(etat.data || []).filter((r) => r.compteCree).length} comptes créés</span></BarreFiltres>
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {() => (
            <Tableau
              colonnes={[
                { label: "Étudiant", cell: (r) => <><strong>{r.prenom} {r.nom}</strong><small>{r.email}</small></> },
                { label: "Numéro", cell: (r) => r.numeroEtudiant },
                { label: "Filière", cell: (r) => `${r.filiere} · ${anneeCycle(r.anneeEtude)}` },
                { label: "Compte", cell: (r) => <Statut s={r.compteCree ? "ACTIF" : "BROUILLON"} label={r.compteCree ? "Créé" : "Pas encore inscrit"} /> },
                !lectureSeule && {
                  label: "",
                  cell: (r) => (
                    <div className="es-inline">
                      <Bouton onClick={() => setEdition(r)}>Modifier</Bouton>
                      <Bouton variante="danger" onClick={() => retirer(r)}>Retirer</Bouton>
                    </div>
                  ),
                },
              ].filter(Boolean)}
              lignes={f.lignes}
              vide="Aucun étudiant dans cette vue."
            />
          )}
        </Chargement>
      </Carte>
      {edition && <FormEtudiantListe ligne={edition} filiereImposee={moi?.filiere} onFermer={() => setEdition(null)} onValider={enregistrer} />}
      {element}
    </>
  );
}

// Ajout ou correction d'un étudiant de la liste (un coordinateur de filière ne gère que sa filière)
function FormEtudiantListe({ ligne, filiereImposee, onFermer, onValider }) {
  const filieres = useApi("/api/referentiel/filieres");
  const [f, setF] = useState({
    numeroEtudiant: ligne.numeroEtudiant || "", nom: ligne.nom || "", prenom: ligne.prenom || "", email: ligne.email || "",
    filiere: ligne.filiere || filiereImposee || "", anneeEtude: ligne.anneeEtude || 1,
  });
  const choix = (filieres.data || []).filter((x) => !filiereImposee || x.code === filiereImposee);
  return (
    <Fenetre titre={ligne.id ? "Corriger les informations" : "Ajouter un étudiant"} onFermer={onFermer}
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" icone="check" onClick={() => onValider({ ...f, anneeEtude: Number(f.anneeEtude) })}>{ligne.id ? "Enregistrer" : "Ajouter"}</Bouton></>}>
      {ligne.compteCree && <p className="es-alert">Cet étudiant a déjà un compte : ses informations y seront corrigées aussi.</p>}
      <div className="es-form">
        <Champ label="Prénom"><input value={f.prenom} onChange={(e) => setF({ ...f, prenom: e.target.value })} /></Champ>
        <Champ label="Nom"><input value={f.nom} onChange={(e) => setF({ ...f, nom: e.target.value })} /></Champ>
        <Champ label="Numéro étudiant"><input value={f.numeroEtudiant} onChange={(e) => setF({ ...f, numeroEtudiant: e.target.value })} /></Champ>
        <Champ label="E-mail"><input type="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} /></Champ>
        <Champ label="Filière">
          <select value={f.filiere} onChange={(e) => setF({ ...f, filiere: e.target.value })}>
            <option value="">Choisir…</option>
            {choix.map((x) => <option key={x.id} value={x.code}>{x.code} · {x.nom}</option>)}
          </select>
        </Champ>
        <Champ label="Année d'étude">
          <select value={f.anneeEtude} onChange={(e) => setF({ ...f, anneeEtude: e.target.value })}>
            {[1, 2, 3].map((a) => <option key={a} value={a}>{anneeCycle(a)}</option>)}
          </select>
        </Champ>
      </div>
    </Fenetre>
  );
}

/* ---------------- Paramètres (RG46) ---------------- */
export function Parametres() {
  const { moi } = useOutletContext();
  const general = !!moi && !moi.filiere;
  const etat = useApi("/api/parametres");
  const [valeurs, setValeurs] = useState({});
  const { action, element } = useToast();
  return (
    <>
      <EnTete titre="Paramètres des règles" sous={`Délais, nombres maximum et pondérations des règles.${moi && !general ? " Seul le coordinateur général peut les modifier." : ""}`} />
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {(liste) => (
            <Tableau
              colonnes={[
                { label: "Paramètre", cell: (p) => <><strong>{p.description}</strong><small>{p.cle}{p.cle === "soutenance.taille_max_rapport_mo" ? ` · l'hébergement limite chaque fichier à ${LIMITE_MO} Mo` : ""}</small></> },
                { label: "Valeur", cell: (p) => !general ? <strong>{p.valeur}</strong> : <input className="es-input es-note" type="number" aria-label={p.description} value={valeurs[p.cle] ?? p.valeur} onChange={(e) => setValeurs({ ...valeurs, [p.cle]: e.target.value })} /> },
                general && {
                  label: "",
                  cell: (p) => (
                    <Bouton variante="primary" disabled={valeurs[p.cle] === undefined || String(valeurs[p.cle]) === String(p.valeur)}
                      onClick={async () => (await action(() => api.put(`/api/parametres/${encodeURIComponent(p.cle)}`, { valeur: String(valeurs[p.cle]) }), "Paramètre enregistré.")) && (setValeurs({ ...valeurs, [p.cle]: undefined }), etat.recharger())}>
                      Enregistrer
                    </Bouton>
                  ),
                },
              ].filter(Boolean)}
              parPage={0}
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
  const general = !!moi && !moi.filiere;
  return (
    <>
      <EnTete titre="Années universitaires" sous="À la clôture, les données de l'année sont archivées et restent consultables en lecture seule." />
      <div className={general ? "es-grid2" : ""}>
        <Carte titre="Années">
          <Chargement etat={etat}>
            {(liste) => (
              <Tableau
                compact
                colonnes={[
                  { label: "Année", cell: (a) => <strong className="es-insecable">{a.libelle}</strong> },
                  { label: "Période", cell: (a) => `${fmtDate(a.dateDebut)} → ${fmtDate(a.dateFin)}` },
                  { label: "État", cell: (a) => <Statut s={a.cloturee ? "CLOTUREE" : "PUBLIEE"} label={a.cloturee ? "Clôturée" : "Ouverte"} /> },
                  { label: "", cell: (a) => !a.cloturee && general && <Bouton variante="danger" onClick={() => confirmer(`Clôturer ${a.libelle} ? Ses données passeront en lecture seule.`, { titre: "Clôturer l'année ?", libelle: "Clôturer", danger: true }).then((oui) => oui && action(() => api.post(`/api/annees/${a.id}/cloturer`), "Année clôturée et archivée.").then((ok) => ok && window.location.reload()))}>Clôturer</Bouton> },
                ]}
                lignes={[...liste].sort((x, y) => y.dateDebut.localeCompare(x.dateDebut))}
              />
            )}
          </Chargement>
          {!general && <p className="es-muted">Seul le coordinateur général peut ouvrir ou clôturer une année.</p>}
        </Carte>
        {general && <Carte titre="Ouvrir une nouvelle année">
          <div className="es-form">
            <Champ label="Libellé" aide="Exemple : 2027-2028" large><input value={f.libelle} onChange={(e) => setF({ ...f, libelle: e.target.value })} /></Champ>
            <Champ label="Début"><input type="date" value={f.dateDebut} onChange={(e) => setF({ ...f, dateDebut: e.target.value })} /></Champ>
            <Champ label="Fin"><input type="date" value={f.dateFin} onChange={(e) => setF({ ...f, dateFin: e.target.value })} /></Champ>
          </div>
          <div className="es-actions"><Bouton variante="primary" onClick={async () => (await action(() => api.post("/api/annees", f), "Année ouverte.")) && (setF({ libelle: "", dateDebut: "", dateFin: "" }), etat.recharger())}>Ouvrir l'année</Bouton></div>
        </Carte>}
      </div>
      {element}
    </>
  );
}

/* ---------------- Journal (F7.5) ---------------- */
export function Journal() {
  const { anneeId } = useOutletContext();
  const etat = useApi(`/api/journal${anneeId ? `?anneeId=${anneeId}` : ""}`);
  const f = useFiltrage(etat.data, {
    texte: (j) => [j.auteur, j.action, j.details].join(" "),
    champs: [
      { id: "action", label: "Action", tous: "Toutes", valeur: (j) => j.action },
      { id: "role", label: "Rôle de l'auteur", valeur: (j) => j.roleAuteur || "SYSTEME", libelle: (v) => (v === "SYSTEME" ? "tâche planifiée" : libelle(v)) },
      { id: "date", label: "Date", type: "periode", valeur: (j) => j.dateHeure },
    ],
  });
  return (
    <>
      <EnTete titre="Journal des actions" sous="Les actions importantes, avec leur auteur et leur date." />
      <BarreFiltres {...f.barre} placeholder="Auteur, action, détail…"><span className="es-muted">{(etat.data || []).length >= 300 ? "300 dernières actions de l'année" : `${f.lignes.length} action${f.lignes.length > 1 ? "s" : ""} cette année`}</span></BarreFiltres>
      <Carte className="co-tablecard">
        <Chargement etat={etat}>
          {() => (
            <Tableau
              colonnes={[
                { label: "Date", cell: (j) => fmtDateHeure(j.dateHeure) },
                { label: "Auteur", cell: (j) => <><strong>{j.auteur}</strong><small>{j.roleAuteur ? libelle(j.roleAuteur) : "tâche planifiée"}</small></> },
                { label: "Action", cell: (j) => j.action },
                { label: "Détail", cell: (j) => <span className="co-clamp">{j.details}</span> },
              ]}
              lignes={f.lignes}
              vide="Aucune action trouvée."
            />
          )}
        </Chargement>
      </Carte>
    </>
  );
}
