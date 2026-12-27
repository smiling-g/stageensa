package ma.ensa.backend.authenticite.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Réponse de la page publique de vérification. On ne montre que ce qui est déjà imprimé sur le document
 * (le nom de l'étudiant est abrégé) : seul celui qui a le document connaît son code.
 *
 * @param etat AUTHENTIQUE (document valable), ATTENTION (en cours de modification), INVALIDE (annulé ou remplacé),
 *             INCONNU (aucun document émis ne correspond)
 */
public record VerificationResponse(
        boolean authentique,
        String etat,
        String titre,
        String message,
        String type,
        String numero,
        String anneeUniversitaire,
        String etudiant,
        String filiere,
        String entreprise,
        String typeStage,
        LocalDate dateDebut,
        LocalDate dateFin,
        LocalDateTime dateEmission,
        LocalDateTime dateSignature,
        LocalDateTime dateSoutenance,
        Double noteFinale,
        String mention,
        Boolean admis,
        boolean controleFichier) {

    public static VerificationResponse inconnu(String message, boolean controleFichier) {
        return new VerificationResponse(false, "INCONNU", "Document non reconnu", message, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, controleFichier);
    }
}
