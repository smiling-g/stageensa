package ma.ensa.backend.referentiel;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CompetenceRepository extends JpaRepository<Competence, Long> {

    Optional<Competence> findByNomIgnoreCase(String nom);

    @Query("""
            select c from Competence c where c.nom in :base or exists (select 1 from Offre o join o.competences x where x = c
            and o.statut in (ma.ensa.backend.offre.StatutOffre.PUBLIEE, ma.ensa.backend.offre.StatutOffre.CLOTUREE))
            order by c.nom""")
    List<Competence> proposees(Collection<String> base);
}
