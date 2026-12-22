package ma.ensa.backend.referentiel;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FiliereRepository extends JpaRepository<Filiere, Long> {

    Optional<Filiere> findByCode(String code);
}
