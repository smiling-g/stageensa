package ma.ensa.backend.referentiel;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnneeUniversitaireRepository extends JpaRepository<AnneeUniversitaire, Long> {

    // Année en cours = la plus récente non clôturée
    Optional<AnneeUniversitaire> findFirstByClotureeFalseOrderByDateDebutDesc();
}
