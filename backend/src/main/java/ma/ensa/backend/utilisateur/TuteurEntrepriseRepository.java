package ma.ensa.backend.utilisateur;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TuteurEntrepriseRepository extends JpaRepository<TuteurEntreprise, Long> {

    List<TuteurEntreprise> findByEntrepriseIdOrderByNom(Long entrepriseId);
}
