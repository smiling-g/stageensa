package ma.ensa.backend.offre.dto;

import java.time.LocalDate;
import java.util.List;

import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.referentiel.dto.CompetenceDto;
import ma.ensa.backend.referentiel.dto.FiliereDto;

public record OffreResponse(
        Long id,
        String titre,
        String description,
        TypeOffre type,
        int dureeMois,
        LocalDate dateDebut,
        LocalDate dateFin,
        String lieu,
        int nombrePlaces,
        LocalDate dateLimite,
        StatutOffre statut,
        String motifRefus,
        boolean visible,
        EntrepriseResume entreprise,
        List<FiliereDto> filieres,
        List<CompetenceDto> competences,
        String anneeUniversitaire,
        List<ValidationResume> validations) {

    /** F2.3 : décision du coordinateur de chaque filière. */
    public record ValidationResume(String filiere, String statut, String motif, String coordinateur) {
    }

    public record EntrepriseResume(Long id, String raisonSociale, String secteur, String ville) {
    }

    public static OffreResponse de(Offre o) {
        var e = o.getEntreprise();
        return new OffreResponse(o.getId(), o.getTitre(), o.getDescription(), o.getType(), o.getDureeMois(),
                o.getDateDebut(), o.getDateFin(), o.getLieu(), o.getNombrePlaces(), o.getDateLimite(),
                o.getStatut(), o.getMotifRefus(), o.estVisible(),
                new EntrepriseResume(e.getId(), e.getRaisonSociale(), e.getSecteur(), e.getVille()),
                o.getFilieres().stream().map(FiliereDto::de).toList(),
                o.getCompetences().stream().map(CompetenceDto::de).toList(),
                o.getAnneeUniversitaire().getLibelle(),
                o.getValidations().stream().map(v -> new ValidationResume(v.getFiliere().getCode(), v.getStatut().name(),
                        v.getMotif(), v.getCoordinateur() == null ? null : v.getCoordinateur().getNomComplet())).toList());
    }
}
