package ma.ensa.backend.transversal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JournalActionRepository extends JpaRepository<JournalAction, Long> {

    List<JournalAction> findTop300ByOrderByDateHeureDesc();

    List<JournalAction> findTop300ByDateHeureGreaterThanEqualAndDateHeureLessThanOrderByDateHeureDesc(java.time.LocalDateTime debut,
            java.time.LocalDateTime fin);

    List<JournalAction> findTop6ByDateHeureGreaterThanEqualAndDateHeureLessThanOrderByDateHeureDesc(java.time.LocalDateTime debut,
            java.time.LocalDateTime fin);
}
