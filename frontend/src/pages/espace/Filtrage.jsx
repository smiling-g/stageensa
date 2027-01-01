// Recherche, filtres et tri communs à toutes les listes des 4 espaces.
// Le tri et la recherche restent visibles ; les autres critères s'ouvrent avec le bouton « Filtres ».
import { useState } from "react";
import { CI } from "../coordinator/coordIcons";
import { Recherche } from "./ui";

const sansAccent = (s) => String(s ?? "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();
const rempli = (v) => v !== undefined && v !== "" && v !== null;

/**
 * Filtre une liste déjà chargée.
 * champs : [{ id, label, valeur: (ligne) => valeur ou liste de valeurs, libelle?, options?, type? }]
 *   - sans type : liste déroulante, ses choix viennent des données ;
 *   - type "min" : la valeur de la ligne doit être au moins celle choisie (options obligatoires) ;
 *   - type "texte" : saisie libre (seulement quand le serveur filtre) ;
 *   - type "periode" : deux dates (du, au).
 * tris : [{ id, label, compare }], le premier est celui par défaut.
 */
export function useFiltrage(lignes, { texte, champs = [], tris = [] }) {
  const [q, setQ] = useState("");
  const [valeurs, setValeurs] = useState({});
  const [tri, setTri] = useState(tris[0]?.id || "");
  const toutes = lignes || [];

  const passe = (x, c) => {
    if (c.type === "periode") {
      const d = String(c.valeur(x) || "").slice(0, 10);
      const du = valeurs[`${c.id}-du`], au = valeurs[`${c.id}-au`];
      if ((du || au) && !d) return false;
      return (!du || d >= du) && (!au || d <= au);
    }
    const choix = valeurs[c.id];
    if (!rempli(choix)) return true;
    const v = c.valeur(x);
    if (c.type === "min") return v != null && v >= Number(choix);
    return Array.isArray(v) ? v.map(String).includes(choix) : String(v) === choix;
  };
  const mots = sansAccent(q).split(/\s+/).filter(Boolean);
  const filtrees = toutes.filter((x) => {
    const t = mots.length ? sansAccent(texte(x)) : "";
    return mots.every((m) => t.includes(m)) && champs.every((c) => passe(x, c));
  });
  const compare = tris.find((t) => t.id === tri)?.compare;
  if (compare) filtrees.sort(compare);

  const champsAffiches = champs.map((c) => {
    if (c.type === "periode" || c.options) return c;
    const vus = new Map();
    toutes.forEach((x) => [c.valeur(x)].flat().forEach((v) => rempli(v) && vus.set(String(v), c.libelle ? c.libelle(v) : String(v))));
    return { ...c, options: [...vus].sort((a, b) => a[1].localeCompare(b[1], "fr", { numeric: true })) };
  });

  return {
    lignes: filtrees,
    total: toutes.length,
    barre: {
      q, onQ: setQ, champs: champsAffiches, valeurs, tris, tri, onTri: setTri,
      onValeur: (id, v) => setValeurs((a) => ({ ...a, [id]: v })),
      onEffacer: () => (setValeurs({}), setQ("")),
    },
  };
}

/** Barre affichée au-dessus d'une liste. children : onglets de statut, placés à gauche. */
export function BarreFiltres({ q, onQ, placeholder = "Rechercher…", champs = [], valeurs = {}, onValeur, onEffacer, tris = [], tri, onTri, children }) {
  const [ouvert, setOuvert] = useState(false);
  const utiles = champs.filter((c) => ["periode", "texte"].includes(c.type) || c.options?.length > 0);
  const actifs = utiles.filter((c) => rempli(valeurs[c.id]) || rempli(valeurs[`${c.id}-du`]) || rempli(valeurs[`${c.id}-au`])).length;
  return (
    <div className="fi">
      <div className="fi-ligne">
        {children}
        <div className="fi-outils">
          <Recherche valeur={q} onChange={onQ} placeholder={placeholder} />
          {tris.length > 1 && (
            <select className="es-input fi-tri" aria-label="Trier par" value={tri} onChange={(e) => onTri(e.target.value)}>
              {tris.map((t) => <option key={t.id} value={t.id}>{t.label}</option>)}
            </select>
          )}
          {utiles.length > 0 && (
            <button type="button" className={`fi-bouton ${actifs ? "is-on" : ""}`} aria-expanded={ouvert} onClick={() => setOuvert(!ouvert)}>
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 6h16M7 12h10M10 18h4" /></svg>
              Filtres{actifs > 0 && <em>{actifs}</em>}
            </button>
          )}
        </div>
      </div>
      {ouvert && utiles.length > 0 && (
        <div className="fi-panneau">
          {utiles.map((c) =>
            c.type === "periode" ? (
              <div key={c.id} className="fi-champ fi-champ--periode">
                <span>{c.label}</span>
                <div>
                  <input className="es-input" type="date" aria-label={`${c.label}, du`} value={valeurs[`${c.id}-du`] || ""} onChange={(e) => onValeur(`${c.id}-du`, e.target.value)} />
                  <input className="es-input" type="date" aria-label={`${c.label}, au`} value={valeurs[`${c.id}-au`] || ""} onChange={(e) => onValeur(`${c.id}-au`, e.target.value)} />
                </div>
              </div>
            ) : c.type === "texte" ? (
              <label key={c.id} className="fi-champ">
                <span>{c.label}</span>
                <input className="es-input" placeholder={c.exemple} value={valeurs[c.id] || ""} onChange={(e) => onValeur(c.id, e.target.value)} />
              </label>
            ) : (
              <label key={c.id} className="fi-champ">
                <span>{c.label}</span>
                <select className="es-input" value={valeurs[c.id] || ""} onChange={(e) => onValeur(c.id, e.target.value)}>
                  <option value="">{c.tous || "Tous"}</option>
                  {c.options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                </select>
              </label>
            )
          )}
          <button type="button" className="fi-effacer" onClick={onEffacer} disabled={!actifs && !q}>{CI.x} Tout effacer</button>
        </div>
      )}
    </div>
  );
}

/* ---------- comparateurs courants ---------- */
export const parDate = (f, sens = 1) => (a, b) => sens * String(f(a) || "9999").localeCompare(String(f(b) || "9999"));
/** Plus récentes : d'abord l'année universitaire, puis l'ordre de création. */
export const parAnnee = (a, b) => String(b.anneeUniversitaire || "").localeCompare(String(a.anneeUniversitaire || "")) || b.id - a.id;
export const parTexte = (f) => (a, b) => String(f(a) || "").localeCompare(String(f(b) || ""), "fr");
