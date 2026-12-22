package ma.ensa.backend.offre;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OffreRepository extends JpaRepository<Offre, Long>, JpaSpecificationExecutor<Offre> {

    List<Offre> findByEntrepriseIdOrderByDateCreationDesc(Long entrepriseId);

    List<Offre> findByStatutOrderByDateCreationAsc(StatutOffre statut);

    boolean existsByEntrepriseId(Long entrepriseId);
}
