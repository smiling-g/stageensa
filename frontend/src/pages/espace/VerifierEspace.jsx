// Ajout hors cahier des charges : vérification d'un document depuis l'espace du coordinateur ou de l'enseignant
// (même outil que la page publique /verifier, sans quitter l'espace ni perdre la session).
import { useOutletContext } from "react-router-dom";
import { VerificationDocument } from "../verifier/Verifier";
import { Carte, EnTete } from "./ui";
import "../login/Login.css";
import "../verifier/Verifier.css";

export default function VerifierEspace() {
  const { role } = useOutletContext();
  return (
    <>
      <EnTete titre="Vérifier un document"
        sous="Convention, fiche d'évaluation, attestation de fin de stage ou procès-verbal : vérifiez que le document est authentique et toujours valable." />
      <section className="verif-espace">
        <div className="verif-espace__outil">
          <VerificationDocument />
        </div>
        <Carte titre="Comment ça marche ?">
          <ol className="verif-espace__etapes">
            <li><strong>À l'émission</strong> : chaque convention validée, chaque fiche d'évaluation, chaque attestation et chaque procès-verbal validé reçoit un code unique
              de 12 caractères et un QR code, imprimés en bas de chaque page.</li>
            <li><strong>Par le code</strong> : n'importe qui scanne le QR code ou saisit le code pour voir l'état du document
              (authentique, annulé ou remplacé).</li>
            <li><strong>Par le fichier</strong> : le PDF déposé est comparé, octet par octet, à celui émis par l'école
              (empreinte SHA-256). Il n'est pas enregistré.</li>
          </ol>
          <p className="es-muted verif-espace__public">
            Les entreprises et les administrations utilisent la page publique, sans compte :{" "}
            <a href="/verifier">{window.location.host}/verifier</a>
            {role === "enseignant" ? "." : " (c'est l'adresse du QR code)."}
          </p>
        </Carte>
      </section>
    </>
  );
}
