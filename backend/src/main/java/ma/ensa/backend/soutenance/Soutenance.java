package ma.ensa.backend.soutenance;

import java.time.LocalDateTime;

import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.referentiel.Salle;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F6.3 : soutenance d'un PFE (RG37). Conflits de salle et de jury : RG40. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Soutenance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime dateHeure;

    // RG40, RG46 : 45 minutes par défaut (paramètre)
    private int dureeMinutes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Salle salle;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Convention convention;

    // Composition : le jury appartient à la soutenance
    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
    private Jury jury;

    public LocalDateTime getDateFin() {
        return dateHeure.plusMinutes(dureeMinutes);
    }
}
