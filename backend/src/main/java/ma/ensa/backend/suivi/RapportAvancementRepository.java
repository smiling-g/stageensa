package ma.ensa.backend.suivi;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RapportAvancementRepository extends JpaRepository<RapportAvancement, Long> {

    List<RapportAvancement> findByConventionIdOrderByDateDepotDesc(Long conventionId);
}
