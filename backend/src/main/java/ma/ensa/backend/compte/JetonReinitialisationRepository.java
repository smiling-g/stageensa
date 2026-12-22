package ma.ensa.backend.compte;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JetonReinitialisationRepository extends JpaRepository<JetonReinitialisation, Long> {

    Optional<JetonReinitialisation> findByEmpreinte(String empreinte);

    List<JetonReinitialisation> findByUtilisateurIdAndUtiliseFalse(Long utilisateurId);
}
