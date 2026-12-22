package ma.ensa.backend.referentiel.dto;

import ma.ensa.backend.referentiel.Filiere;

public record FiliereDto(Long id, String code, String nom, int nombreAnnees, String departement) {

    public static FiliereDto de(Filiere f) {
        return new FiliereDto(f.getId(), f.getCode(), f.getNom(), f.getNombreAnnees(), f.getDepartement());
    }
}
