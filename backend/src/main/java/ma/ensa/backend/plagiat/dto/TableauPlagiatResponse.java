package ma.ensa.backend.plagiat.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Ajout hors cahier des charges : centre anti-plagiat (tous les rapports finals visibles, avec leur résultat).
 *
 * @param base nombre de rapports finals de la plateforme (toutes années) auxquels chaque rapport est comparé
 */
public record TableauPlagiatResponse(
        String annee,
        String perimetre,
        int seuilAlerte,
        int base,
        int analyses,
        int eleves,
        int moyens,
        int illisibles,
        Double moyenne,
        List<Ligne> rapports) {

    /**
     * @param role ENCADRANT ou JURY pour un enseignant, null pour un coordinateur
     * @param statut ANALYSE ou TEXTE_INSUFFISANT
     */
    public record Ligne(Long conventionId, String etudiant, String filiere, String sujet, String entreprise,
            LocalDateTime dateDepot, String role, String statut, Double taux, String niveau, int sources,
            String sourcePrincipale) {
    }
}
