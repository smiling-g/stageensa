// F2.4, F3.1 : recherche multicritère des offres visibles (RG11) et candidature (CV + lettre).
import { useEffect, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { CI } from "../coordinator/coordIcons";
import { controleTaille, LIMITE_MO, tailleLisible } from "../../services/fichiers";
import { Bouton, Carte, Champ, Coeur, Compatibilite, EnTete, Fenetre, Filtres, Rebours, Recherche, TYPES_OFFRE, TypeOffre, fmtDate, pluriel, tauxCompatibilite, useApi, useToast } from "../espace/ui";

export default function Offres() {
  const { moi } = useOutletContext();
  const [filtres, setFiltres] = useState({ q: "", type: "", ville: "", entrepriseId: "", competenceId: "" });
  const [page, setPage] = useState(0);
  const [q, setQ] = useState("");
  useEffect(() => {
    const t = setTimeout(() => (setFiltres((f) => ({ ...f, q })), setPage(0)), 350);
    return () => clearTimeout(t);
  }, [q]);
  const params = new URLSearchParams({ page, taille: 9 });
  Object.entries(filtres).forEach(([k, v]) => v && params.set(k, v));
  const etat = useApi(`/api/offres?${params}`);
  const competences = useApi("/api/referentiel/competences");
  const entreprises = useApi("/api/offres/entreprises");
  const mes = useApi("/api/candidatures/mes-candidatures");
  // Valeur ajoutée : « Recommandé pour vous » (offres de sa filière les plus compatibles avec ses compétences)
  const recos = useApi("/api/offres/recommandees?nombre=3");
  const [ouverte, setOuverte] = useState(null);
  const { action, element } = useToast();
  const dejaPostule = (id) => (mes.data || []).some((c) => c.offre.id === id);
  // Valeurs ajoutées : favoris, tri par compatibilité
  const favorisIds = useApi("/api/favoris/ids");
  const favorisListe = useApi("/api/favoris");
  const [vue, setVue] = useState("toutes");
  const [tri, setTri] = useState("recent");
  const estFavori = (id) => (favorisIds.data || []).includes(id);
  const basculerFavori = async (o) => {
    const ok = await action(() => (estFavori(o.id) ? api.del(`/api/favoris/${o.id}`) : api.post(`/api/favoris/${o.id}`)), estFavori(o.id) ? "Retirée des favoris." : "Ajoutée à vos favoris ❤");
    if (ok) (favorisIds.recharger(), favorisListe.recharger());
  };
  const taux = (o) => tauxCompatibilite(moi?.competenceIds, o.competences);
  const p = vue === "favoris" ? { contenu: favorisListe.data || [], totalPages: 1 } : etat.data;
  const offres = [...(p?.contenu || [])];
  if (tri === "compatibilite") offres.sort((a, b) => (taux(b) ?? -1) - (taux(a) ?? -1));
  if (tri === "limite") offres.sort((a, b) => String(a.dateLimite).localeCompare(String(b.dateLimite)));

  return (
    <>
      <EnTete titre="Offres de stage et de PFE" sous="Seules les offres publiées dont la date limite n'est pas dépassée sont affichées." />
      <div className="co-toolbar">
        <Filtres options={[{ id: "toutes", label: "Toutes les offres" }, { id: "favoris", label: "❤ Mes favoris" }]} valeur={vue} onChange={setVue}
          compte={(id) => (id === "favoris" ? favorisIds.data?.length || 0 : etat.data?.totalElements ?? "")} />
        <label className="es-inline es-muted">Trier par
          <select className="es-input" style={{ width: "auto" }} value={tri} onChange={(e) => setTri(e.target.value)}>
            <option value="recent">Plus récentes</option>
            <option value="compatibilite">Compatibilité avec mon profil</option>
            <option value="limite">Date limite la plus proche</option>
          </select>
        </label>
      </div>
      {vue === "toutes" && recos.data?.length > 0 && (
        <Carte titre="⭐ Recommandé pour vous" extra={<small>offres de votre filière les plus proches de vos compétences</small>} className="es-reco">
          <div className="es-reco__liste">
            {recos.data.map(({ offre: o, compatibilite }) => (
              <button key={o.id} type="button" className="es-reco__item" onClick={() => setOuverte(o)}>
                <span className="es-reco__texte">
                  <TypeOffre t={o.type} />
                  <strong>{o.titre}</strong>
                  <small>{o.entreprise.raisonSociale} · {o.lieu} · avant le {fmtDate(o.dateLimite)}</small>
                </span>
                <Compatibilite taux={compatibilite} />
              </button>
            ))}
          </div>
        </Carte>
      )}
      {!moi?.competenceIds?.length && <p className="es-alert">Ajoutez vos compétences dans « Mon profil » pour voir votre taux de compatibilité avec chaque offre.</p>}
      {vue === "toutes" && <div className="co-toolbar">
        <div className="es-inline">
          <select className="es-input" style={{ width: "auto" }} value={filtres.type} onChange={(e) => (setFiltres({ ...filtres, type: e.target.value }), setPage(0))}>
            <option value="">Tous les types</option>
            {Object.entries(TYPES_OFFRE).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
          <input className="es-input" style={{ width: 150 }} placeholder="Ville" value={filtres.ville} onChange={(e) => (setFiltres({ ...filtres, ville: e.target.value }), setPage(0))} />
          <select className="es-input" style={{ width: "auto" }} value={filtres.entrepriseId} onChange={(e) => (setFiltres({ ...filtres, entrepriseId: e.target.value }), setPage(0))}>
            <option value="">Toutes les entreprises</option>
            {(entreprises.data || []).map((x) => <option key={x.id} value={x.id}>{x.raisonSociale}</option>)}
          </select>
          <select className="es-input" style={{ width: "auto" }} value={filtres.competenceId} onChange={(e) => (setFiltres({ ...filtres, competenceId: e.target.value }), setPage(0))}>
            <option value="">Toutes les compétences</option>
            {(competences.data || []).map((c) => <option key={c.id} value={c.id}>{c.nom}</option>)}
          </select>
        </div>
        <Recherche valeur={q} onChange={setQ} placeholder="Mot-clé, entreprise…" />
      </div>}
      {etat.erreur && <p className="es-alert es-alert--ko">{etat.erreur}</p>}
      {p && p.contenu.length === 0 && <p className="co-empty co-empty--big">{vue === "favoris" ? "Aucun favori : cliquez sur le cœur d'une offre pour la garder ici." : "Aucune offre ne correspond à ces critères."}</p>}
      <div className="es-cards">
        {offres.map((o) => (
          <Carte key={o.id} className={`es-offre ${o.statut && o.statut !== "PUBLIEE" ? "es-offre--fermee" : ""}`}>
            <div onClick={() => setOuverte(o)} role="button" tabIndex={0} onKeyDown={(e) => e.key === "Enter" && setOuverte(o)}>
              <div className="es-inline" style={{ justifyContent: "space-between" }}>
                <span className="es-inline"><TypeOffre t={o.type} />{dejaPostule(o.id) && <span className="co-status co-status--ok">Déjà postulé</span>}</span>
                <Coeur actif={estFavori(o.id)} onClick={() => basculerFavori(o)} />
              </div>
              <h3 style={{ margin: "0.6rem 0 0.3rem" }}>{o.titre}</h3>
              <p>{o.entreprise.raisonSociale} · {o.entreprise.secteur}</p>
              <div className="es-meta" style={{ marginTop: "0.5rem" }}>
                <span>{CI.lieu}{o.lieu}</span><span>{CI.clock}{o.dureeMois} mois</span><span>{CI.users}{pluriel(o.nombrePlaces, "place", "places")}</span><span>{CI.calendar}avant le {fmtDate(o.dateLimite)}</span>
              </div>
              <div className="es-inline" style={{ justifyContent: "space-between", marginTop: "0.6rem" }}>
                {o.statut && o.statut !== "PUBLIEE" ? <span className="co-status co-status--draft">Plus ouverte</span> : <Rebours date={o.dateLimite} prefixe="Clôture " />}
                <Compatibilite taux={taux(o)} />
              </div>
              <div className="es-tags" style={{ marginTop: "0.5rem" }}>{o.competences.map((c) => <span key={c.id} className="es-tag">{c.nom}</span>)}</div>
            </div>
          </Carte>
        ))}
      </div>
      {vue === "toutes" && p && p.totalPages > 1 && (
        <div className="es-pager">
          <Bouton disabled={page === 0} onClick={() => setPage(page - 1)}>Précédent</Bouton>
          <span className="es-muted">Page {page + 1} / {p.totalPages} · {p.totalElements} offres</span>
          <Bouton disabled={page + 1 >= p.totalPages} onClick={() => setPage(page + 1)}>Suivant</Bouton>
        </div>
      )}
      {ouverte && (
        <DetailOffre
          offre={ouverte}
          moi={moi}
          taux={taux(ouverte)}
          favori={estFavori(ouverte.id)}
          onFavori={() => basculerFavori(ouverte)}
          dejaPostule={dejaPostule(ouverte.id)}
          onFermer={() => setOuverte(null)}
          onPostuler={async (champs) => {
            const ok = await action(() => api.envoyer("/api/candidatures", { offreId: ouverte.id, ...champs }), "Candidature envoyée : l'entreprise est notifiée.");
            if (ok) (setOuverte(null), mes.recharger(), recos.recharger());
          }}
        />
      )}
      {element}
    </>
  );
}

function DetailOffre({ offre: o, moi, taux, favori, onFavori, dejaPostule, onFermer, onPostuler }) {
  const [form, setForm] = useState(false);
  const [message, setMessage] = useState("");
  const [lettre, setLettre] = useState(null);
  const [cv, setCv] = useState(null);
  const [err, setErr] = useState("");
  const tropLourd = controleTaille([lettre, cv]);
  const envoyer = () => {
    if (!lettre) return setErr("La lettre de motivation (PDF) est obligatoire.");
    if (!cv && !moi?.cvDisponible) return setErr("Joignez votre CV ou déposez-le dans votre profil.");
    if (tropLourd) return; // déjà affiché en rouge sous les champs
    setErr("");
    onPostuler({ message, lettre, cv });
  };
  return (
    <Fenetre
      titre={o.titre}
      onFermer={onFermer}
      large
      pied={
        dejaPostule ? <span className="es-muted">Vous avez déjà postulé à cette offre.</span>
          : form ? <><Bouton onClick={() => setForm(false)}>Retour</Bouton><Bouton variante="primary" icone="check" onClick={envoyer}>Envoyer ma candidature</Bouton></>
            : <Bouton variante="primary" onClick={() => setForm(true)}>Postuler</Bouton>
      }
    >
      {!form ? (
        <>
          <div className="es-inline" style={{ justifyContent: "space-between" }}>
            <span className="es-inline"><TypeOffre t={o.type} /><span className="es-muted">{o.entreprise.raisonSociale} · {o.entreprise.ville}</span></span>
            <span className="es-inline"><Compatibilite taux={taux} /><Coeur actif={favori} onClick={onFavori} /></span>
          </div>
          <p style={{ whiteSpace: "pre-line" }}>{o.description}</p>
          <dl className="co-dl">
            {[["Période", `${fmtDate(o.dateDebut)} → ${fmtDate(o.dateFin)} (${o.dureeMois} mois)`], ["Lieu", o.lieu], ["Places", o.nombrePlaces],
              ["Date limite", <>{fmtDate(o.dateLimite)} <Rebours date={o.dateLimite} /></>], ["Filières", o.filieres.map((f) => f.code).join(", ")], ["Compétences", o.competences.map((c) => c.nom).join(", ") || "—"]].map(([k, v]) => (
              <div key={k}><dt>{k}</dt><dd>{v}</dd></div>
            ))}
          </dl>
        </>
      ) : (
        <div className="es-form es-form--one">
          <Champ label="Message à l'entreprise"><textarea rows={4} value={message} onChange={(e) => setMessage(e.target.value)} /></Champ>
          <Champ label="Lettre de motivation (PDF, obligatoire)" erreur={err}
            aide={lettre ? `${lettre.name} : ${tailleLisible(lettre.size)}` : undefined}>
            <input type="file" accept="application/pdf" onChange={(e) => (setLettre(e.target.files[0]), setErr(""))} />
          </Champ>
          <Champ label="CV (PDF)" aide={`${cv ? `${cv.name} : ${tailleLisible(cv.size)}. ` : ""}${moi?.cvDisponible ? "Facultatif : sinon le CV de votre profil est utilisé." : "Obligatoire : aucun CV dans votre profil."}`}>
            <input type="file" accept="application/pdf" onChange={(e) => (setCv(e.target.files[0]), setErr(""))} />
          </Champ>
          <p className={`es-taille ${tropLourd ? "is-ko" : ""}`} role={tropLourd ? "alert" : undefined}>
            {tropLourd || `Lettre et CV : ${LIMITE_MO} Mo maximum à eux deux${lettre || cv ? ` (actuellement ${tailleLisible((lettre?.size || 0) + (cv?.size || 0))})` : ""}.`}
          </p>
        </div>
      )}
    </Fenetre>
  );
}
