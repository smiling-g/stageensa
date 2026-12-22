package ma.ensa.backend.convention.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** F4.2 : complément de la convention par l'entreprise. RG25 vérifiée à la soumission. */
public record ConventionRequest(
        Long tuteurId,
        LocalDate dateDebut,
        LocalDate dateFin,
        String sujet,
        String missions,
        BigDecimal gratificationMensuelle) {
}
