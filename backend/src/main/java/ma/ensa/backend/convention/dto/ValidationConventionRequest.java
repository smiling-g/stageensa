package ma.ensa.backend.convention.dto;

import jakarta.validation.constraints.NotNull;

/** Le coordinateur choisit l'encadrant pédagogique au moment de valider : son nom figure sur le PDF. */
public record ValidationConventionRequest(@NotNull(message = "Choisissez l'encadrant pédagogique du stage") Long enseignantId) {
}
