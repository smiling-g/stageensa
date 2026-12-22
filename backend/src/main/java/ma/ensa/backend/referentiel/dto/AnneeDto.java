package ma.ensa.backend.referentiel.dto;

import java.time.LocalDate;

import ma.ensa.backend.referentiel.AnneeUniversitaire;

public record AnneeDto(Long id, String libelle, LocalDate dateDebut, LocalDate dateFin, boolean cloturee) {

    public static AnneeDto de(AnneeUniversitaire a) {
        return new AnneeDto(a.getId(), a.getLibelle(), a.getDateDebut(), a.getDateFin(), a.isCloturee());
    }
}
