package ma.ensa.backend.soutenance;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RapportFinalRepository extends JpaRepository<RapportFinal, Long> {

    Optional<RapportFinal> findByConventionId(Long conventionId);
}
