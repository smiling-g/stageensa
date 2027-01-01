package ma.ensa.backend.suivi;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AffectationRepository extends JpaRepository<Affectation, Long> {

    Optional<Affectation> findByConventionId(Long conventionId);

    boolean existsByConventionId(Long conventionId);

    boolean existsByConventionIdAndEnseignantId(Long conventionId, Long enseignantId);

    // RG32 : charge d'un enseignant sur une année universitaire
    long countByEnseignantIdAndConventionAnneeUniversitaireIdAndConventionStatutNot(Long enseignantId, Long anneeId,
            ma.ensa.backend.convention.StatutConvention exclu);

    List<Affectation> findByConventionIdIn(java.util.Collection<Long> conventionIds);

    List<Affectation> findByEnseignantIdOrderByIdDesc(Long enseignantId);

    boolean existsByEnseignantId(Long enseignantId);

    java.util.Optional<Affectation> findFirstByConventionId(Long conventionId);

    /** Nombre d'étudiants par enseignant pour une année, en une seule requête : [id de l'enseignant, nombre]. */
    @org.springframework.data.jpa.repository.Query("select a.enseignant.id, count(a) from Affectation a "
            + "where a.convention.anneeUniversitaire.id = :annee "
            + "and a.convention.statut <> ma.ensa.backend.convention.StatutConvention.ANNULEE group by a.enseignant.id")
    java.util.List<Object[]> chargesParEnseignant(@org.springframework.data.repository.query.Param("annee") Long annee);
}
