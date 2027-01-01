package ma.ensa.backend.compte;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EtudiantReferenceRepository extends JpaRepository<EtudiantReference, Long> {

    Optional<EtudiantReference> findByNumeroEtudiant(String numeroEtudiant);

    List<EtudiantReference> findByEmailIgnoreCase(String email);

    List<EtudiantReference> findAllByOrderByNomAscPrenomAsc();
}
