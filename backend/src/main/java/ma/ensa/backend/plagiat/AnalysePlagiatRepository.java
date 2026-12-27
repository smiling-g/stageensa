package ma.ensa.backend.plagiat;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysePlagiatRepository extends JpaRepository<AnalysePlagiat, Long> {

    Optional<AnalysePlagiat> findByRapportId(Long rapportId);
}
