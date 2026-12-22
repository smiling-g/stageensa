package ma.ensa.backend.compte;

import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * Mot de passe oublié : jeton à usage unique et de courte durée.
 * Seule l'empreinte SHA-256 du jeton est stockée (comme un mot de passe, RG1) : une fuite de la base ne permet pas de l'utiliser.
 */
@Entity
@Getter @Setter @NoArgsConstructor
public class JetonReinitialisation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur utilisateur;

    @Column(nullable = false, unique = true, length = 64)
    private String empreinte;

    @Column(nullable = false)
    private LocalDateTime expiration;

    private boolean utilise;

    @Column(nullable = false)
    private LocalDateTime dateCreation = LocalDateTime.now();

    public boolean estValide() {
        return !utilise && LocalDateTime.now().isBefore(expiration);
    }
}
