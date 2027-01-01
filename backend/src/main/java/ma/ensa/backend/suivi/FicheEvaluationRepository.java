package ma.ensa.backend.suivi;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FicheEvaluationRepository extends JpaRepository<FicheEvaluation, Long> {

    Optional<FicheEvaluation> findByConventionId(Long conventionId);

    Optional<FicheEvaluation> findByCode(String code);

    Optional<FicheEvaluation> findFirstByEmpreinteOrEmpreinteVierge(String empreinte, String empreinteVierge);

    boolean existsByCode(String code);
}
