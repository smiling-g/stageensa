// Recherche d'un enseignant par son nom, les moins chargés d'abord (RG32 : un enseignant complet n'est pas proposé).
import { useState } from "react";
import { CI } from "../coordinator/coordIcons";
import { ParEtapes, Recherche } from "./ui";

const simple = (s) => String(s).normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

export function ChoixEnseignant({ enseignants, valeur, onChange, exclus = [], charge = true }) {
  const [q, setQ] = useState("");
  const choisi = enseignants.find((e) => e.id === valeur);
  const plein = (e) => charge && e.etudiantsEncadres >= e.maximum;
  const liste = enseignants
    .filter((e) => !exclus.includes(e.id) && simple(`${e.nomComplet} ${e.email}`).includes(simple(q.trim())))
    .sort((a, b) => (charge ? a.etudiantsEncadres - b.etudiantsEncadres : 0) || a.nomComplet.localeCompare(b.nomComplet, "fr"));
  return (
    <div className="ce">
      <Recherche valeur={q} onChange={setQ} placeholder="Nom de l'enseignant…" />
      <ParEtapes lignes={liste}>{(affichees) => <ul className="ce-liste" role="listbox" aria-label="Enseignants">
        {affichees.map((e) => (
          <li key={e.id}>
            <button type="button" role="option" aria-selected={e.id === valeur} className={e.id === valeur ? "is-on" : ""} disabled={plein(e)} onClick={() => onChange(e.id)}>
              <span>{e.nomComplet}</span>
              {charge && <small>{plein(e) ? "complet" : `${e.etudiantsEncadres} / ${e.maximum}`}</small>}
              {e.id === valeur && <i aria-hidden="true">{CI.check}</i>}
            </button>
          </li>
        ))}
        {liste.length === 0 && <li className="co-empty">Aucun enseignant à ce nom.</li>}
      </ul>}</ParEtapes>
      {choisi && <p className="es-muted">Choisi : <strong>{choisi.nomComplet}</strong></p>}
    </div>
  );
}
