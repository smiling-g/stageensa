package ma.ensa.backend.favori;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OffreFavoriteRepository extends JpaRepository<OffreFavorite, Long> {

    List<OffreFavorite> findByEtudiantIdOrderByDateAjoutDesc(Long etudiantId);

    Optional<OffreFavorite> findByEtudiantIdAndOffreId(Long etudiantId, Long offreId);
}
