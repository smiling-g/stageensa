package ma.ensa.backend.offre.dto;

import jakarta.validation.constraints.NotBlank;

/** Motif obligatoire d'un refus (RG9, RG19, RG26). */
public record MotifRequest(@NotBlank(message = "le motif est obligatoire") String motif) {
}
