// F5.2, F5.3, F6.1 : rapports d'avancement (RG33, RG34), commentaires (RG35), rapport final (RG38), soutenance et notes.
import { useState } from "react";
import { api } from "../../services/api";
import { LIMITE_MO } from "../../services/fichiers";
import { Bouton, BoutonPdf, Carte, Champ, Chargement, EnTete, Statut, VersionsPdf, Vide, fmtDate, fmtDateHeure, fmtNote, useApi, useToast } from "../espace/ui";
import { libelle } from "../espace/libelles";

export function Rapports({ conventionId, montrer, peutCommenter, action }) {
  const etat = useApi(`/api/suivi/conventions/${conventionId}/rapports`);
  const [texte, setTexte] = useState({});
  return (
    <Chargement etat={etat}>
      {(rapports) =>
        rapports.length === 0 ? (
          <Vide>Aucun rapport d'avancement déposé.</Vide>
        ) : (
          <ul className="es-timeline">
            {rapports.map((r) => (
              <li key={r.id}>
                <header>
                  <div>
                    <strong>{r.titre}</strong>
                    <div className="es-muted">Déposé le {fmtDateHeure(r.dateDepot)}</div>
                  </div>
                  <BoutonPdf chemin={`/api/suivi/rapports/${r.id}/fichier`} onErreur={(m) => montrer(m, true)}>PDF</BoutonPdf>
                </header>
                {r.commentaires.map((c) => (
                  <p key={c.id} className="es-comment">
                    {c.contenu}
                    <small>{c.auteur} ({c.role === "ENTREPRISE" ? "tuteur" : "encadrant"}) · {fmtDateHeure(c.dateHeure)} · horodaté, non supprimable</small>
                  </p>
                ))}
                {peutCommenter && (
                  <div className="es-inline" style={{ marginTop: "0.6rem" }}>
                    <input className="es-input" style={{ flex: 1 }} placeholder="Ajouter un commentaire…" value={texte[r.id] || ""} onChange={(e) => setTexte({ ...texte, [r.id]: e.target.value })} />
                    <Bouton
                      variante="primary"
                      disabled={!texte[r.id]?.trim()}
                      onClick={async () => {
                        if (await action(() => api.post(`/api/suivi/rapports/${r.id}/commentaires`, { contenu: texte[r.id].trim() }), "Commentaire ajouté.")) {
                          setTexte({ ...texte, [r.id]: "" });
                          etat.recharger();
                        }
                      }}
                    >
                      Commenter
                    </Bouton>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )
      }
    </Chargement>
  );
}

export function CarteSoutenance({ s, montrer }) {
  return (
    <dl className="co-dl">
      {[["Filière", s.filiere], ["Date", `${fmtDateHeure(s.dateHeure)} → ${new Date(s.dateFin).toLocaleTimeString("fr-FR", { timeStyle: "short" })}`], ["Salle", s.salle],
        ["Jury", s.jury.map((m) => `${m.enseignant} (${libelle(m.role)})`).join(", ")],
        ["Moyenne du jury", s.moyenneJury != null ? `${fmtNote(s.moyenneJury)} / 20` : "pas encore disponible"],
        ["Procès-verbal", s.pvValide ? "validé : notes verrouillées" : "pas encore validé"],
        s.noteFinale != null && ["Note finale", `${fmtNote(s.noteFinale)} / 20 · ${s.admis ? "admis" : "non admis"}${s.mention ? " · mention " + libelle(s.mention) : ""}`],
      ].filter(Boolean).map(([k, v]) => <div key={k}><dt>{k}</dt><dd>{v}</dd></div>)}
      {s.pvDisponible && <div><dt>PV</dt><dd><VersionsPdf chemin={`/api/soutenances/${s.id}/pv`} onErreur={(m) => montrer(m, true)} /></dd></div>}
    </dl>
  );
}

export default function Suivi() {
  const conventions = useApi("/api/conventions/mes-conventions");
  const soutenances = useApi("/api/soutenances");
  const { action, montrer, element } = useToast();
  const [titre, setTitre] = useState("");
  const [cle, setCle] = useState(0);

  const deposerRapport = async (c, e) => {
    const fichier = e.target.files[0];
    e.target.value = "";
    if (!fichier) return;
    if (await action(() => api.envoyer(`/api/suivi/conventions/${c.id}/rapports`, { titre: titre.trim() || `Rapport d'avancement du ${new Date().toLocaleDateString("fr-FR")}`, fichier }), "Rapport déposé : votre encadrant est notifié.")) {
      setTitre("");
      setCle((k) => k + 1);
    }
  };
  const deposerFinal = async (c, e) => {
    const fichier = e.target.files[0];
    e.target.value = "";
    if (fichier && (await action(() => api.envoyer(`/api/soutenances/conventions/${c.id}/rapport-final`, { fichier }), "Rapport final déposé."))) conventions.recharger();
  };

  return (
    <>
      <EnTete titre="Suivi du stage et soutenance" sous="Un rapport d'avancement au moins tous les 15 jours pendant le stage." />
      <Chargement etat={conventions}>
        {(liste) => {
          const signees = liste.filter((c) => c.statut === "SIGNEE");
          if (!signees.length) return <Carte><p className="co-empty co-empty--big">Le suivi commence quand votre convention est signée.</p></Carte>;
          return signees.map((c) => {
            const s = (soutenances.data || []).find((x) => x.conventionId === c.id);
            const soutenu = !!s && new Date(s.dateHeure) <= new Date(); // RG38 : plus de dépôt une fois la soutenance commencée
            // RG34 : dépôt du début du stage jusqu'à 15 jours après la fin
            const jour = new Date().toLocaleDateString("sv");
            const limite = new Date(`${c.dateFin}T12:00:00`);
            limite.setDate(limite.getDate() + 15);
            const depotOuvert = jour >= c.dateDebut && jour <= limite.toLocaleDateString("sv");
            return (
              <div key={c.id} className="es-section">
                <div className="es-grid2">
                  <Carte titre={`Rapports d'avancement · ${c.offre}`} extra={<Statut s="SIGNEE" />}>
                    {depotOuvert ? <div className="es-inline" style={{ marginBottom: "0.8rem" }}>
                      <input className="es-input" style={{ flex: 1, minWidth: 180 }} placeholder="Titre du rapport" value={titre} onChange={(e) => setTitre(e.target.value)} />
                      <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>
                        Déposer un rapport (PDF)
                        <input type="file" accept="application/pdf" hidden onChange={(e) => deposerRapport(c, e)} />
                      </label>
                    </div> : null}
                    <p className="es-muted">{depotOuvert ? `PDF, ${LIMITE_MO} Mo maximum. ` : jour < c.dateDebut ? "Le dépôt ouvrira au début du stage. " : "Le dépôt est terminé. "}Dépôt possible du {fmtDate(c.dateDebut)} jusqu'à 15 jours après le {fmtDate(c.dateFin)}.</p>
                    <Rapports key={cle} conventionId={c.id} montrer={montrer} action={action} />
                  </Carte>
                  <Carte titre={c.type === "PFE" ? "Rapport final et soutenance" : "Validation du stage"}>
                    {c.type !== "PFE" ? (
                      <p className="es-muted">Seuls les PFE donnent lieu à une soutenance : ce stage est validé sur l'évaluation du tuteur.
                        {c.noteFinale != null && <><br /><strong>Note finale : {fmtNote(c.noteFinale)} / 20</strong></>}</p>
                    ) : (
                      <>
                        <Champ label={`Rapport final (PDF, ${LIMITE_MO} Mo maximum)`} aide={soutenu ? "La soutenance a eu lieu : le rapport final ne se remplace plus." : "À déposer avant la soutenance ; il passe à l'anti-plagiat."}>
                          <div className="es-inline">
                            {!soutenu && <label className="co-btn co-btn--primary" style={{ cursor: "pointer" }}>
                              Déposer le rapport final
                              <input type="file" accept="application/pdf" hidden onChange={(e) => deposerFinal(c, e)} />
                            </label>}
                            <BoutonPdf chemin={`/api/soutenances/conventions/${c.id}/rapport-final`} onErreur={() => montrer("Aucun rapport final déposé pour l'instant.", true)}>Voir le rapport déposé</BoutonPdf>
                          </div>
                        </Champ>
                        <div className="es-section">
                          <h4>Soutenance</h4>
                          {s ? <CarteSoutenance s={s} montrer={montrer} /> : <Vide>Pas encore planifiée par le coordinateur.</Vide>}
                        </div>
                      </>
                    )}
                  </Carte>
                </div>
              </div>
            );
          });
        }}
      </Chargement>
      {element}
    </>
  );
}
