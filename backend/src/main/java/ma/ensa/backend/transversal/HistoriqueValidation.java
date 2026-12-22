package ma.ensa.backend.transversal;

import java.time.LocalDateTime;

import ma.ensa.backend.utilisateur.Utilisateur;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** RG45 : toute validation ou tout refus est historisé (qui, quand, motif). F7.5 : journal. */
@Entity
@Getter @Setter @NoArgsConstructor
public class HistoriqueValidation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Exemple : "OFFRE", "CONVENTION", "COMPTE_ENTREPRISE"
    @Column(nullable = false)
    private String typeEntite;

    private Long idEntite;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Decision decision;

    @Column(columnDefinition = "TEXT")
    private String motif;

    private LocalDateTime dateHeure = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    private Utilisateur auteur;
}
