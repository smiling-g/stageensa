package ma.ensa.backend.candidature;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import ma.ensa.backend.offre.TypeOffre;

public interface CandidatureRepository extends JpaRepository<Candidature, Long> {

    // RG14
    boolean existsByOffreId(Long offreId);

    // RG15
    boolean existsByEtudiantIdAndOffreId(Long etudiantId, Long offreId);

    // RG17
    long countByEtudiantIdAndStatutIn(Long etudiantId, Collection<StatutCandidature> statuts);

    // RG20 : acceptations (confirmées ou non) sur une offre
    long countByOffreIdAndStatut(Long offreId, StatutCandidature statut);

    // RG13 : candidatures confirmées sur une offre
    long countByOffreIdAndDateConfirmationIsNotNull(Long offreId);

    List<Candidature> findByEtudiantIdOrderByDateCandidatureDesc(Long etudiantId);

    List<Candidature> findByOffreIdOrderByDateCandidatureAsc(Long offreId);

    // RG22 : autres acceptations non confirmées de l'étudiant
    List<Candidature> findByEtudiantIdAndStatutAndDateConfirmationIsNull(Long etudiantId, StatutCandidature statut);

    // RG22 : acceptations dont le délai de confirmation est dépassé
    List<Candidature> findByStatutAndDateConfirmationIsNullAndDateAcceptationBefore(StatutCandidature statut, LocalDateTime limite);

    // RG23 : un stage confirmé par type et par année universitaire
    @Query("""
            select count(c) > 0 from Candidature c
            where c.etudiant.id = :etudiantId and c.dateConfirmation is not null
              and c.offre.type = :type and c.offre.anneeUniversitaire.id = :anneeId
            """)
    boolean existeConfirmee(Long etudiantId, TypeOffre type, Long anneeId);

    // RG5 : un compte lié à des candidatures ne se supprime pas
    boolean existsByEtudiantId(Long etudiantId);
}
