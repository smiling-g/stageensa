package ma.ensa.backend.attestation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AttestationRepository extends JpaRepository<Attestation, Long> {

    Optional<Attestation> findByConventionId(Long conventionId);

    Optional<Attestation> findByCode(String code);

    Optional<Attestation> findFirstByEmpreinteOrEmpreinteVierge(String empreinte, String empreinteVierge);

    boolean existsByCode(String code);

    Optional<Attestation> findFirstByNumeroStartingWithOrderByNumeroDesc(String prefixe);

    /** Pour ces conventions : [id de la convention, numéro de l'attestation]. */
    @Query("select a.convention.id, a.numero from Attestation a where a.convention.id in :ids")
    List<Object[]> numerosParConvention(Collection<Long> ids);
}
