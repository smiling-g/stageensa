package ma.ensa.backend.referentiel;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnneeUniversitaireRepository extends JpaRepository<AnneeUniversitaire, Long> {

    // Année en cours = la plus récente non clôturée
    Optional<AnneeUniversitaire> findFirstByClotureeFalseOrderByDateDebutDesc();

    /** Une année va de son premier jour jusqu'au début de l'année suivante (sans trou pendant les vacances). */
    record Periode(java.time.LocalDateTime debut, java.time.LocalDateTime fin) {
    }

    default Periode periode(Long anneeId) {
        var annees = findAll().stream().sorted(java.util.Comparator.comparing(AnneeUniversitaire::getDateDebut)).toList();
        for (int i = 0; i < annees.size(); i++) {
            if (!annees.get(i).getId().equals(anneeId)) continue;
            return new Periode(annees.get(i).getDateDebut().atStartOfDay(), i + 1 < annees.size()
                    ? annees.get(i + 1).getDateDebut().atStartOfDay() : java.time.LocalDate.of(9999, 1, 1).atStartOfDay());
        }
        throw new ma.ensa.backend.commun.ResourceNotFoundException("Année " + anneeId + " introuvable");
    }
}
