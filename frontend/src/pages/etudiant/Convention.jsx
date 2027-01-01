// F4 : convention de l'étudiant (cycle RG26), PDF (RG30), dépôt de la version signée (RG27), avenants (RG29).
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { Bouton, BoutonPdf, Carte, Chargement, EnTete, EtapesConvention, Statut, TypeOffre, fmtDate, fmtNote, VersionsPdf, useApi, useToast } from "../espace/ui";
import { useState } from "react";
import { useOutletContext } from "react-router-dom";
import { confirmer } from "../espace/confirmer";
import { DessinSignature } from "../espace/Signatures";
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
          c.noteFinale != null && ["Note finale", `${fmtNote(c.noteFinale)} / 20 · ${c.admis ? "admis" : "non admis"}${c.mention ? " · " + libelle(c.mention) : ""}`],
        ].filter(Boolean).map(([k, v]) => <div key={k}><dt>{k}</dt><dd style={{ whiteSpace: "pre-line" }}>{v || "—"}</dd></div>)}
      </dl>
      <div className="es-actions">
        {c.pdfDisponible && <VersionsPdf titre={`Convention ${c.numero}`} chemin={`/api/conventions/${c.id}/pdf`} onErreur={(m) => montrer(m, true)}>
          {/* Signée en ligne : la version électronique porte déjà toutes les signatures */}
          {c.versionSigneeDisponible && !c.signeeEnLigne && <BoutonPdf chemin={`/api/conventions/${c.id}/version-signee`} onErreur={(m) => montrer(m, true)}>Signée à la main (fichier déposé)</BoutonPdf>}
        </VersionsPdf>}
        {c.evaluee && <VersionsPdf titre="Fiche d'évaluation" chemin={`/api/suivi/conventions/${c.id}/fiche-evaluation`} onErreur={(m) => montrer(m, true)} />}
        {c.attestation && <VersionsPdf titre="Attestation de fin de stage" chemin={`/api/conventions/${c.id}/attestation`} onErreur={(m) => montrer(m, true)} />}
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

/** Signature en ligne, au choix : le site réunit les signatures et cachets de chacun, la convention est signée aussitôt. */
function SignerEnLigne({ c, action, onSignee }) {
  const { moi, setMoi } = useOutletContext();
  const [dessiner, setDessiner] = useState(false);
  const signer = async () => {
    const ok = await confirmer(`Votre signature sera placée sur la convention ${c.numero}, avec celles de l'entreprise et de l'école. Elle sera signée aussitôt et ne se modifiera plus que par un avenant.`,
      { titre: "Signer la convention ?", libelle: "Signer" });
    if (ok && (await action(() => api.post(`/api/conventions/${c.id}/signer-en-ligne`), "Convention signée : votre stage est officiel.", true))) onSignee();
  };
  const enregistrer = async (fichier) => {
    const r = await action(() => api.envoyer("/api/profil/signature", { fichier }, "POST", 1), "Signature enregistrée dans votre profil.");
    if (r) (setMoi(r), setDessiner(false), signer());
  };
  const manque = c.manqueSignatureEnLigne || [];
  return (
    <>
      <p><strong>En ligne :</strong> {manque.length ? `pas encore possible, il manque ${manque.join(", ")}.` : "rien à imprimer, la convention est signée tout de suite."}</p>
      {manque.length === 0 && <div className="es-actions"><Bouton variante="primary" icone="check" onClick={() => (moi?.signatureDisponible ? signer() : setDessiner(true))}>Signer en ligne</Bouton></div>}
      {dessiner && <DessinSignature onFermer={() => setDessiner(false)} onValider={enregistrer} />}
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
                    {c.motifRejetSignature ? `${c.motifRejetSignature} Signez de nouveau la convention.` : `Signez votre convention avant le ${fmtDate(c.dateDebut)}, en ligne ou à la main.`}
                    <SignerEnLigne c={c} action={action} onSignee={etat.recharger} />
                    <p><strong>À la main :</strong> imprimez la version sans cachet, faites-la signer et cacheter, scannez-la, puis déposez-la ici. Le coordinateur la vérifie.</p>
                    <div className="es-actions">
                      <label className="co-btn co-btn--ghost" style={{ cursor: "pointer" }}>
                        Déposer la version signée (PDF)
                        <input type="file" accept="application/pdf" hidden onChange={(e) => deposer(c, e)} />
                      </label>
                      <span className="es-muted">PDF, {LIMITE_MO} Mo maximum</span>
                    </div>
                  </div>
                )}
                {c.evaluee && !c.attestation && <p className="es-alert es-alert--ok">Votre fiche d'évaluation est prête. Votre coordinateur la voit aussi : vous n'avez pas à la lui envoyer.</p>}
                {c.attestation && <p className="es-alert es-alert--ok">Votre fiche d'évaluation et votre attestation de fin de stage sont prêtes. Votre coordinateur les voit aussi : vous n'avez pas à les lui envoyer.</p>}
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
