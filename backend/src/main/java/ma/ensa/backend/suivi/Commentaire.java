package ma.ensa.backend.suivi;

import java.time.LocalDateTime;

import ma.ensa.backend.utilisateur.Utilisateur;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F5.3, RG35 : horodaté, jamais supprimé. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Commentaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dateHeure = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Utilisateur auteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private RapportAvancement rapport;
}
