package ma.ensa.backend.candidature.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;

/** F3.4 : date + lieu ou lien visio (au moins l'un des deux, vérifié dans le service). */
public record EntretienRequest(@NotNull LocalDateTime dateHeure, String lieu, String lienVisio) {
}
