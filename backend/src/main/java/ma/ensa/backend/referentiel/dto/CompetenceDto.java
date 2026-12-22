package ma.ensa.backend.referentiel.dto;

import ma.ensa.backend.referentiel.Competence;

public record CompetenceDto(Long id, String nom) {

    public static CompetenceDto de(Competence c) {
        return new CompetenceDto(c.getId(), c.getNom());
    }
}
