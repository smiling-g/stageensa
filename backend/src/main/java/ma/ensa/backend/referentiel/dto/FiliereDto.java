package ma.ensa.backend.referentiel.dto;

import ma.ensa.backend.referentiel.Filiere;

public record FiliereDto(Long id, String code, String nom, int nombreAnnees) {

    public static FiliereDto de(Filiere f) {
        return new FiliereDto(f.getId(), f.getCode(), f.getNom(), f.getNombreAnnees());
    }
}
