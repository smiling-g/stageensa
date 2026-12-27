// Ajout hors cahier des charges : centre anti-plagiat (coordinateur et enseignant).
// Tous les rapports finals de l'année, du plus suspect au moins suspect ; un clic ouvre l'analyse détaillée.
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { AnalysePlagiat } from "./Plagiat";
import { Carte, Chargement, EnTete, Fenetre, fmtDate, Tableau, useApi } from "./ui";
import "./Plagiat.css";

const pct = (t) => `${String(t).replace(".", ",")} %`;
const NIVEAUX = { FAIBLE: "Faible", MOYEN: "À vérifier", ELEVE: "Élevée" };
const ROLES = { ENCADRANT: "Encadrant", JURY: "Jury" };

export default function CentrePlagiat() {
  const { anneeId, role } = useOutletContext();
  const etat = useApi(`/api/plagiat/rapports${anneeId ? `?anneeId=${anneeId}` : ""}`);
  const [ouvert, setOuvert] = useState(null);
  return (
    <>
      <EnTete titre="Centre anti-plagiat"
        sous="Chaque rapport final est comparé automatiquement à tous les rapports déposés avant lui sur la plateforme, toutes promotions confondues." />
      <Chargement etat={etat}>
        {(d) => (
          <>
            <section className="pl-kpis" aria-label="Chiffres clés">
              <Chiffre valeur={d.rapports.length} libelle="rapports finals" detail={`${d.annee || "toutes années"} · ${d.perimetre}`} />
              <Chiffre valeur={d.base} libelle="rapports dans la base" detail="toutes promotions confondues" />
              <Chiffre valeur={d.eleves} libelle="alertes" detail={`ressemblance ≥ ${d.seuilAlerte} %`} alerte={d.eleves > 0} />
              <Chiffre valeur={d.moyenne == null ? "—" : pct(d.moyenne)} libelle="ressemblance moyenne"
                detail={d.illisibles ? `${d.illisibles} PDF illisible(s)` : "sur les rapports analysés"} />
            </section>
            <Carte titre="Rapports finals" extra={<small>cliquez sur une ligne pour voir les passages repris</small>}>
              <Tableau
                colonnes={[
                  { label: "Étudiant", cell: (r) => <><strong>{r.etudiant}</strong><small>{r.filiere}</small></> },
                  { label: "Sujet", cell: (r) => <><span className="pl-sujet">{r.sujet}</span><small>{r.entreprise}</small></> },
                  ...(role === "enseignant" ? [{ label: "Votre rôle", cell: (r) => ROLES[r.role] || "—" }] : []),
                  { label: "Déposé le", cell: (r) => fmtDate(r.dateDepot) },
                  { label: "Ressemblance", cell: (r) => <Score ligne={r} /> },
                  { label: "Source principale", cell: (r) => r.sourcePrincipale
                    ? <>{r.sourcePrincipale}{r.sources > 1 && <small>et {r.sources - 1} autre(s)</small>}</>
                    : <span className="es-muted">—</span> },
                ]}
                lignes={d.rapports}
                onSelect={(r) => setOuvert(r)}
                vide={role === "enseignant"
                  ? "Aucun rapport final déposé par vos étudiants encadrés ou dans vos jurys pour cette année."
                  : "Aucun rapport final déposé pour cette année."}
              />
            </Carte>
            <p className="es-muted pl-note">
              Méthode : le texte est découpé en suites de 6 mots ; un passage compte s'il reprend au moins 15 mots d'un rapport déposé avant lui
              (l'auteur de l'original n'est donc jamais mis en cause).
              Les formules que l'on retrouve dans beaucoup de rapports et la bibliographie ne comptent pas.
              Le seuil d'alerte se règle dans les paramètres.
            </p>
          </>
        )}
      </Chargement>
      {ouvert && (
        <Fenetre titre={`Anti-plagiat · ${ouvert.etudiant}`} onFermer={() => (setOuvert(null), etat.recharger())} large>
          <AnalysePlagiat conventionId={ouvert.conventionId} />
        </Fenetre>
      )}
    </>
  );
}

function Score({ ligne }) {
  if (ligne.statut === "TEXTE_INSUFFISANT") return <span className="pl-chip pl-chip--attente">Texte illisible</span>;
  return (
    <span className={`pl-chip pl--${ligne.niveau}`} title={NIVEAUX[ligne.niveau]}>
      {pct(ligne.taux)} · {NIVEAUX[ligne.niveau]}
    </span>
  );
}

function Chiffre({ valeur, libelle, detail, alerte }) {
  return (
    <article className={`co-card pl-kpi ${alerte ? "is-alerte" : ""}`}>
      <strong>{valeur}</strong>
      <span>{libelle}</span>
      <small>{detail}</small>
    </article>
  );
}
