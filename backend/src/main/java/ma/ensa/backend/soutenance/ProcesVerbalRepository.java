package ma.ensa.backend.soutenance;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcesVerbalRepository extends JpaRepository<ProcesVerbal, Long> {

    Optional<ProcesVerbal> findBySoutenanceId(Long soutenanceId);

    /** Les PV de plusieurs soutenances en une seule requête. */
    List<ProcesVerbal> findBySoutenanceIdIn(Collection<Long> soutenanceIds);
}
