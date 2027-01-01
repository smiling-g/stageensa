// F2.4, F3.1 : recherche multicritère des offres visibles (RG11) et candidature (CV + lettre).
import { useEffect, useState } from "react";
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { CI } from "../coordinator/coordIcons";
import { controleTaille, LIMITE_MO, tailleLisible } from "../../services/fichiers";
import { BarreFiltres } from "../espace/Filtrage";
import { Bouton, Carte, Champ, Coeur, Compatibilite, EnTete, Fenetre, Filtres, Rebours, TYPES_OFFRE, TypeOffre, fmtDate, pluriel, tauxCompatibilite, useApi, useToast, ParEtapes, VoirPlus } from "../espace/ui";
import { anneeCycle } from "../espace/libelles";

const AUCUN = { q: "", type: "", ville: "", entrepriseId: "", competenceId: "", duree: "" };
// Chaque année voit les offres de son stage et des années suivantes ; elle postule seulement aux siennes
const ORDRE = ["STAGE_INITIATION", "STAGE_ETE", "PFE"];
const ANNEE = { STAGE_INITIATION: "1ère année", STAGE_ETE: "2ème année", PFE: "3ème année" };

const PAR_ETAPE = 9;

export default function Offres() {
  const { moi } = useOutletContext();
  const [filtres, setFiltres] = useState(AUCUN);
  const [etapes, setEtapes] = useState(1); // 9 offres, puis 9 de plus à chaque clic
  const [tri, setTri] = useState("limite");
  const [q, setQ] = useState("");
  useEffect(() => {
    const t = setTimeout(() => (setFiltres((f) => ({ ...f, q })), setEtapes(1)), 350);
    return () => clearTimeout(t);
  }, [q]);
  const params = new URLSearchParams({ page: 0, taille: PAR_ETAPE * etapes });
  Object.entries(filtres).forEach(([k, v]) => v && params.set(k, v));
  const avecCompetences = moi?.competenceIds?.length > 0;
  if (tri === "compatibilite") params.set("parCompatibilite", "true");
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
  const typesVisibles = ORDRE.slice(Math.max(0, ORDRE.indexOf(moi?.typeDeStage)));
  const monStage = (mes.data || []).find((c) => c.confirmee);
  const estFavori = (id) => (favorisIds.data || []).includes(id);
  const basculerFavori = async (o) => {
    const ok = await action(() => (estFavori(o.id) ? api.del(`/api/favoris/${o.id}`) : api.post(`/api/favoris/${o.id}`)), estFavori(o.id) ? "Retirée des favoris." : "Ajoutée à vos favoris.");
    if (ok) (favorisIds.recharger(), favorisListe.recharger());
  };
  const taux = (o) => tauxCompatibilite(moi?.competenceIds, o.competences);
  const p = vue === "favoris" ? { contenu: favorisListe.data || [], totalPages: 1 } : etat.data;
  const offres = [...(p?.contenu || [])];
  if (tri === "compatibilite") offres.sort((a, b) => (taux(b) ?? -1) - (taux(a) ?? -1));
  if (tri === "limite") offres.sort((a, b) => String(a.dateLimite).localeCompare(String(b.dateLimite)));

  return (
    <>
      <EnTete titre="Offres de stage et de PFE" sous={moi?.typeDeStage ? `${anneeCycle(moi.anneeEtude)} : vous postulez aux offres « ${TYPES_OFFRE[moi.typeDeStage]} ».` : ""} />
      {monStage && <p className="es-alert es-alert--ok">Votre stage « {monStage.offre.titre} » est confirmé : vous pouvez consulter les offres, mais plus postuler cette année.</p>}
      <BarreFiltres q={q} onQ={setQ} placeholder="Mot-clé, entreprise…" tri={tri} onTri={(t) => (setTri(t), setEtapes(1))}
        tris={[{ id: "limite", label: "Date limite proche" }, avecCompetences && { id: "compatibilite", label: "Plus compatibles" }].filter(Boolean)}
        valeurs={filtres} onValeur={(id, v) => (setFiltres((f) => ({ ...f, [id]: v })), setEtapes(1))}
        onEffacer={() => (setFiltres(AUCUN), setQ(""), setEtapes(1))}
        champs={vue === "favoris" ? [] : [
          { id: "type", label: "Type de stage", options: typesVisibles.length > 1 ? typesVisibles.map((t) => [t, TYPES_OFFRE[t]]) : [] },
          { id: "ville", label: "Ville", type: "texte", exemple: "Ex. Rabat" },
          { id: "entrepriseId", label: "Entreprise", tous: "Toutes", options: (entreprises.data || []).map((x) => [String(x.id), x.raisonSociale]) },
          { id: "competenceId", label: "Compétence", tous: "Toutes", options: (competences.data || []).map((c) => [String(c.id), c.nom]) },
          { id: "duree", label: "Durée", tous: "Toutes", options: [1, 2, 3, 4, 5, 6].map((m) => [String(m), `${m} mois`]) },
        ]}>
        <Filtres options={[{ id: "toutes", label: "Toutes les offres" }, { id: "favoris", label: "Mes favoris" }]} valeur={vue} onChange={setVue}
          compte={(id) => (id === "favoris" ? favorisIds.data?.length || 0 : etat.data?.totalElements ?? "")} />
      </BarreFiltres>
      {vue === "toutes" && !monStage && recos.data?.length > 0 && (
        <Carte titre="Recommandé pour vous" extra={<small>selon vos compétences</small>} className="es-reco">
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
      {etat.erreur && <p className="es-alert es-alert--ko">{etat.erreur}</p>}
      {p && p.contenu.length === 0 && <p className="co-empty co-empty--big">{vue === "favoris" ? "Aucun favori : cliquez sur le cœur d'une offre pour la garder ici." : "Aucune offre ne correspond à ces critères."}</p>}
      {/* Les favoris sont tous chargés ; les autres offres arrivent par étapes du serveur */}
      <ParEtapes key={vue} lignes={offres} parPage={vue === "favoris" ? PAR_ETAPE : 0}>{(affichees) => <div className="es-cards">
        {affichees.map((o) => (
          <Carte key={o.id} className={`es-offre ${o.statut && o.statut !== "PUBLIEE" ? "es-offre--fermee" : ""}`}>
            <div onClick={() => setOuverte(o)} role="button" tabIndex={0} onKeyDown={(e) => e.key === "Enter" && setOuverte(o)}>
              <div className="es-inline" style={{ justifyContent: "space-between" }}>
                <span className="es-inline"><TypeOffre t={o.type} />{dejaPostule(o.id) && <span className="co-status co-status--ok">Déjà postulé</span>}{moi?.typeDeStage && o.type !== moi.typeDeStage && <span className="co-status co-status--draft">Pour la {ANNEE[o.type]}</span>}</span>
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
      </div>}</ParEtapes>
      {vue === "toutes" && p && <VoirPlus affichees={offres.length} total={p.totalElements} parPage={PAR_ETAPE} onPlus={() => setEtapes(etapes + 1)} onMoins={() => (setEtapes(1), window.scrollTo({ top: 0, behavior: "smooth" }))} />}
      {ouverte && (
        <DetailOffre
          offre={ouverte}
          moi={moi}
          taux={taux(ouverte)}
          favori={estFavori(ouverte.id)}
          onFavori={() => basculerFavori(ouverte)}
          dejaPostule={dejaPostule(ouverte.id)}
          bloque={monStage ? "Votre stage de l'année est déjà confirmé." : moi?.typeDeStage && ouverte.type !== moi.typeDeStage ? `Cette offre est réservée aux étudiants de ${ANNEE[ouverte.type]}.` : ""}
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

function DetailOffre({ offre: o, moi, taux, favori, onFavori, dejaPostule, bloque, onFermer, onPostuler }) {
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
          : bloque ? <span className="es-muted">{bloque}</span>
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
