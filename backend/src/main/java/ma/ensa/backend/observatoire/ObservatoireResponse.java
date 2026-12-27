package ma.ensa.backend.observatoire;

import java.util.List;

/**
 * Ajout hors cahier des charges : observatoire des compétences (vision « direction de l'école »).
 * Les parts sont en pourcentage, arrondies à l'unité.
 */
public record ObservatoireResponse(
        Long anneeId,
        String annee,
        String anneePrecedente,
        Long filiereId,
        String filiere,
        boolean filiereImposee,
        int offres,
        int etudiants,
        int etudiantsAvecCompetences,
        List<Demande> demandees,
        List<Ecart> manquantes,
        List<Tendance> tendances,
        List<Recruteur> entreprises,
        List<Option> filieres) {

    /** Compétence demandée : nombre d'offres et part des offres qui la demandent. */
    public record Demande(String competence, int offres, int part) {
    }

    /** Compétence demandée par les entreprises mais peu déclarée par les étudiants. */
    public record Ecart(String competence, int partOffres, int partEtudiants, int ecart) {
    }

    /** Évolution de la demande par rapport à l'année précédente (en points de pourcentage). */
    public record Tendance(String competence, int partAvant, int partMaintenant, int evolution) {
    }

    /** Entreprise : stagiaires recrutés (conventions validées ou signées), offres publiées, candidatures reçues. */
    public record Recruteur(String entreprise, String secteur, int stagiaires, int offres, int candidatures) {
    }

    public record Option(Long id, String nom) {
    }
}
