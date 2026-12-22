package ma.ensa.backend.soutenance;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SoutenanceRepository extends JpaRepository<Soutenance, Long> {

    Optional<Soutenance> findByConventionId(Long conventionId);

    // RG40 : soutenances proches dans le temps, pour vérifier les chevauchements
    List<Soutenance> findByDateHeureBetween(LocalDateTime debut, LocalDateTime fin);

    List<Soutenance> findAllByOrderByDateHeureAsc();

    @Query("select s from Soutenance s join s.jury.membres m where m.enseignant.id = :enseignantId order by s.dateHeure")
    List<Soutenance> findParMembreJury(Long enseignantId);

    @Query("select count(s) > 0 from Soutenance s join s.jury.membres m where s.convention.id = :conventionId and m.enseignant.id = :enseignantId")
    boolean estMembreDuJury(Long conventionId, Long enseignantId);

    @Query("select count(m) > 0 from MembreJury m where m.enseignant.id = :enseignantId")
    boolean estDansUnJury(Long enseignantId);
}
