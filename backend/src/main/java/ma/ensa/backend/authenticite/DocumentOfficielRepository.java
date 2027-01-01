package ma.ensa.backend.authenticite;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentOfficielRepository extends JpaRepository<DocumentOfficiel, Long> {

    Optional<DocumentOfficiel> findByCode(String code);

    boolean existsByCode(String code);

    // Le plus récent d'abord : en cas de doublon, on montre l'état le plus à jour
    List<DocumentOfficiel> findByEmpreinteOrEmpreinteViergeOrderByDateEmissionDesc(String empreinte, String empreinteVierge);

    boolean existsByEmpreinte(String empreinte);

    List<DocumentOfficiel> findByConventionIdAndTypeAndRemplaceFalse(Long conventionId, TypeDocument type);
}
