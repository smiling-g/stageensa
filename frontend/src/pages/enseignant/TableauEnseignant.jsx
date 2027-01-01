// Tableau de bord de l'enseignant : étudiants encadrés (RG32), rapports à commenter, jurys et notes.
import { Link, useOutletContext } from "react-router-dom";
import { Carte, Chargement, Echeances, Tuile, pluriel, useApi } from "../espace/ui";

const BASE = "/espace/enseignant";

export default function TableauEnseignant() {
  const { moi } = useOutletContext();
  const etat = useApi("/api/tableau-de-bord/enseignant");
  return (
    <Chargement etat={etat}>
      {(d) => (
        <>
          <section className="co-hello">
            <div><h2>Bonjour, {moi?.nomComplet}</h2><p>{new Date().toLocaleDateString("fr-FR", { weekday: "long", day: "numeric", month: "long", year: "numeric" })}</p></div>
            <p className="co-hello__msg">{d.notesASaisir > 0 ? `${pluriel(d.notesASaisir, "note", "notes")} de soutenance à saisir.` : "Aucune note en attente."}</p>
          </section>
          <section className="co-tiles">
            <Tuile Lien={Link} i={0} icone="supervise" valeur={d.etudiantsEncadres} label="Étudiants encadrés" sous={`cette année, sur ${d.maxEncadres} maximum`} to={`${BASE}/etudiants`} />
            <Tuile Lien={Link} i={1} icone="file" valeur={d.rapportsSansCommentaire} label="Rapports" sous="sans votre commentaire" to={`${BASE}/etudiants`} />
            <Tuile Lien={Link} i={2} icone="calendar" valeur={d.soutenancesAVenir} label="Soutenances" sous="à venir" to={`${BASE}/soutenances`} />
            <Tuile Lien={Link} i={3} icone="check" valeur={d.notesASaisir} label="Notes" sous="à saisir" to={`${BASE}/soutenances`} />
          </section>
          <Carte titre="Prochaines soutenances"><Echeances items={d.echeances} /></Carte>
        </>
      )}
    </Chargement>
  );
}
