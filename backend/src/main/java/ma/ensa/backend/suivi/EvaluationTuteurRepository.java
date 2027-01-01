package ma.ensa.backend.suivi;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvaluationTuteurRepository extends JpaRepository<EvaluationTuteur, Long> {

    Optional<EvaluationTuteur> findByConventionId(Long conventionId);

    /** Parmi ces conventions, celles que le tuteur a déjà évaluées. */
    @Query("select e.convention.id from EvaluationTuteur e where e.convention.id in :ids")
    List<Long> conventionsEvaluees(Collection<Long> ids);
}
