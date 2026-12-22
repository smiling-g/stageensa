package ma.ensa.backend.favori;

import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.utilisateur.Etudiant;

/**
 * Valeur ajoutée (hors cahier des charges) : une offre mise de côté par un étudiant.
 * Ce n'est pas une candidature : aucune règle RG15 à RG17 ne s'applique.
 * Suppression en cascade : supprimer un compte (RG5) ou une offre sans candidature (RG14) retire aussi ses favoris.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"etudiant_id", "offre_id"}))
@Getter @Setter @NoArgsConstructor
public class OffreFavorite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Etudiant etudiant;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Offre offre;

    @Column(nullable = false)
    private LocalDateTime dateAjout = LocalDateTime.now();

    public OffreFavorite(Etudiant etudiant, Offre offre) {
        this.etudiant = etudiant;
        this.offre = offre;
    }
}
