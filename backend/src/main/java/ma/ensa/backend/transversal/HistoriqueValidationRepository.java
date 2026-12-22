package ma.ensa.backend.transversal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriqueValidationRepository extends JpaRepository<HistoriqueValidation, Long> {

    List<HistoriqueValidation> findByTypeEntiteAndIdEntiteOrderByDateHeureDesc(String typeEntite, Long idEntite);

    boolean existsByAuteurId(Long auteurId);

    java.util.List<HistoriqueValidation> findAllByOrderByDateHeureDesc();
}
