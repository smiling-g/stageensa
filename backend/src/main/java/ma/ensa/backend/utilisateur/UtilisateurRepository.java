package ma.ensa.backend.utilisateur;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<Utilisateur> findByRole(Role role);

    /** Le coordinateur de la filière (le plus ancien compte actif d'abord) : son nom figure sur la convention. */
    @org.springframework.data.jpa.repository.Query("select c from Coordinateur c where c.filiere.id = :filiereId and c.actif = true order by c.id")
    List<Coordinateur> coordinateursDeLaFiliere(Long filiereId);

    /** Coordinateur général qui a déposé le cachet de l'école. */
    @org.springframework.data.jpa.repository.Query("select c from Coordinateur c where c.filiere is null and c.cachet is not null and c.actif = true order by c.id")
    List<Coordinateur> coordinateursGenerauxAvecCachet();

    // RG4 : numéro d'étudiant unique
    @org.springframework.data.jpa.repository.Query("select count(e) > 0 from Etudiant e where e.numeroEtudiant = :numero")
    boolean numeroEtudiantExiste(String numero);

    // Compte étudiant correspondant à une ligne de la liste de l'école
    @org.springframework.data.jpa.repository.Query("select e from Etudiant e where e.numeroEtudiant = :numero")
    Optional<ma.ensa.backend.utilisateur.Etudiant> etudiantParNumero(String numero);
}
