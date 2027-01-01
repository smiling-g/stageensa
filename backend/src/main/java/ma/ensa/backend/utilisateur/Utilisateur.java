package ma.ensa.backend.utilisateur;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import ma.ensa.backend.commun.Fichier;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Compte de la plateforme. Héritage JOINED : une table "utilisateur" commune
 * et une table par sous-classe (etudiant, entreprise, enseignant, coordinateur).
 * RG1 : e-mail unique, mot de passe haché (BCrypt). RG2 : un seul rôle par compte.
 */
@Entity
@Inheritance(strategy = InheritanceType.JOINED)
@Getter @Setter @NoArgsConstructor
public abstract class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    // Vide tant qu'un étudiant importé par l'école n'a pas créé son compte
    private String motDePasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    // RG5 : un compte désactivé ne peut plus se connecter
    private boolean actif = true;

    private LocalDateTime dateCreation = LocalDateTime.now();

    // Images placées sur les PDF que cette personne signe (entreprise, enseignant, coordinateur) ; facultatives
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier signature;

    // Cachet de l'entreprise, ou de l'école pour un coordinateur
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier cachet;

    protected Utilisateur(String email, Role role) {
        this.email = email;
        this.role = role;
    }

    /** Nom affiché (notifications, PDF, écrans). */
    public abstract String getNomComplet();
}
