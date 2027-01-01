// Ajout hors cahier des charges : signature et cachet électroniques, ajoutés une fois dans le profil
// puis placés par le site sur les PDF (convention, attestation, procès-verbal).
import { useEffect, useRef, useState } from "react";
import { Link, useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { confirmer } from "./confirmer";
import { Bouton, Carte, Fenetre } from "./ui";

const TEXTES = {
  entreprise: "Ils figurent sur les conventions que vous soumettez et sur les attestations que vous délivrez.",
  etudiant: "Elle figure sur votre convention quand vous la signez en ligne. C'est facultatif : vous pouvez aussi signer à la main.",
  enseignant: "Elle figure sur les procès-verbaux des soutenances que vous notez.",
  coordinateur: "Ils figurent sur les conventions et les procès-verbaux que vous validez.",
};

export function CarteSignatures({ moi, setMoi, role, action }) {
  const cachet = role === "entreprise" || role === "coordinateur";
  const general = role === "coordinateur" && !moi?.filiere;
  return (
    <Carte titre={general ? "Cachet électronique de l'école" : cachet ? "Signature et cachet électroniques" : "Signature électronique"}>
      <p className="es-muted">{general ? "Il figure sur les conventions et les procès-verbaux des filières dont le coordinateur n'a pas ajouté de cachet." : TEXTES[role]} Images PNG ou JPG, 1 Mo maximum, visibles par vous seul dans ce profil.</p>
      <div className="es-signatures">
        {/* Le coordinateur général ne valide ni convention ni procès-verbal : il n'a rien à signer */}
        {!general && <ImageSignature type="signature" titre="Ma signature" present={moi?.signatureDisponible} moi={moi} setMoi={setMoi} action={action} dessin />}
        {cachet && <ImageSignature type="cachet" titre={role === "entreprise" ? "Cachet de l'entreprise" : "Cachet de l'école"} present={moi?.cachetDisponible} moi={moi} setMoi={setMoi} action={action}
          aide={role === "coordinateur" ? (general ? "Il sert à toutes les filières." : "Sans cachet ici, celui du coordinateur général est utilisé.") : null} />}
      </div>
    </Carte>
  );
}

function ImageSignature({ type, titre, present, moi, setMoi, action, dessin, aide }) {
  const [apercu, setApercu] = useState(null);
  const [dessiner, setDessiner] = useState(false);
  const chemin = `/api/profil/${type}`;
  useEffect(() => {
    if (!present) return undefined;
    let url = null;
    let actif = true;
    api.image(chemin).then((u) => { url = u; if (actif) setApercu(u); }).catch(() => actif && setApercu(null));
    return () => { actif = false; if (url) URL.revokeObjectURL(url); };
  }, [present, moi, chemin]);
  const deposer = async (fichier) => {
    const r = await action(() => api.envoyer(chemin, { fichier }, "POST", 1), type === "signature" ? "Signature enregistrée." : "Cachet enregistré.");
    if (r) (setMoi(r), setDessiner(false));
  };
  const retirer = async () => {
    if (!(await confirmer("Les documents déjà créés ne changent pas. Les prochains laisseront la place vide.", { titre: `Retirer : ${titre.toLowerCase()} ?`, libelle: "Retirer", danger: true }))) return;
    const r = await action(() => api.del(chemin), "Image retirée.");
    if (r) (setMoi(r), setApercu(null));
  };
  return (
    <div className="es-signature">
      <h4>{titre}</h4>
      <div className="es-signature__vue">{present && apercu ? <img src={apercu} alt={titre} /> : <span>Aucune image</span>}</div>
      {aide && <p className="es-muted">{aide}</p>}
      <div className="es-inline">
        {dessin && <Bouton variante="primary" onClick={() => setDessiner(true)}>Dessiner</Bouton>}
        <label className={`co-btn co-btn--${dessin ? "ghost" : "primary"}`} style={{ cursor: "pointer" }}>
          Importer une image
          <input type="file" accept="image/png,image/jpeg" hidden onChange={(e) => { const f = e.target.files[0]; e.target.value = ""; if (f) deposer(f); }} />
        </label>
        {present && <Bouton icone="x" onClick={retirer}>Retirer</Bouton>}
      </div>
      {dessiner && <DessinSignature onFermer={() => setDessiner(false)} onValider={deposer} />}
    </div>
  );
}

const L = 720;
const H = 300;

/** Signature tracée à la souris ou au doigt, enregistrée en PNG transparent recadré autour du trait. */
export function DessinSignature({ onFermer, onValider }) {
  const toile = useRef(null);
  const dernier = useRef(null);
  const zone = useRef(null); // rectangle qui contient le trait
  const [vide, setVide] = useState(true);
  const point = (e) => {
    const r = toile.current.getBoundingClientRect();
    return { x: ((e.clientX - r.left) * L) / r.width, y: ((e.clientY - r.top) * H) / r.height };
  };
  const tracer = (a, b) => {
    const g = toile.current.getContext("2d");
    Object.assign(g, { lineWidth: 5, lineCap: "round", lineJoin: "round", strokeStyle: "#1f3a8a" });
    g.beginPath();
    g.moveTo(a.x, a.y);
    g.lineTo(b.x, b.y);
    g.stroke();
    const z = zone.current || { x1: L, y1: H, x2: 0, y2: 0 };
    zone.current = { x1: Math.min(z.x1, a.x, b.x), y1: Math.min(z.y1, a.y, b.y), x2: Math.max(z.x2, a.x, b.x), y2: Math.max(z.y2, a.y, b.y) };
    setVide(false);
  };
  const effacer = () => {
    toile.current.getContext("2d").clearRect(0, 0, L, H);
    zone.current = null;
    setVide(true);
  };
  const valider = async () => {
    const z = zone.current;
    const x = Math.max(0, z.x1 - 10);
    const y = Math.max(0, z.y1 - 10);
    const image = document.createElement("canvas");
    image.width = Math.min(L, z.x2 + 10) - x;
    image.height = Math.min(H, z.y2 + 10) - y;
    image.getContext("2d").drawImage(toile.current, -x, -y);
    const blob = await new Promise((ok) => image.toBlob(ok, "image/png"));
    await onValider(new File([blob], "signature.png", { type: "image/png" }));
  };
  return (
    <Fenetre titre="Dessiner ma signature" onFermer={onFermer}
      pied={<><Bouton onClick={effacer} disabled={vide}>Effacer</Bouton><Bouton variante="primary" icone="check" disabled={vide} onClick={valider}>Enregistrer</Bouton></>}>
      <p className="es-muted">Signez dans le cadre, avec la souris ou le doigt.</p>
      <canvas ref={toile} width={L} height={H} className="es-signature__toile" aria-label="Zone de signature"
        onPointerDown={(e) => { e.currentTarget.setPointerCapture?.(e.pointerId); dernier.current = point(e); tracer(dernier.current, dernier.current); }}
        onPointerMove={(e) => { if (!dernier.current) return; const p = point(e); tracer(dernier.current, p); dernier.current = p; }}
        onPointerUp={() => (dernier.current = null)}
        onPointerCancel={() => (dernier.current = null)} />
    </Fenetre>
  );
}

/** Rappel affiché là où la signature sert, tant qu'elle manque dans le profil. */
export function RappelSignature({ document }) {
  const { moi, role } = useOutletContext();
  if (!moi) return null;
  const general = role === "coordinateur" && !moi.filiere;
  const sansSignature = !general && !moi.signatureDisponible;
  const sansCachet = (role === "entreprise" || general) && !moi.cachetDisponible;
  if (!sansSignature && !sansCachet) return null;
  const manque = [sansSignature && "votre signature", sansCachet && (role === "entreprise" ? "votre cachet" : "le cachet de l'école")].filter(Boolean).join(" et ");
  return <p className="es-alert">Ajoutez {manque} dans <Link to={`/espace/${role}/profil`}>votre profil</Link> : le site {sansSignature && sansCachet ? "les" : sansSignature ? "la" : "le"} placera sur {document}.</p>;
}
