package ma.ensa.backend.offre.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.ensa.backend.offre.TypeOffre;

/** F2.1 : données saisies par l'entreprise. Les RG (RG7, RG8, RG10) sont vérifiées dans OffreService. */
public record OffreRequest(
        @NotBlank String titre,
        String description,
        @NotNull TypeOffre type,
        @NotNull @Min(1) Integer dureeMois,
        @NotNull LocalDate dateDebut,
        @NotNull LocalDate dateFin,
        @NotBlank String lieu,
        @NotNull @Min(1) Integer nombrePlaces,
        @NotNull LocalDate dateLimite,
        Set<Long> filiereIds,
        Set<Long> competenceIds,
        List<String> competencesAjoutees) {
}
