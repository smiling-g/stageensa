package ma.ensa.backend.convention.dto;

import jakarta.validation.constraints.NotBlank;

/** RG29 : modification d'une convention signée. */
public record AvenantRequest(@NotBlank String motif, @NotBlank String modification) {
}
