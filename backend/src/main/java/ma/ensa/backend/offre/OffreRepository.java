package ma.ensa.backend.offre;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OffreRepository extends JpaRepository<Offre, Long>, JpaSpecificationExecutor<Offre> {

    List<Offre> findByEntrepriseIdOrderByDateCreationDesc(Long entrepriseId);

    List<Offre> findByStatutOrderByDateCreationAsc(StatutOffre statut);

    @org.springframework.data.jpa.repository.Query("""
            select o from Offre o where o.statut <> ma.ensa.backend.offre.StatutOffre.BROUILLON
            and (:filiereId = -1 or exists (select 1 from Offre o2 join o2.filieres f where o2 = o and f.id = :filiereId))
            order by o.dateCreation desc""")
    List<Offre> deposees(Long filiereId);

    boolean existsByEntrepriseId(Long entrepriseId);
}
