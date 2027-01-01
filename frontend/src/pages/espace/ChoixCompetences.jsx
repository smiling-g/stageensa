import { cle, decouper } from "./competences.js";
import { Bouton, useApi } from "./ui.jsx";

/** Cases des compétences, et « Autre » pour écrire celles qui manquent. `connues` : celles déjà choisies, même hors de la liste commune. */
export default function ChoixCompetences({ valeur, onChange, connues, disabled }) {
  const liste = useApi("/api/referentiel/competences");
  const parId = new Map([...(liste.data || []), ...(connues || [])].map((c) => [c.id, c]));
  const toutes = [...parId.values()].sort((a, b) => a.nom.localeCompare(b.nom, "fr"));
  const { ids, ajouts, saisie, autre } = valeur;
  const basculer = (id) => onChange({ ...valeur, ids: ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id] });
  const ajouter = () => {
    const n = { ...valeur, ids: [...ids], ajouts: [...ajouts], saisie: "" };
    for (const nom of decouper(saisie)) {
      const existante = toutes.find((c) => cle(c.nom) === cle(nom)); // déjà dans la liste : on la coche
      if (existante) n.ids.includes(existante.id) || n.ids.push(existante.id);
      else n.ajouts.some((x) => cle(x) === cle(nom)) || n.ajouts.push(nom);
    }
    onChange(n);
  };
  return (
    <>
      <div className="es-checks">
        {toutes.map((c) => (
          <label key={c.id} className={`es-check ${ids.includes(c.id) ? "is-on" : ""}`}>
            <input type="checkbox" disabled={disabled} checked={ids.includes(c.id)} onChange={() => basculer(c.id)} />{c.nom}
          </label>
        ))}
        {ajouts.map((nom) => (
          <label key={nom} className="es-check is-on">
            <input type="checkbox" checked onChange={() => onChange({ ...valeur, ajouts: ajouts.filter((x) => x !== nom) })} />{nom}
          </label>
        ))}
        {!disabled && (
          <label className={`es-check es-check--autre ${autre ? "is-on" : ""}`}>
            <input type="checkbox" checked={autre} onChange={() => onChange({ ...valeur, autre: !autre })} />Autre…
          </label>
        )}
      </div>
      {autre && !disabled && (
        <div className="es-autre">
          <input className="es-input" autoFocus maxLength={200} aria-label="Autre compétence" placeholder="Ex. : Power BI, Kubernetes" value={saisie}
            onChange={(e) => onChange({ ...valeur, saisie: e.target.value })} onKeyDown={(e) => e.key === "Enter" && (e.preventDefault(), ajouter())} />
          <Bouton disabled={!decouper(saisie).length} onClick={ajouter}>Ajouter</Bouton>
          <small>Une ou plusieurs compétences, séparées par des virgules.</small>
        </div>
      )}
    </>
  );
}
