package ma.ensa.backend.soutenance;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RapportFinalRepository extends JpaRepository<RapportFinal, Long> {

    Optional<RapportFinal> findByConventionId(Long conventionId);

    /** Conventions qui ont un rapport final, en une seule requête et sans lire les fichiers. */
    @org.springframework.data.jpa.repository.Query("select r.convention.id from RapportFinal r")
    java.util.Set<Long> conventionsAvecRapport();
}
