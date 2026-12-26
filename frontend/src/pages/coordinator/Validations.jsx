// F1.2, F2.2, F4.3 : validations du coordinateur, historisées (RG45). Un refus d'offre ou de convention exige un motif.
import { useEffect, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { DetailConvention, Etapes } from "../etudiant/Convention";
import { Bouton, Chargement, EnTete, Fiche, Filtres, Maitre, Motif, Recherche, Statut, TYPES_OFFRE, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

const TYPES = {
  comptes: {
    titre: "Comptes entreprises",
    sous: "Une entreprise validée peut publier des offres. La validation revient au coordinateur général.",
    chemin: "/api/comptes?role=ENTREPRISE",
    statut: (r) => r.statutCompte,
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
    sous: "Chaque coordinateur de filière décide pour sa filière : les étudiants d'une filière ne voient l'offre que si leur coordinateur l'a validée. Un refus exige un motif visible de l'entreprise.",
    chemin: "/api/offres/en-attente",
    statut: () => "EN_ATTENTE",
    filtres: [{ id: "EN_ATTENTE", label: "En attente" }],
    texte: (r) => [r.titre, r.entreprise.raisonSociale, r.lieu].join(" "),
    colonnes: [
      { label: "Offre", cell: (r) => <><strong>{r.titre}</strong><small>{r.entreprise.raisonSociale}</small></> },
      { label: "Type", cell: (r) => <TypeOffre t={r.type} /> },
      { label: "Durée", cell: (r) => `${r.dureeMois} mois` },
      { label: "Places", cell: (r) => r.nombrePlaces },
      { label: "Date limite", cell: (r) => fmtDate(r.dateLimite) },
    ],
    titreFiche: (r) => r.titre,
    lignes: (r) => [["Entreprise", r.entreprise.raisonSociale], ["Type", TYPES_OFFRE[r.type]], ["Période", `${fmtDate(r.dateDebut)} → ${fmtDate(r.dateFin)} (${r.dureeMois} mois)`],
      ["Lieu", r.lieu], ["Places", r.nombrePlaces], ["Date limite", fmtDate(r.dateLimite)], ["Filières", r.filieres.map((f) => f.code).join(", ")],
      ["Compétences", r.competences.map((c) => c.nom).join(", ")], ["Décision par filière", decisionsParFiliere(r)], ["Description", r.description]],
    // Seul le coordinateur de la filière décide, et seulement tant que sa filière est en attente
    peutDecider: (r, moi) => r.validations.some((v) => v.statut === "EN_ATTENTE" && (!moi?.filiere || v.filiere === moi.filiere)),
    consultation: (moi) => !moi?.filiere,
    messageConsultation: "Chaque coordinateur de filière valide l'offre pour sa filière.",
    valider: (r) => api.post(`/api/offres/${r.id}/valider`),
    refuser: (r, motif) => api.post(`/api/offres/${r.id}/refuser`, { motif }),
    ok: "Offre validée pour votre filière : ses étudiants la voient maintenant.",
    ko: "Offre refusée pour votre filière : l'entreprise est notifiée.",
  },
  conventions: {
    titre: "Conventions de stage",
    sous: "À la validation, le PDF est généré avec un numéro unique CONV-ANNÉE-NNNN. Validation obligatoire avant le début du stage.",
    chemin: "/api/conventions/mes-conventions",
    statut: (r) => r.statut,
    filtres: [{ id: "A_VALIDER", label: "À valider" }, { id: "VALIDEE", label: "Validées" }, { id: "SIGNEE", label: "Signées" }, { id: "BROUILLON", label: "Brouillons" }, { id: "REFUSEE", label: "Refusées" }, { id: "ANNULEE", label: "Annulées" }, { id: "ALL", label: "Toutes" }],
    texte: (r) => [r.numero, r.etudiant, r.entreprise, r.sujet].join(" "),
    colonnes: [
      { label: "Convention", cell: (r) => <><strong>{r.numero || "N° à la validation"}</strong><small>{r.etudiant} → {r.entreprise}</small></> },
      { label: "Type", cell: (r) => <TypeOffre t={r.type} /> },
      { label: "Filière", cell: (r) => r.filiere },
      { label: "Début", cell: (r) => fmtDate(r.dateDebut) },
    ],
    titreFiche: (r) => `${r.etudiant} · ${r.entreprise}`,
    peutDecider: (r) => r.statut === "A_VALIDER",
    valider: (r) => api.post(`/api/conventions/${r.id}/valider`),
    refuser: (r, motif) => api.post(`/api/conventions/${r.id}/refuser`, { motif }),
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
  const { annee, lectureSeule, rafraichir, moi } = useOutletContext();
  // Comptes entreprises : un coordinateur de filière consulte sans décider (validation par le coordinateur général)
  const consultationSeule = cfg.consultation ? cfg.consultation(moi) : type === "comptes" && !!moi?.filiere;
  const etat = useApi(cfg.chemin);
  const [filtre, setFiltre] = useState(cfg.filtres[0].id);
  const [q, setQ] = useState("");
  const [sel, setSel] = useState(null);
  const [mode, setMode] = useState(null); // "refus" | "annulation"
  const { action, montrer, element } = useToast();

  useEffect(() => (setFiltre(cfg.filtres[0].id), setSel(null), setQ(""), setMode(null)), [type, cfg.filtres]);

  const toutes = (etat.data || []).filter((r) => type !== "conventions" || !annee || r.anneeUniversitaire === annee.libelle);
  const lignes = toutes.filter((r) => (filtre === "ALL" || cfg.statut(r) === filtre) && cfg.texte(r).toLowerCase().includes(q.trim().toLowerCase()));
  const r = toutes.find((x) => x.id === sel);
  const apres = () => (etat.recharger(), rafraichir(), setMode(null));

  return (
    <>
      <EnTete titre={cfg.titre} sous={cfg.sous} />
      <div className="co-toolbar">
        <Filtres options={cfg.filtres} valeur={filtre} onChange={setFiltre} compte={(f) => (f === "ALL" ? toutes.length : toutes.filter((x) => cfg.statut(x) === f).length)} />
        <Recherche valeur={q} onChange={setQ} />
      </div>
      <Chargement etat={etat}>
        {() => (
          <Maitre
            ouvert={!!r}
            onFermer={() => setSel(null)}
            icone={type === "comptes" ? "building" : type === "offres" ? "offer" : "file"}
            tableau={<Tableau colonnes={[...cfg.colonnes, { label: "Statut", cell: (x) => <Statut s={cfg.statut(x)} /> }]} lignes={lignes} selection={sel} onSelect={(x) => (setSel(x.id), setMode(null))} vide="Aucun élément dans cette vue." />}
            detail={
              r && (
                <Fiche statut={<Statut s={cfg.statut(r)} />} titre={cfg.titreFiche(r)} onFermer={() => setSel(null)} lignes={cfg.lignes?.(r)}>
                  {type === "conventions" && (<><Etapes statut={r.statut} /><DetailConvention c={r} montrer={montrer} /></>)}
                  {!lectureSeule && (
                    <footer className="co-actions">
                      {mode ? (
                        <Motif
                          libelle={mode === "annulation" ? "Motif de l'annulation" : "Motif du refus"}
                          bouton={mode === "annulation" ? "Confirmer l'annulation" : "Confirmer le refus"}
                          onValider={async (motif) => (await action(() => (mode === "annulation" ? api.post(`/api/conventions/${r.id}/annuler`, { motif }) : cfg.refuser(r, motif)), mode === "annulation" ? "Convention annulée." : cfg.ko)) && apres()}
                          onAnnuler={() => setMode(null)}
                        />
                      ) : (
                        <div className="co-actions__row">
                          {cfg.peutDecider(r, moi) && !consultationSeule && <Bouton variante="primary" icone="check" onClick={async () => (await action(() => cfg.valider(r), cfg.ok, true)) && apres()}>Valider</Bouton>}
                          {cfg.peutDecider(r, moi) && !consultationSeule && <Bouton onClick={() => setMode("refus")}>Refuser</Bouton>}
                          {cfg.peutDecider(r, moi) && consultationSeule && <small>{cfg.messageConsultation || "Décision réservée au coordinateur général."}</small>}
                          {type === "conventions" && ["BROUILLON", "A_VALIDER", "VALIDEE"].includes(r.statut) && <Bouton variante="danger" onClick={() => setMode("annulation")}>Annuler la convention</Bouton>}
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
      {element}
    </>
  );
}
