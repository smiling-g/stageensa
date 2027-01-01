// F4 : convention de l'étudiant (cycle RG26), PDF (RG30), dépôt de la version signée (RG27), avenants (RG29).
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { BoutonPdf, Carte, Chargement, EnTete, EtapesConvention, Statut, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";
import { libelle } from "../espace/libelles";
import { etatConvention } from "../espace/filtresConventions";

export const ETAPES = ["BROUILLON", "A_VALIDER", "VALIDEE", "SIGNEE"];
export function Etapes({ statut }) {
  if (!ETAPES.includes(statut)) return <Statut s={statut} />;
  return <EtapesConvention statut={statut} />;
}

export function DetailConvention({ c, montrer }) {
  return (
    <>
      <dl className="co-dl">
        {[["Numéro", c.numero || "attribué à la validation"], ["Étudiant", `${c.etudiant} (${c.filiere})`], ["Entreprise", c.entreprise],
          ["Tuteur", c.tuteur ? `${c.tuteur.prenom} ${c.tuteur.nom}${c.tuteur.fonction ? ", " + c.tuteur.fonction : ""}` : "à désigner par l'entreprise"],
          ["Encadrant pédagogique", c.encadrant || "choisi par le coordinateur à la validation"],
          ["Période", c.dateDebut ? `${fmtDate(c.dateDebut)} → ${fmtDate(c.dateFin)}` : "—"], ["Sujet", c.sujet], ["Missions", c.missions],
          ["Gratification", c.gratificationMensuelle ? `${Number(c.gratificationMensuelle).toLocaleString("fr-FR")} MAD / mois` : "Aucune"],
          ["Année", c.anneeUniversitaire], c.motifRefus && [c.statut === "ANNULEE" ? "Motif de l'annulation" : "Motif du refus", c.motifRefus], c.motifRejetSignature && ["Version signée rejetée", c.motifRejetSignature],
          c.attestation && ["Attestation de fin de stage", `${c.attestation} · délivrée par l'entreprise`],
          c.noteFinale != null && ["Note finale", `${c.noteFinale} / 20 · ${c.admis ? "admis" : "non admis"}${c.mention ? " · " + libelle(c.mention) : ""}`],
        ].filter(Boolean).map(([k, v]) => <div key={k}><dt>{k}</dt><dd style={{ whiteSpace: "pre-line" }}>{v || "—"}</dd></div>)}
      </dl>
      <div className="es-actions">
        {c.pdfDisponible && <BoutonPdf chemin={`/api/conventions/${c.id}/pdf`} onErreur={(m) => montrer(m, true)}>PDF {c.numero}</BoutonPdf>}
        {c.versionSigneeDisponible && <BoutonPdf chemin={`/api/conventions/${c.id}/version-signee`} onErreur={(m) => montrer(m, true)}>Version signée</BoutonPdf>}
        {c.attestation && <BoutonPdf chemin={`/api/conventions/${c.id}/attestation`} onErreur={(m) => montrer(m, true)}>Attestation de fin de stage</BoutonPdf>}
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
    if (await action(() => api.envoyer(`/api/conventions/${c.id}/version-signee`, { fichier }), "Version signée déposée : le coordinateur va la vérifier.")) etat.recharger();
    e.target.value = "";
  };
  return (
    <>
      <EnTete titre="Ma convention de stage" sous="Complétée par l'entreprise, validée par le coordinateur, signée, puis vérifiée." />
      <Chargement etat={etat}>
        {(liste) =>
          liste.length === 0 ? (
            <Carte><p className="co-empty co-empty--big">Aucune convention pour l'instant. Confirmez une candidature acceptée pour la créer.</p></Carte>
          ) : (
            liste.map((c) => (
              <Carte key={c.id} titre={<span className="es-inline">{c.offre} <TypeOffre t={c.type} /></span>} extra={<Statut s={etatConvention(c)} />} className="es-section">
                <Etapes statut={c.statut} />
                {c.statut === "BROUILLON" && <p className="es-alert">L'entreprise complète la convention, puis l'envoie au coordinateur.</p>}
                {c.statut === "A_VALIDER" && <p className="es-alert">La convention attend la validation du coordinateur.</p>}
                {c.statut === "REFUSEE" && <p className="es-alert es-alert--ko">Le coordinateur a refusé la convention. L'entreprise doit la corriger : votre stage reste réservé.</p>}
                {c.statut === "ANNULEE" && <p className="es-alert es-alert--ko">Cette convention est annulée : vous pouvez de nouveau postuler.</p>}
                {c.signatureAVerifier && <p className="es-alert es-alert--ok">Version signée déposée : le coordinateur la vérifie.</p>}
                {c.statut === "VALIDEE" && !c.signatureAVerifier && (
                  <div className={`es-alert ${c.motifRejetSignature ? "es-alert--ko" : "es-alert--ok"}`}>
                    {c.motifRejetSignature ? `${c.motifRejetSignature} Déposez un nouveau fichier signé.` : `Téléchargez le PDF, signez-le et complétez les signatures ou cachets qui manquent, puis déposez la version signée avant le ${fmtDate(c.dateDebut)}.`}
                    <div className="es-actions">
                      <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>
                        Déposer la version signée (PDF)
                        <input type="file" accept="application/pdf" hidden onChange={(e) => deposer(c, e)} />
                      </label>
                      <span className="es-muted">PDF, {LIMITE_MO} Mo maximum</span>
                    </div>
                  </div>
                )}
                {c.attestation && <p className="es-alert es-alert--ok">Votre attestation de fin de stage est prête. Votre coordinateur la voit aussi : vous n'avez pas à la lui envoyer.</p>}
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
