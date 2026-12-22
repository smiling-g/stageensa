package ma.ensa.backend.soutenance;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcesVerbalRepository extends JpaRepository<ProcesVerbal, Long> {

    Optional<ProcesVerbal> findBySoutenanceId(Long soutenanceId);
}
