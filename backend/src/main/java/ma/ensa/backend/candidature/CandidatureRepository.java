package ma.ensa.backend.candidature;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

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
    long countByOffreIdAndStatutAndDateConfirmationIsNotNull(Long offreId, StatutCandidature statut);

    List<Candidature> findByEtudiantIdOrderByDateCandidatureDesc(Long etudiantId);

    List<Candidature> findByOffreIdOrderByDateCandidatureAsc(Long offreId);

    // Toutes les candidatures reçues par une entreprise (page Candidatures, avec ses filtres)
    List<Candidature> findByOffreEntrepriseIdOrderByDateCandidatureDesc(Long entrepriseId);

    // RG22 renforcée : les autres candidatures encore ouvertes de l'étudiant pour la même année universitaire
    List<Candidature> findByEtudiantIdAndStatutInAndOffreAnneeUniversitaireId(Long etudiantId,
            Collection<StatutCandidature> statuts, Long anneeId);

    // RG22 : acceptations dont le délai de confirmation est dépassé
    List<Candidature> findByStatutAndDateConfirmationIsNullAndDateAcceptationBefore(StatutCandidature statut, LocalDateTime limite);

    // RG23 renforcée : un seul stage par année universitaire, tous types confondus (une convention annulée ne compte pas)
    @Query("""
            select count(c) > 0 from Convention c
            where c.candidature.etudiant.id = :etudiantId and c.anneeUniversitaire.id = :anneeId
              and c.statut <> ma.ensa.backend.convention.StatutConvention.ANNULEE
            """)
    boolean aDejaUnStage(Long etudiantId, Long anneeId);

    // RG5 : un compte lié à des candidatures ne se supprime pas
    boolean existsByEtudiantId(Long etudiantId);
}
