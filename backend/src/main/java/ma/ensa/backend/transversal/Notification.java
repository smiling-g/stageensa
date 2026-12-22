package ma.ensa.backend.transversal;

import java.time.LocalDateTime;

import ma.ensa.backend.utilisateur.Utilisateur;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F7.1, RG44 : notification dans l'application. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    // Exemple : OFFRE_VALIDEE, ENTRETIEN_PLANIFIE
    private String type;

    private LocalDateTime dateCreation = LocalDateTime.now();

    private boolean lue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Utilisateur destinataire;
}
