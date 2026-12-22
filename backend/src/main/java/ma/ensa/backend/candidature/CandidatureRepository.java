package ma.ensa.backend.candidature;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CandidatureRepository extends JpaRepository<Candidature, Long> {

    // RG14 : une offre ayant reçu une candidature ne peut pas être supprimée
    boolean existsByOffreId(Long offreId);
}
