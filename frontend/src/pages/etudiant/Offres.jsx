// F2.4, F3.1 : recherche multicritère des offres visibles (RG11) et candidature (CV + lettre).
import { useEffect, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { Bouton, Carte, Champ, EnTete, Fenetre, Recherche, TYPES_OFFRE, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

export default function Offres() {
  const { moi } = useOutletContext();
  const [filtres, setFiltres] = useState({ q: "", type: "", ville: "", competenceId: "" });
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
  const mes = useApi("/api/candidatures/mes-candidatures");
  const [ouverte, setOuverte] = useState(null);
  const { action, element } = useToast();
  const dejaPostule = (id) => (mes.data || []).some((c) => c.offre.id === id);
  const p = etat.data;

  return (
    <>
      <EnTete titre="Offres de stage et de PFE" sous="Seules les offres publiées dont la date limite n'est pas dépassée sont affichées (RG11)." />
      <div className="co-toolbar">
        <div className="es-inline">
          <select className="es-input" style={{ width: "auto" }} value={filtres.type} onChange={(e) => (setFiltres({ ...filtres, type: e.target.value }), setPage(0))}>
            <option value="">Tous les types</option>
            {Object.entries(TYPES_OFFRE).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
          <input className="es-input" style={{ width: 150 }} placeholder="Ville" value={filtres.ville} onChange={(e) => (setFiltres({ ...filtres, ville: e.target.value }), setPage(0))} />
          <select className="es-input" style={{ width: "auto" }} value={filtres.competenceId} onChange={(e) => (setFiltres({ ...filtres, competenceId: e.target.value }), setPage(0))}>
            <option value="">Toutes les compétences</option>
            {(competences.data || []).map((c) => <option key={c.id} value={c.id}>{c.nom}</option>)}
          </select>
        </div>
        <Recherche valeur={q} onChange={setQ} placeholder="Mot-clé, entreprise…" />
      </div>
      {etat.erreur && <p className="es-alert es-alert--ko">{etat.erreur}</p>}
      {p && p.contenu.length === 0 && <p className="co-empty co-empty--big">Aucune offre ne correspond à ces critères.</p>}
      <div className="es-cards">
        {(p?.contenu || []).map((o) => (
          <Carte key={o.id} className="es-offre">
            <div onClick={() => setOuverte(o)} role="button" tabIndex={0} onKeyDown={(e) => e.key === "Enter" && setOuverte(o)}>
              <div className="es-inline" style={{ justifyContent: "space-between" }}>
                <TypeOffre t={o.type} />
                {dejaPostule(o.id) && <span className="co-status co-status--ok">Déjà postulé</span>}
              </div>
              <h3 style={{ margin: "0.6rem 0 0.3rem" }}>{o.titre}</h3>
              <p>{o.entreprise.raisonSociale} · {o.entreprise.secteur}</p>
              <div className="es-meta" style={{ marginTop: "0.5rem" }}>
                <span>📍 {o.lieu}</span><span>⏱ {o.dureeMois} mois</span><span>👥 {o.nombrePlaces} place(s)</span><span>⏳ avant le {fmtDate(o.dateLimite)}</span>
              </div>
              <div className="es-tags" style={{ marginTop: "0.5rem" }}>{o.competences.map((c) => <span key={c.id} className="es-tag">{c.nom}</span>)}</div>
            </div>
          </Carte>
        ))}
      </div>
      {p && p.totalPages > 1 && (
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
          dejaPostule={dejaPostule(ouverte.id)}
          onFermer={() => setOuverte(null)}
          onPostuler={async (champs) => {
            const ok = await action(() => api.envoyer("/api/candidatures", { offreId: ouverte.id, ...champs }), "Candidature envoyée : l'entreprise est notifiée.");
            if (ok) (setOuverte(null), mes.recharger());
          }}
        />
      )}
      {element}
    </>
  );
}

function DetailOffre({ offre: o, moi, dejaPostule, onFermer, onPostuler }) {
  const [form, setForm] = useState(false);
  const [message, setMessage] = useState("");
  const [lettre, setLettre] = useState(null);
  const [cv, setCv] = useState(null);
  const [err, setErr] = useState("");
  const envoyer = () => {
    if (!lettre) return setErr("La lettre de motivation (PDF) est obligatoire.");
    if (!cv && !moi?.cvDisponible) return setErr("Joignez votre CV ou déposez-le dans votre profil.");
    setErr("");
    onPostuler({ message, lettre, cv });
  };
  return (
    <Fenetre
      titre={o.titre}
      onFermer={onFermer}
      large
      pied={
        dejaPostule ? <span className="es-muted">Vous avez déjà postulé à cette offre (RG15).</span>
          : form ? <><Bouton onClick={() => setForm(false)}>Retour</Bouton><Bouton variante="primary" icone="check" onClick={envoyer}>Envoyer ma candidature</Bouton></>
            : <Bouton variante="primary" onClick={() => setForm(true)}>Postuler</Bouton>
      }
    >
      {!form ? (
        <>
          <div className="es-inline"><TypeOffre t={o.type} /><span className="es-muted">{o.entreprise.raisonSociale} · {o.entreprise.ville}</span></div>
          <p style={{ whiteSpace: "pre-line" }}>{o.description}</p>
          <dl className="co-dl">
            {[["Période", `${fmtDate(o.dateDebut)} → ${fmtDate(o.dateFin)} (${o.dureeMois} mois)`], ["Lieu", o.lieu], ["Places", o.nombrePlaces],
              ["Date limite", fmtDate(o.dateLimite)], ["Filières", o.filieres.map((f) => f.code).join(", ")], ["Compétences", o.competences.map((c) => c.nom).join(", ") || "—"]].map(([k, v]) => (
              <div key={k}><dt>{k}</dt><dd>{v}</dd></div>
            ))}
          </dl>
        </>
      ) : (
        <div className="es-form es-form--one">
          <Champ label="Message à l'entreprise"><textarea rows={4} value={message} onChange={(e) => setMessage(e.target.value)} /></Champ>
          <Champ label="Lettre de motivation (PDF, obligatoire)" erreur={err}><input type="file" accept="application/pdf" onChange={(e) => setLettre(e.target.files[0])} /></Champ>
          <Champ label="CV (PDF)" aide={moi?.cvDisponible ? "Facultatif : sinon le CV de votre profil est utilisé." : "Obligatoire : aucun CV dans votre profil."}>
            <input type="file" accept="application/pdf" onChange={(e) => setCv(e.target.files[0])} />
          </Champ>
        </div>
      )}
    </Fenetre>
  );
}
