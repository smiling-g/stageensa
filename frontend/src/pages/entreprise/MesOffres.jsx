// F2.1 à F2.3 : publication des offres (RG7 à RG14).
import { useState } from "react";
import { api } from "../../services/api";
import { confirmer } from "../espace/confirmer";
import { BarreFiltres, parDate, parTexte, useFiltrage } from "../espace/Filtrage";
import { Bouton, Champ, Chargement, DUREES, EnTete, Fenetre, Fiche, Filtres, Maitre, Rebours, Statut, TYPES_OFFRE, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

const FILTRES = [{ id: "ALL", label: "Toutes" }, { id: "BROUILLON", label: "Brouillons" }, { id: "EN_ATTENTE", label: "En attente" }, { id: "PUBLIEE", label: "Publiées" }, { id: "REFUSEE", label: "Refusées" }, { id: "CLOTUREE", label: "Clôturées" }];
const VIDE = { titre: "", description: "", type: "PFE", dureeMois: 4, dateDebut: "", dateFin: "", lieu: "", nombrePlaces: 1, dateLimite: "", filiereIds: [], competenceIds: [] };

function ajouterMois(date, mois) {
  if (!date) return "";
  const d = new Date(date + "T00:00");
  d.setMonth(d.getMonth() + Number(mois));
  return d.toISOString().slice(0, 10);
}

export default function MesOffres() {
  const etat = useApi("/api/offres/mes-offres");
  const [filtre, setFiltre] = useState("ALL");
  const [sel, setSel] = useState(null);
  const [edition, setEdition] = useState(null);
  const { action, element } = useToast();
  const liste = etat.data || [];
  const o = liste.find((x) => x.id === sel);
  const f = useFiltrage(liste.filter((x) => filtre === "ALL" || x.statut === filtre), {
    texte: (x) => [x.titre, x.lieu, ...x.filieres.map((k) => k.code), ...x.competences.map((k) => k.nom)].join(" "),
    champs: [
      { id: "type", label: "Type", valeur: (x) => x.type, libelle: (v) => TYPES_OFFRE[v] },
      { id: "filiere", label: "Filière", tous: "Toutes", valeur: (x) => x.filieres.map((k) => k.code) },
      { id: "lieu", label: "Ville", tous: "Toutes", valeur: (x) => x.lieu },
      { id: "annee", label: "Année universitaire", tous: "Toutes", valeur: (x) => x.anneeUniversitaire },
      { id: "limite", label: "Date limite", type: "periode", valeur: (x) => x.dateLimite },
    ],
    tris: [{ id: "recent", label: "Plus récentes", compare: (a, b) => b.id - a.id }, { id: "limite", label: "Date limite proche", compare: parDate((x) => x.dateLimite) }, { id: "titre", label: "Titre de A à Z", compare: parTexte((x) => x.titre) }],
  });
  const faire = async (fn, msg) => (await action(fn, msg)) && etat.recharger();

  return (
    <>
      <EnTete titre="Mes offres" sous="Une offre est publiée dès qu'un coordinateur de filière la valide.">
        <Bouton variante="primary" icone="offer" onClick={() => setEdition({ ...VIDE })}>Nouvelle offre</Bouton>
      </EnTete>
      <BarreFiltres {...f.barre} placeholder="Titre, ville, compétence…">
        <Filtres options={FILTRES} valeur={filtre} onChange={setFiltre} compte={(f) => (f === "ALL" ? liste.length : liste.filter((x) => x.statut === f).length)} />
      </BarreFiltres>
      <Chargement etat={etat}>
        {() => (
          <Maitre
            ouvert={!!o}
            onFermer={() => setSel(null)}
            icone="offer"
            tableau={
              <Tableau
                colonnes={[
                  { label: "Offre", cell: (x) => <><strong>{x.titre}</strong><small>{x.lieu} · {x.anneeUniversitaire}</small></> },
                  { label: "Type", cell: (x) => <TypeOffre t={x.type} /> },
                  { label: "Places", cell: (x) => x.nombrePlaces },
                  { label: "Date limite", cell: (x) => <>{fmtDate(x.dateLimite)}{x.statut === "PUBLIEE" && <small><Rebours date={x.dateLimite} /></small>}</> },
                  { label: "Statut", cell: (x) => <Statut s={x.statut} /> },
                ]}
                lignes={f.lignes}
                selection={sel}
                onSelect={(x) => setSel(x.id)}
                vide="Aucune offre dans cette vue."
              />
            }
            detail={
              o && (
                <Fiche
                  statut={<Statut s={o.statut} />}
                  titre={o.titre}
                  onFermer={() => setSel(null)}
                  lignes={[
                    ["Type", TYPES_OFFRE[o.type]], ["Période", `${fmtDate(o.dateDebut)} → ${fmtDate(o.dateFin)} (${o.dureeMois} mois)`],
                    ["Lieu", o.lieu], ["Places", o.nombrePlaces], ["Date limite", fmtDate(o.dateLimite)],
                    ["Filières", o.filieres.map((f) => f.code).join(", ")], ["Compétences", o.competences.map((c) => c.nom).join(", ")],
                    o.validations?.length > 0 && ["Décision par filière", o.validations.map((v) => `${v.filiere} : ${{ EN_ATTENTE: "en attente", VALIDEE: "validée", REFUSEE: `refusée${v.motif ? ` (${v.motif})` : ""}` }[v.statut]}`).join(" · ")],
                    o.motifRefus && ["Motif du refus", o.motifRefus], ["Description", o.description],
                  ]}
                >
                  <footer className="co-actions">
                    <div className="co-actions__row">
                      {(o.statut === "BROUILLON" || o.statut === "PUBLIEE") && <Bouton onClick={() => setEdition(o)}>Modifier</Bouton>}
                      {o.statut === "BROUILLON" && <Bouton variante="primary" onClick={() => faire(() => api.post(`/api/offres/${o.id}/soumettre`), "Offre envoyée au coordinateur pour validation.")}>Soumettre</Bouton>}
                      {o.statut === "REFUSEE" && <Bouton variante="primary" onClick={() => faire(() => api.post(`/api/offres/${o.id}/corriger`), "Offre repassée en brouillon : corrigez-la puis soumettez-la.")}>Corriger</Bouton>}
                      {o.statut === "PUBLIEE" && <Bouton onClick={() => confirmer("Les étudiants ne pourront plus postuler à cette offre.", { titre: "Clôturer cette offre ?", libelle: "Clôturer" }).then((ok) => ok && faire(() => api.post(`/api/offres/${o.id}/cloturer`), "Offre clôturée."))}>Clôturer</Bouton>}
                      {o.statut !== "CLOTUREE" && (
                        <Bouton variante="danger" onClick={() => confirmer("Si elle a reçu des candidatures, elle sera clôturée à la place.", { titre: "Supprimer cette offre ?", libelle: "Supprimer", danger: true }).then((ok) => ok && faire(async () => { await api.del(`/api/offres/${o.id}`); setSel(null); }, "Offre supprimée ou clôturée."))}>
                          Supprimer
                        </Bouton>
                      )}
                    </div>
                  </footer>
                </Fiche>
              )
            }
          />
        )}
      </Chargement>
      {edition && (
        <FormOffre
          offre={edition}
          onFermer={() => setEdition(null)}
          onEnregistrer={async (corps) => {
            const ok = await action(() => (edition.id ? api.put(`/api/offres/${edition.id}`, corps) : api.post("/api/offres", corps)), edition.id ? "Offre modifiée." : "Offre créée en brouillon.");
            if (ok) (setEdition(null), etat.recharger(), setSel(ok.id));
          }}
        />
      )}
      {element}
    </>
  );
}

function FormOffre({ offre, onFermer, onEnregistrer }) {
  const filieres = useApi("/api/referentiel/filieres");
  const competences = useApi("/api/referentiel/competences");
  const publiee = offre.statut === "PUBLIEE"; // RG12 : seuls description et date limite modifiables
  const [f, setF] = useState({
    ...VIDE, ...offre,
    filiereIds: offre.filieres ? offre.filieres.map((x) => x.id) : offre.filiereIds,
    competenceIds: offre.competences ? offre.competences.map((x) => x.id) : offre.competenceIds,
  });
  const [min, max] = DUREES[f.type];
  const maj = (k, v) =>
    setF((x) => {
      const n = { ...x, [k]: v };
      if (k === "type") n.dureeMois = Math.min(Math.max(n.dureeMois, DUREES[v][0]), DUREES[v][1]);
      if (["type", "dureeMois", "dateDebut"].includes(k) && n.dateDebut) n.dateFin = ajouterMois(n.dateDebut, n.dureeMois);
      return n;
    });
  const bascule = (k, id) => maj(k, f[k].includes(id) ? f[k].filter((x) => x !== id) : [...f[k], id]);
  return (
    <Fenetre
      titre={offre.id ? "Modifier l'offre" : "Nouvelle offre"}
      onFermer={onFermer}
      large
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" icone="check" onClick={() => onEnregistrer({ ...f, dureeMois: Number(f.dureeMois), nombrePlaces: Number(f.nombrePlaces) })}>Enregistrer</Bouton></>}
    >
      {publiee && <p className="es-alert">Offre publiée : seules la description et la date limite peuvent évoluer.</p>}
      <div className="es-form">
        <Champ label="Titre" large><input disabled={publiee} value={f.titre} onChange={(e) => maj("titre", e.target.value)} /></Champ>
        <Champ label="Type"><select disabled={publiee} value={f.type} onChange={(e) => maj("type", e.target.value)}>{Object.entries(TYPES_OFFRE).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Champ>
        <Champ label={`Durée : ${min} à ${max} mois`}><input disabled={publiee} type="number" min={min} max={max} value={f.dureeMois} onChange={(e) => maj("dureeMois", e.target.value)} /></Champ>
        <Champ label="Date de début"><input disabled={publiee} type="date" value={f.dateDebut || ""} onChange={(e) => maj("dateDebut", e.target.value)} /></Champ>
        <Champ label="Date de fin"><input disabled={publiee} type="date" value={f.dateFin || ""} onChange={(e) => maj("dateFin", e.target.value)} /></Champ>
        <Champ label="Date limite de candidature" aide="Après aujourd'hui et avant le début du stage."><input type="date" value={f.dateLimite || ""} onChange={(e) => maj("dateLimite", e.target.value)} /></Champ>
        <Champ label="Nombre de places"><input disabled={publiee} type="number" min={1} value={f.nombrePlaces} onChange={(e) => maj("nombrePlaces", e.target.value)} /></Champ>
        <Champ label="Lieu" large><input disabled={publiee} value={f.lieu} onChange={(e) => maj("lieu", e.target.value)} /></Champ>
        <Champ label="Description et missions" large><textarea rows={4} value={f.description} onChange={(e) => maj("description", e.target.value)} /></Champ>
        <Champ label="Filières visées" large>
          <div className="es-checks">{(filieres.data || []).map((x) => <label key={x.id} className={`es-check ${f.filiereIds.includes(x.id) ? "is-on" : ""}`}><input type="checkbox" disabled={publiee} checked={f.filiereIds.includes(x.id)} onChange={() => bascule("filiereIds", x.id)} />{x.code}</label>)}</div>
        </Champ>
        <Champ label="Compétences recherchées" large>
          <div className="es-checks">{(competences.data || []).map((x) => <label key={x.id} className={`es-check ${f.competenceIds.includes(x.id) ? "is-on" : ""}`}><input type="checkbox" disabled={publiee} checked={f.competenceIds.includes(x.id)} onChange={() => bascule("competenceIds", x.id)} />{x.nom}</label>)}</div>
        </Champ>
      </div>
    </Fenetre>
  );
}
