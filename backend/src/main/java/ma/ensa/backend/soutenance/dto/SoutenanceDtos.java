package ma.ensa.backend.soutenance.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.ensa.backend.soutenance.MembreJury;
import ma.ensa.backend.soutenance.Mention;
import ma.ensa.backend.soutenance.RoleJury;
import ma.ensa.backend.soutenance.Soutenance;

/** DTO du module 6 (soutenances), regroupés dans un seul fichier. */
public final class SoutenanceDtos {

    private SoutenanceDtos() {
    }

    /** F6.2, F6.3 : planification et jury (l'encadrant est ajouté automatiquement, RG39). */
    public record SoutenanceRequest(@NotNull Long conventionId, @NotNull LocalDateTime dateHeure, @NotNull Long salleId,
            @NotNull Long presidentId, @NotNull Long examinateurId) {
    }

    public record NoteRequest(@NotNull(message = "Saisissez une note")
            @DecimalMin(value = "0", message = "La note doit être comprise entre 0 et 20")
            @DecimalMax(value = "20", message = "La note doit être comprise entre 0 et 20") Double note) {
    }

    public record SalleRequest(@NotBlank String nom, @Min(1) int capacite) {
    }

    /** saisie : la note existe ; note : sa valeur, seulement pour le membre lui-même et le coordinateur. */
    public record MembreResponse(Long enseignantId, String enseignant, RoleJury role, Double note, boolean saisie) {
        static MembreResponse de(MembreJury m, java.util.function.Predicate<MembreJury> noteVisible) {
            return new MembreResponse(m.getEnseignant().getId(), m.getEnseignant().getNomComplet(), m.getRole(),
                    noteVisible.test(m) ? m.getNote() : null, m.getNote() != null);
        }
    }

    /** stageEvalue : le tuteur a noté le stage, le PV peut être validé dès que le jury a noté aussi. */
    public record SoutenanceResponse(Long id, Long conventionId, String etudiant, String filiere, String sujet,
            String entreprise, LocalDateTime dateHeure, LocalDateTime dateFin, Long salleId, String salle,
            List<MembreResponse> jury, Double moyenneJury, boolean pvValide, boolean pvDisponible,
            Double noteFinale, Boolean admis, Mention mention, Long anneeId, boolean stageEvalue) {

        public static SoutenanceResponse de(Soutenance s, Double moyenneJury, boolean pvValide, boolean pvDisponible, boolean stageEvalue,
                java.util.function.Predicate<MembreJury> noteVisible) {
            var c = s.getConvention();
            var et = c.getCandidature().getEtudiant();
            return new SoutenanceResponse(s.getId(), c.getId(), et.getNomComplet(), et.getFiliere().getCode(), c.getSujet(),
                    c.getCandidature().getOffre().getEntreprise().getRaisonSociale(), s.getDateHeure(), s.getDateFin(),
                    s.getSalle().getId(), s.getSalle().getNom(),
                    s.getJury().getMembres().stream().map(m -> MembreResponse.de(m, noteVisible)).toList(), moyenneJury, pvValide, pvDisponible,
                    c.getNoteFinale(), c.getAdmis(), c.getMention(), c.getAnneeUniversitaire().getId(), stageEvalue);
        }
    }

    public record RapportFinalResponse(Long id, Long conventionId, String nom, long tailleOctets, LocalDateTime dateDepot) {
    }
}
