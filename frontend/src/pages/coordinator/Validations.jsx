// F1.2, F2.2, F4.3 : validations du coordinateur, historisées (RG45). Un refus d'offre ou de convention exige un motif.
import { useEffect, useState } from "react";
import { useOutletContext, useSearchParams } from "react-router-dom";
import { api } from "../../services/api";
import { DetailConvention, Etapes } from "../etudiant/Convention";
import { ChoixEnseignant } from "../espace/ChoixEnseignant";
import { BarreFiltres, parAnnee, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { RappelSignature } from "../espace/Signatures";
import { CHAMP_ATTESTATION, FILTRES_CONVENTION, etatConvention } from "../espace/filtresConventions";
import { Bouton, BoutonPdf, Chargement, EnTete, Fenetre, Fiche, Filtres, Maitre, Motif, Statut, TYPES_OFFRE, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

// F2.3 : décision de la filière du coordinateur connecté (rien pour le coordinateur général)
const decision = (r, moi) => moi?.filiere && r.validations.find((v) => v.filiere === moi.filiere)?.statut;
const enAttente = (r, moi) => ["EN_ATTENTE", "PUBLIEE"].includes(r.statut) && r.validations.some((v) => v.statut === "EN_ATTENTE" && (!moi?.filiere || v.filiere === moi.filiere));

const TYPES = {
  comptes: {
    titre: "Comptes entreprises",
    sous: "Une entreprise validée peut publier des offres.",
    chemin: "/api/comptes?role=ENTREPRISE",
    statut: (r) => r.statutCompte,
    // Les comptes ne sont liés à aucune année : on montre ceux inscrits pendant l'année choisie
    deLAnnee: (r, annee) => r.dateCreation >= annee.dateDebut && r.dateCreation < annee.finReelle,
    champs: [
      { id: "secteur", label: "Secteur", valeur: (r) => r.secteur },
      { id: "ville", label: "Ville", tous: "Toutes", valeur: (r) => r.ville },
      { id: "date", label: "Date d'inscription", type: "periode", valeur: (r) => r.dateCreation },
    ],
    tris: [{ id: "recent", label: "Plus récentes", compare: parDate((r) => r.dateCreation, -1) }, { id: "nom", label: "Nom de A à Z", compare: parTexte((r) => r.raisonSociale) }],
    filtres: [{ id: "EN_ATTENTE", label: "En attente" }, { id: "VALIDE", label: "Validés" }, { id: "REFUSE", label: "Refusés" }, { id: "ALL", label: "Tous" }],
    texte: (r) => [r.raisonSociale, r.email, r.ville, r.secteur].join(" "),
    colonnes: [
      { label: "Entreprise", cell: (r) => <><strong>{r.raisonSociale}</strong><small>{r.email}</small></> },
      { label: "Secteur", cell: (r) => r.secteur },
      { label: "Ville", cell: (r) => r.ville },
      { label: "Inscription", cell: (r) => fmtDate(r.dateCreation) },
    ],
    titreFiche: (r) => r.raisonSociale,
    lignes: (r) => [["Raison sociale", r.raisonSociale], ["Secteur", r.secteur], ["Ville", r.ville], ["Responsable", r.responsable], ["E-mail", r.email], ["Inscrite le", fmtDate(r.dateCreation)]],
    peutDecider: (r) => r.statutCompte === "EN_ATTENTE",
    valider: (r) => api.post(`/api/comptes/entreprises/${r.id}/valider`),
    refuser: (r, motif) => api.post(`/api/comptes/entreprises/${r.id}/refuser`, { motif }),
    ok: "Compte validé : l'entreprise peut publier des offres.",
    ko: "Compte refusé : l'entreprise est notifiée.",
  },
  offres: {
    titre: "Offres de stage et de PFE",
    sous: "Chaque coordinateur décide pour sa filière. Un refus exige un motif, visible de l'entreprise.",
    chemin: "/api/offres/suivi",
    // Un coordinateur de filière voit l'état de l'offre pour sa filière ; le coordinateur général, son état d'ensemble
    statut: (r, moi) => {
      const d = decision(r, moi);
      return !d || d === "VALIDEE" ? r.statut : d;
    },
    // Une offre publiée pour une filière peut encore attendre la décision d'une autre : elle est alors dans les deux onglets
    dans: (r, id, moi) => (id === "EN_ATTENTE" ? enAttente(r, moi) : TYPES.offres.statut(r, moi) === id),
    deLAnnee: (r, annee) => r.anneeUniversitaire === annee.libelle,
    champs: [
      { id: "type", label: "Type de stage", valeur: (r) => r.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "entreprise", label: "Entreprise", tous: "Toutes", valeur: (r) => r.entreprise.raisonSociale },
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (r) => r.filieres.map((f) => f.code) },
      { id: "ville", label: "Ville", tous: "Toutes", valeur: (r) => r.lieu },
    ],
    tris: [{ id: "limite", label: "Date limite proche", compare: parDate((r) => r.dateLimite) }, { id: "recent", label: "Plus récentes", compare: parAnnee }],
    filtres: [{ id: "EN_ATTENTE", label: "En attente" }, { id: "PUBLIEE", label: "Publiées" }, { id: "CLOTUREE", label: "Clôturées" }, { id: "REFUSEE", label: "Refusées" }, { id: "ALL", label: "Toutes" }],
    texte: (r) => [r.titre, r.entreprise.raisonSociale, r.lieu].join(" "),
    colonnes: [
      { label: "Offre", cell: (r) => <><strong>{r.titre}</strong><small>{r.entreprise.raisonSociale}</small></> },
      { label: "Type", cell: (r) => <TypeOffre t={r.type} /> },
      { label: "Places", cell: (r) => r.nombrePlaces },
      { label: "Date limite", cell: (r) => fmtDate(r.dateLimite) },
    ],
    titreFiche: (r) => r.titre,
    lignes: (r) => [["Entreprise", r.entreprise.raisonSociale], ["Type", TYPES_OFFRE[r.type]], ["Période", `${fmtDate(r.dateDebut)} → ${fmtDate(r.dateFin)} (${r.dureeMois} mois)`],
      ["Lieu", r.lieu], ["Places", r.nombrePlaces], ["Date limite", fmtDate(r.dateLimite)], ["Filières", r.filieres.map((f) => f.code).join(", ")],
      ["Compétences", r.competences.map((c) => c.nom).join(", ")], ["Décision par filière", decisionsParFiliere(r)], ["Description", r.description]],
    // Seul le coordinateur de la filière décide, et seulement tant que sa filière est en attente
    peutDecider: (r, moi) => enAttente(r, moi),
    consultation: (moi) => !moi?.filiere,
    messageConsultation: "Chaque coordinateur de filière valide l'offre pour sa filière.",
    sousConsultation: "Vous consultez les offres de toutes les filières. Chaque coordinateur de filière décide pour sa filière.",
    valider: (r) => api.post(`/api/offres/${r.id}/valider`),
    refuser: (r, motif) => api.post(`/api/offres/${r.id}/refuser`, { motif }),
    ok: "Offre validée pour votre filière : ses étudiants la voient maintenant.",
    ko: "Offre refusée pour votre filière : l'entreprise est notifiée.",
  },
  conventions: {
    titre: "Conventions de stage",
    sous: "Validez en choisissant l'encadrant, vérifiez la version signée, puis retrouvez la fiche d'évaluation et l'attestation de fin de stage.",
    chemin: "/api/conventions/mes-conventions",
    statut: etatConvention,
    deLAnnee: (r, annee) => r.anneeUniversitaire === annee.libelle,
    filtres: ["A_VALIDER", "SIGNATURE", "VALIDEE", "SIGNEE", "BROUILLON", "REFUSEE", "ANNULEE", "ALL"].map((id) => FILTRES_CONVENTION.find((f) => f.id === id)),
    champs: [
      { id: "type", label: "Type de stage", valeur: (r) => r.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (r) => r.filiere },
      { id: "entreprise", label: "Entreprise", tous: "Toutes", valeur: (r) => r.entreprise },
      { id: "encadrant", label: "Encadrant", valeur: (r) => r.encadrant },
      CHAMP_ATTESTATION,
      { id: "debut", label: "Début du stage", type: "periode", valeur: (r) => r.dateDebut },
    ],
    tris: [{ id: "debut", label: "Début le plus proche", compare: parDate((r) => r.dateDebut) }, { id: "recent", label: "Plus récentes", compare: (a, b) => b.id - a.id }, { id: "nom", label: "Étudiant de A à Z", compare: parTexte((r) => r.etudiant) }],
    texte: (r) => [r.numero, r.etudiant, r.entreprise, r.sujet, r.encadrant].join(" "),
    colonnes: [
      { label: "Convention", cell: (r) => <><strong>{r.numero || "N° à la validation"}</strong><small>{r.etudiant} → {r.entreprise}</small></> },
      { label: "Type", cell: (r) => <TypeOffre t={r.type} /> },
      { label: "Filière", cell: (r) => r.filiere },
      { label: "Début", cell: (r) => fmtDate(r.dateDebut) },
    ],
    titreFiche: (r) => `${r.etudiant} · ${r.entreprise}`,
    peutDecider: (r) => r.statut === "A_VALIDER",
    valider: (r, enseignantId) => api.post(`/api/conventions/${r.id}/valider`, { enseignantId }),
    refuser: (r, motif) => api.post(`/api/conventions/${r.id}/refuser`, { motif }),
    // Le coordinateur de la filière décide ; le coordinateur général consulte
    consultation: (moi) => !moi?.filiere,
    messageConsultation: "Décision réservée au coordinateur de la filière.",
    sousConsultation: "Vous consultez les conventions de toutes les filières. Chaque coordinateur de filière décide pour ses étudiants.",
    ok: "Convention validée : PDF généré avec son numéro.",
    ko: "Convention refusée : l'entreprise et l'étudiant sont notifiés.",
  },
};

const LIBELLES_DECISION = { EN_ATTENTE: "en attente", VALIDEE: "validée", REFUSEE: "refusée" };

// Exemple : « GI : validée · IID : en attente »
function decisionsParFiliere(offre) {
  return (offre.validations || []).map((v) => `${v.filiere} : ${LIBELLES_DECISION[v.statut]}${v.motif ? ` (${v.motif})` : ""}`).join(" · ");
}

export default function Validations({ type }) {
  const cfg = TYPES[type];
  const { annee, anneeId, lectureSeule, rafraichir, moi } = useOutletContext();
  // Comptes entreprises : un coordinateur de filière consulte sans décider (validation par le coordinateur général)
  const consultationSeule = cfg.consultation ? cfg.consultation(moi) : type === "comptes" && !!moi?.filiere;
  const etat = useApi(cfg.chemin);
  // Onglet demandé par une case du tableau de bord (?onglet=SIGNATURE), sinon le premier
  const demande = useSearchParams()[0].get("onglet");
  // Année clôturée : plus rien à traiter, on ouvre sur tout
  const ongletDepart = cfg.filtres.some((x) => x.id === demande) ? demande : lectureSeule ? "ALL" : cfg.filtres[0].id;
  const dans = (x, id) => id === "ALL" || (cfg.dans ? cfg.dans(x, id, moi) : cfg.statut(x) === id);
  const [filtre, setFiltre] = useState(ongletDepart);
  const [sel, setSel] = useState(null);
  const [mode, setMode] = useState(null); // "refus" | "annulation" | "signature" (rejet du fichier signé)
  const [encadrant, setEncadrant] = useState(false); // choix de l'encadrant avant de valider une convention
  const { action, montrer, element } = useToast();

  useEffect(() => (setFiltre(ongletDepart), setSel(null), setMode(null), setEncadrant(false)), [type, ongletDepart]);

  // Année choisie en haut de page : seulement ses données
  const toutes = (etat.data || []).filter((r) => !annee || cfg.deLAnnee(r, annee));
  const f = useFiltrage(toutes.filter((r) => dans(r, filtre)), cfg);
  const r = toutes.find((x) => x.id === sel);
  const apres = () => (etat.recharger(), rafraichir(), setMode(null), setEncadrant(false));
  const valider = async (...args) => (await action(() => cfg.valider(r, ...args), cfg.ok, true)) && apres();
  const MODES = {
    refus: ["Motif du refus", "Confirmer le refus", (motif) => cfg.refuser(r, motif), cfg.ko],
    annulation: ["Motif de l'annulation", "Confirmer l'annulation", (motif) => api.post(`/api/conventions/${r.id}/annuler`, { motif }), "Convention annulée : l'étudiant peut de nouveau postuler."],
    signature: ["Motif du rejet", "Rejeter le fichier", (motif) => api.post(`/api/conventions/${r.id}/signature/rejeter`, { motif }), "Fichier rejeté : l'étudiant doit en déposer un autre."],
  };

  return (
    <>
      <EnTete titre={cfg.titre} sous={(moi && consultationSeule && cfg.sousConsultation) || cfg.sous} />
      {type === "conventions" && !lectureSeule && <RappelSignature document="les conventions" />}
      <BarreFiltres key={type} {...f.barre}>
        <Filtres options={cfg.filtres} valeur={filtre} onChange={setFiltre} compte={(id) => toutes.filter((x) => dans(x, id)).length} />
      </BarreFiltres>
      <Chargement etat={etat}>
        {() => (
          <Maitre
            ouvert={!!r}
            onFermer={() => setSel(null)}
            icone={type === "comptes" ? "building" : type === "offres" ? "offer" : "file"}
            tableau={<Tableau colonnes={[...cfg.colonnes, { label: "Statut", cell: (x) => <><Statut s={cfg.statut(x, moi)} />{x.evaluee && <small>Fiche d'évaluation reçue</small>}{x.attestation && <small>Attestation reçue</small>}</> }]} lignes={f.lignes} selection={sel} onSelect={(x) => (setSel(x.id), setMode(null))} vide="Aucun élément dans cette vue." />}
            detail={
              r && (
                <Fiche statut={<Statut s={cfg.statut(r, moi)} />} titre={cfg.titreFiche(r)} onFermer={() => setSel(null)} lignes={cfg.lignes?.(r)}>
                  {type === "conventions" && (<><Etapes statut={r.statut} /><DetailConvention c={r} montrer={montrer} /></>)}
                  {r.signatureAVerifier && !lectureSeule && <p className="es-alert">L'étudiant a déposé sa version signée. {consultationSeule ? "Le coordinateur de la filière la vérifie." : "Ouvrez-la et vérifiez les signatures et les cachets avant de confirmer."}</p>}
                  {!lectureSeule && (
                    <footer className="co-actions">
                      {mode ? (
                        <Motif
                          key={mode}
                          libelle={MODES[mode][0]}
                          bouton={MODES[mode][1]}
                          onValider={async (motif) => (await action(() => MODES[mode][2](motif), MODES[mode][3])) && apres()}
                          onAnnuler={() => setMode(null)}
                        />
                      ) : (
                        <div className="co-actions__row">
                          {cfg.peutDecider(r, moi) && !consultationSeule && <Bouton variante="primary" icone="check" onClick={() => (type === "conventions" ? setEncadrant(true) : valider())}>Valider</Bouton>}
                          {r.signatureAVerifier && <BoutonPdf chemin={`/api/conventions/${r.id}/version-signee`} onErreur={(m) => montrer(m, true)}>Ouvrir le fichier signé</BoutonPdf>}
                          {r.signatureAVerifier && !consultationSeule && <Bouton variante="primary" icone="check" onClick={async () => (await action(() => api.post(`/api/conventions/${r.id}/signature/confirmer`), "Signature vérifiée : la convention est signée.", true)) && apres()}>Confirmer la signature</Bouton>}
                          {r.signatureAVerifier && !consultationSeule && <Bouton onClick={() => setMode("signature")}>Rejeter le fichier</Bouton>}
                          {cfg.peutDecider(r, moi) && !consultationSeule && <Bouton onClick={() => setMode("refus")}>Refuser</Bouton>}
                          {cfg.peutDecider(r, moi) && consultationSeule && <small>{cfg.messageConsultation || "Décision réservée au coordinateur général."}</small>}
                          {type === "conventions" && !consultationSeule && ["BROUILLON", "A_VALIDER", "VALIDEE", "REFUSEE"].includes(r.statut) && <Bouton variante="danger" onClick={() => setMode("annulation")}>Annuler la convention</Bouton>}
                        </div>
                      )}
                    </footer>
                  )}
                  {lectureSeule && <p className="co-readonly">Année archivée : aucune action possible.</p>}
                </Fiche>
              )
            }
          />
        )}
      </Chargement>
      {encadrant && r && <ValiderConvention c={r} anneeId={anneeId} onFermer={() => setEncadrant(false)} onValider={valider} />}
      {element}
    </>
  );
}

/** L'encadrant est choisi maintenant : son nom figure sur le PDF que l'étudiant fait signer. */
function ValiderConvention({ c, anneeId, onFermer, onValider }) {
  const ens = useApi(`/api/suivi/charge-enseignants${anneeId ? `?anneeId=${anneeId}` : ""}`);
  const [id, setId] = useState(null);
  return (
    <Fenetre titre={`Valider la convention de ${c.etudiant}`} onFermer={onFermer}
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" icone="check" disabled={!id} onClick={() => onValider(id)}>Valider la convention</Bouton></>}>
      <p className="es-muted">Choisissez l'encadrant pédagogique. Les enseignants les moins chargés sont en premier.</p>
      <Chargement etat={ens}>{(liste) => <ChoixEnseignant enseignants={liste} valeur={id} onChange={setId} />}</Chargement>
    </Fenetre>
  );
}
