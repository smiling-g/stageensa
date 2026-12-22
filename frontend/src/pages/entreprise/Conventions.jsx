// F4.1, F4.2, F4.6 : l'entreprise complète la convention (RG25), la soumet, ajoute des avenants (RG29).
import { useState } from "react";
import { api } from "../../services/api";
import { DetailConvention, Etapes } from "../etudiant/Convention";
import { Bouton, Champ, Chargement, EnTete, Fenetre, Fiche, Maitre, Statut, Tableau, TypeOffre, fmtDate, useApi, useToast } from "../espace/ui";

export default function Conventions() {
  const etat = useApi("/api/conventions/mes-conventions");
  const [sel, setSel] = useState(null);
  const [form, setForm] = useState(null);
  const { action, montrer, element } = useToast();
  const c = (etat.data || []).find((x) => x.id === sel);
  const recharger = () => etat.recharger();
  return (
    <>
      <EnTete titre="Conventions de stage" sous="Complétez le tuteur, la période, le sujet et les missions, puis soumettez au coordinateur (RG25, RG26)." />
      <Chargement etat={etat}>
        {(liste) => (
          <Maitre
            ouvert={!!c}
            onFermer={() => setSel(null)}
            tableau={
              <Tableau
                colonnes={[
                  { label: "Convention", cell: (x) => <><strong>{x.numero || "N° à la validation"}</strong><small>{x.etudiant} · {x.offre}</small></> },
                  { label: "Type", cell: (x) => <TypeOffre t={x.type} /> },
                  { label: "Début", cell: (x) => fmtDate(x.dateDebut) },
                  { label: "Statut", cell: (x) => <Statut s={x.statut} /> },
                ]}
                lignes={liste}
                selection={sel}
                onSelect={(x) => setSel(x.id)}
                vide="Aucune convention : elles apparaissent quand un étudiant confirme son stage."
              />
            }
            detail={
              c && (
                <Fiche statut={<Statut s={c.statut} />} titre={`${c.etudiant} · ${c.offre}`} onFermer={() => setSel(null)}>
                  <Etapes statut={c.statut} />
                  <DetailConvention c={c} montrer={montrer} />
                  <footer className="co-actions">
                    <div className="co-actions__row">
                      {c.statut === "BROUILLON" && <Bouton onClick={() => setForm({ type: "completer" })}>Compléter</Bouton>}
                      {c.statut === "BROUILLON" && <Bouton variante="primary" onClick={async () => (await action(() => api.post(`/api/conventions/${c.id}/soumettre`), "Convention envoyée au coordinateur.")) && recharger()}>Soumettre au coordinateur</Bouton>}
                      {c.statut === "SIGNEE" && <Bouton onClick={() => setForm({ type: "avenant" })}>Ajouter un avenant</Bouton>}
                    </div>
                  </footer>
                </Fiche>
              )
            }
          />
        )}
      </Chargement>
      {form?.type === "completer" && c && (
        <FormCompleter c={c} onFermer={() => setForm(null)} onValider={async (corps) => (await action(() => api.put(`/api/conventions/${c.id}`, corps), "Convention complétée.")) && (setForm(null), recharger())} />
      )}
      {form?.type === "avenant" && c && (
        <FormAvenant onFermer={() => setForm(null)} onValider={async (corps) => (await action(() => api.post(`/api/conventions/${c.id}/avenants`, corps), "Avenant ajouté (RG29).")) && (setForm(null), recharger())} />
      )}
      {element}
    </>
  );
}

function FormCompleter({ c, onFermer, onValider }) {
  const tuteurs = useApi("/api/tuteurs");
  const [f, setF] = useState({ tuteurId: c.tuteur?.id || "", dateDebut: c.dateDebut || "", dateFin: c.dateFin || "", sujet: c.sujet || "", missions: c.missions || "", gratificationMensuelle: c.gratificationMensuelle || "" });
  return (
    <Fenetre titre="Compléter la convention" onFermer={onFermer} large
      pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" onClick={() => onValider({ ...f, tuteurId: f.tuteurId ? Number(f.tuteurId) : null, gratificationMensuelle: f.gratificationMensuelle === "" ? null : Number(f.gratificationMensuelle) })}>Enregistrer</Bouton></>}>
      <div className="es-form">
        <Champ label="Tuteur en entreprise" aide="Ajoutez vos tuteurs dans « Profil et tuteurs »." large>
          <select value={f.tuteurId} onChange={(e) => setF({ ...f, tuteurId: e.target.value })}>
            <option value="">Choisir…</option>
            {(tuteurs.data || []).map((t) => <option key={t.id} value={t.id}>{t.prenom} {t.nom}{t.fonction ? ` (${t.fonction})` : ""}</option>)}
          </select>
        </Champ>
        <Champ label="Début du stage"><input type="date" value={f.dateDebut} onChange={(e) => setF({ ...f, dateDebut: e.target.value })} /></Champ>
        <Champ label="Fin du stage"><input type="date" value={f.dateFin} onChange={(e) => setF({ ...f, dateFin: e.target.value })} /></Champ>
        <Champ label="Sujet" large><input value={f.sujet} onChange={(e) => setF({ ...f, sujet: e.target.value })} /></Champ>
        <Champ label="Missions" large><textarea rows={4} value={f.missions} onChange={(e) => setF({ ...f, missions: e.target.value })} /></Champ>
        <Champ label="Gratification mensuelle (MAD)" aide="Laissez vide si aucune ; sinon montant strictement positif (RG25)."><input type="number" min="0" step="50" value={f.gratificationMensuelle} onChange={(e) => setF({ ...f, gratificationMensuelle: e.target.value })} /></Champ>
      </div>
    </Fenetre>
  );
}

function FormAvenant({ onFermer, onValider }) {
  const [f, setF] = useState({ motif: "", modification: "" });
  return (
    <Fenetre titre="Avenant à la convention signée" onFermer={onFermer} pied={<><Bouton onClick={onFermer}>Annuler</Bouton><Bouton variante="primary" onClick={() => onValider(f)}>Ajouter</Bouton></>}>
      <p className="es-alert">Une convention signée n'est plus modifiable : toute modification passe par un avenant (RG29).</p>
      <div className="es-form es-form--one">
        <Champ label="Motif"><input value={f.motif} onChange={(e) => setF({ ...f, motif: e.target.value })} /></Champ>
        <Champ label="Modification"><textarea rows={4} value={f.modification} onChange={(e) => setF({ ...f, modification: e.target.value })} /></Champ>
      </div>
    </Fenetre>
  );
}
