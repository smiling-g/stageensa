package ma.ensa.backend.suivi.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.ensa.backend.suivi.Affectation;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.suivi.RapportAvancement;

/** DTO du module 5 (suivi), regroupés dans un seul fichier. */
public final class SuiviDtos {

    private SuiviDtos() {
    }

    public record AffectationRequest(@NotNull Long conventionId, @NotNull Long enseignantId) {
    }

    public record AffectationResponse(Long id, Long conventionId, String etudiant, Long enseignantId, String enseignant,
            LocalDate dateAffectation) {
        public static AffectationResponse de(Affectation a) {
            return new AffectationResponse(a.getId(), a.getConvention().getId(),
                    a.getConvention().getCandidature().getEtudiant().getNomComplet(),
                    a.getEnseignant().getId(), a.getEnseignant().getNomComplet(), a.getDateAffectation());
        }
    }

    /** F5.1 : charge de chaque enseignant pour l'année en cours (RG32). */
    /** Écran d'encadrement du coordinateur : stages validés ou signés et leur encadrant (null si aucun). */
    public record StageEncadrement(Long conventionId, String numero, String statut, String type, String etudiant,
            String filiere, String entreprise, String sujet, java.time.LocalDate dateDebut, java.time.LocalDate dateFin, boolean rapportFinalDepose,
            Long enseignantId, String enseignant) {
    }

    public record ChargeEnseignant(Long id, String nomComplet, String email, long etudiantsEncadres, int maximum) {
    }

    public record CommentaireRequest(@NotBlank String contenu) {
    }

    public record CommentaireResponse(Long id, String auteur, String role, String contenu, LocalDateTime dateHeure) {
    }

    public record RapportResponse(Long id, String titre, LocalDateTime dateDepot, List<CommentaireResponse> commentaires) {
        public static RapportResponse de(RapportAvancement r) {
            return new RapportResponse(r.getId(), r.getTitre(), r.getDateDepot(), r.getCommentaires().stream()
                    .map(c -> new CommentaireResponse(c.getId(), c.getAuteur().getNomComplet(), c.getAuteur().getRole().name(),
                            c.getContenu(), c.getDateHeure()))
                    .toList());
        }
    }

    public record NoteCritereRequest(@NotNull Long critereId,
            @Min(value = 0, message = "Chaque note doit être comprise entre 0 et 20")
            @Max(value = 20, message = "Chaque note doit être comprise entre 0 et 20") int note) {
    }

    public record EvaluationRequest(
            @Size(max = 2000, message = "L'appréciation compte au plus 2000 caractères") String appreciation, @NotEmpty List<@Valid NoteCritereRequest> notes) {
    }

    public record NoteCritereResponse(Long critereId, String critere, int note) {
    }

    public record EvaluationResponse(Long id, Long conventionId, LocalDate dateEvaluation, String appreciation, double moyenne,
            List<NoteCritereResponse> notes) {
        public static EvaluationResponse de(EvaluationTuteur e) {
            return new EvaluationResponse(e.getId(), e.getConvention().getId(), e.getDateEvaluation(), e.getAppreciation(),
                    e.calculerMoyenne(), e.getNotes().stream()
                            .map(n -> new NoteCritereResponse(n.getCritere().getId(), n.getCritere().getLibelle(), n.getNote()))
                            .toList());
        }
    }

    public record CritereDto(Long id, String libelle) {
    }
}
