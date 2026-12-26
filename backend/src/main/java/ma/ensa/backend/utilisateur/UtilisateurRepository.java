package ma.ensa.backend.utilisateur;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<Utilisateur> findByRole(Role role);

    // RG4 : numéro d'étudiant unique
    @org.springframework.data.jpa.repository.Query("select count(e) > 0 from Etudiant e where e.numeroEtudiant = :numero")
    boolean numeroEtudiantExiste(String numero);

    // Compte étudiant correspondant à une ligne de la liste de l'école
    @org.springframework.data.jpa.repository.Query("select e from Etudiant e where e.numeroEtudiant = :numero")
    Optional<ma.ensa.backend.utilisateur.Etudiant> etudiantParNumero(String numero);
}
