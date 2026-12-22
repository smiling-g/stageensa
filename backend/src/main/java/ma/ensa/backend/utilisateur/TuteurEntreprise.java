package ma.ensa.backend.utilisateur;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Tuteur désigné par l'entreprise (pas un compte de connexion). */
@Entity
@Getter @Setter @NoArgsConstructor
public class TuteurEntreprise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    private String prenom;

    private String email;

    private String telephone;

    private String fonction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Entreprise entreprise;

    public String getNomComplet() {
        return prenom + " " + nom;
    }
}
