// F4 : convention de l'étudiant (cycle RG26), PDF (RG30), dépôt de la version signée (RG27), avenants (RG29).
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { BoutonPdf, Carte, Chargement, EnTete, Statut, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";
import { libelle } from "../espace/libelles";

export const ETAPES = ["BROUILLON", "A_VALIDER", "VALIDEE", "SIGNEE"];
export function Etapes({ statut }) {
  if (!ETAPES.includes(statut)) return <Statut s={statut} />;
  const pos = ETAPES.indexOf(statut);
  return (
    <div className="es-steps">
      {ETAPES.map((s, i) => <span key={s} className={`es-step ${i < pos ? "is-done" : i === pos ? "is-now" : ""}`}>{["Brouillon", "À valider", "Validée", "Signée"][i]}</span>)}
    </div>
  );
}

export function DetailConvention({ c, montrer }) {
  return (
    <>
      <dl className="co-dl">
        {[["Numéro", c.numero || "attribué à la validation"], ["Étudiant", `${c.etudiant} (${c.filiere})`], ["Entreprise", c.entreprise],
          ["Tuteur", c.tuteur ? `${c.tuteur.prenom} ${c.tuteur.nom}${c.tuteur.fonction ? ", " + c.tuteur.fonction : ""}` : "à désigner par l'entreprise"],
          ["Période", c.dateDebut ? `${fmtDate(c.dateDebut)} → ${fmtDate(c.dateFin)}` : "—"], ["Sujet", c.sujet], ["Missions", c.missions],
          ["Gratification", c.gratificationMensuelle ? `${Number(c.gratificationMensuelle).toLocaleString("fr-FR")} MAD / mois` : "Aucune"],
          ["Année", c.anneeUniversitaire], c.motifRefus && ["Motif du refus", c.motifRefus],
          c.noteFinale != null && ["Note finale", `${c.noteFinale} / 20 · ${c.admis ? "admis" : "non admis"}${c.mention ? " · " + libelle(c.mention) : ""}`],
        ].filter(Boolean).map(([k, v]) => <div key={k}><dt>{k}</dt><dd style={{ whiteSpace: "pre-line" }}>{v || "—"}</dd></div>)}
      </dl>
      <div className="es-actions">
        {c.pdfDisponible && <BoutonPdf chemin={`/api/conventions/${c.id}/pdf`} onErreur={(m) => montrer(m, true)}>PDF {c.numero}</BoutonPdf>}
        {c.versionSigneeDisponible && <BoutonPdf chemin={`/api/conventions/${c.id}/version-signee`} onErreur={(m) => montrer(m, true)}>Version signée</BoutonPdf>}
      </div>
      {c.avenants.length > 0 && (
        <div className="co-history">
          <h4>Avenants</h4>
          <ul>{c.avenants.map((a) => <li key={a.id}><strong>{fmtDate(a.dateAvenant)}</strong> · {a.motif}<p>{a.modification}</p></li>)}</ul>
        </div>
      )}
    </>
  );
}

export default function Convention() {
  const etat = useApi("/api/conventions/mes-conventions");
  const { action, montrer, element } = useToast();
  const deposer = async (c, e) => {
    const fichier = e.target.files[0];
    if (!fichier) return;
    if (await action(() => api.envoyer(`/api/conventions/${c.id}/version-signee`, { fichier }), "Version signée déposée : la convention est SIGNÉE.")) etat.recharger();
    e.target.value = "";
  };
  return (
    <>
      <EnTete titre="Ma convention de stage" sous="Créée automatiquement à la confirmation du stage, complétée par l'entreprise puis validée par le coordinateur." />
      <Chargement etat={etat}>
        {(liste) =>
          liste.length === 0 ? (
            <Carte><p className="co-empty co-empty--big">Aucune convention pour l'instant. Confirmez une candidature acceptée pour la créer.</p></Carte>
          ) : (
            liste.map((c) => (
              <Carte key={c.id} titre={<span className="es-inline">{c.offre} <TypeOffre t={c.type} /></span>} extra={<Statut s={c.statut} />} className="es-section">
                <Etapes statut={c.statut} />
                {c.statut === "BROUILLON" && <p className="es-alert">L'entreprise doit compléter la convention (tuteur, période, sujet, missions) puis la soumettre au coordinateur.</p>}
                {c.statut === "A_VALIDER" && <p className="es-alert">La convention attend la validation du coordinateur.</p>}
                {c.statut === "VALIDEE" && (
                  <div className="es-alert es-alert--ok">
                    Convention validée : téléchargez le PDF et faites-le signer. Déposez la version signée avant le {fmtDate(c.dateDebut)}, une fois votre encadrant pédagogique affecté par le coordinateur.
                    <div className="es-actions">
                      <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>
                        Déposer la version signée (PDF)
                        <input type="file" accept="application/pdf" hidden onChange={(e) => deposer(c, e)} />
                      </label>
                      <span className="es-muted">PDF, {LIMITE_MO} Mo maximum</span>
                    </div>
                  </div>
                )}
                <DetailConvention c={c} montrer={montrer} />
              </Carte>
            ))
          )
        }
      </Chargement>
      {element}
    </>
  );
}
