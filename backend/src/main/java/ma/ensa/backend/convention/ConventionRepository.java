package ma.ensa.backend.convention;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConventionRepository extends JpaRepository<Convention, Long> {

    Optional<Convention> findByCandidatureId(Long candidatureId);

    List<Convention> findByCandidatureEtudiantIdOrderByIdDesc(Long etudiantId);

    List<Convention> findByCandidatureOffreEntrepriseIdOrderByIdDesc(Long entrepriseId);

    List<Convention> findByStatutOrderByIdAsc(StatutConvention statut);

    /** Conventions où ce tuteur est désigné (suppression d'un tuteur). */
    List<Convention> findByTuteurId(Long tuteurId);

    // RG30 : pour calculer le prochain numéro de l'année
    java.util.Optional<Convention> findFirstByNumeroStartingWithOrderByNumeroDesc(String prefixe);
}
