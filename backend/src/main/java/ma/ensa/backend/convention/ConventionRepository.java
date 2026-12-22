package ma.ensa.backend.convention;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConventionRepository extends JpaRepository<Convention, Long> {

    Optional<Convention> findByCandidatureId(Long candidatureId);

    List<Convention> findByCandidatureEtudiantIdOrderByIdDesc(Long etudiantId);

    List<Convention> findByCandidatureOffreEntrepriseIdOrderByIdDesc(Long entrepriseId);

    List<Convention> findByStatutOrderByIdAsc(StatutConvention statut);

    // RG30 : pour calculer le prochain numéro de l'année
    long countByNumeroStartingWith(String prefixe);
}
