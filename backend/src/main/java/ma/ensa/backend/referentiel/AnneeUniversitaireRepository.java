package ma.ensa.backend.referentiel;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnneeUniversitaireRepository extends JpaRepository<AnneeUniversitaire, Long> {

    List<AnneeUniversitaire> findByClotureeFalseOrderByDateDebutAsc();

    /**
     * Année en cours : la plus récente non clôturée déjà commencée. Une année ouverte à l'avance ne prend la suite qu'à son
     * premier jour, ou dès que la précédente est clôturée.
     */
    default Optional<AnneeUniversitaire> enCours() {
        var ouvertes = findByClotureeFalseOrderByDateDebutAsc();
        var aujourdhui = java.time.LocalDate.now();
        return ouvertes.stream().filter(a -> !a.getDateDebut().isAfter(aujourdhui)).reduce((a, b) -> b)
                .or(() -> ouvertes.stream().findFirst());
    }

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
