package ma.ensa.backend.suivi;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationTuteurRepository extends JpaRepository<EvaluationTuteur, Long> {

    Optional<EvaluationTuteur> findByConventionId(Long conventionId);
}
