package ma.ensa.backend.candidature;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.utilisateur.Etudiant;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Candidature d'un étudiant à une offre (module 3). Règles RG15 à RG23 dans CandidatureService.
 * Pas de statut CONFIRMEE (RG18) : une candidature confirmée reste ACCEPTEE avec dateConfirmation.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"etudiant_id", "offre_id"})) // RG15
@Getter @Setter @NoArgsConstructor
public class Candidature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime dateCandidature = LocalDateTime.now();

    @Column(columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutCandidature statut = StatutCandidature.SOUMISE;

    // RG19 : motif obligatoire et visible de l'étudiant
    @Column(columnDefinition = "TEXT")
    private String motifRefus;

    // RG22 : point de départ du délai de confirmation
    private LocalDateTime dateAcceptation;

    private LocalDateTime dateConfirmation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Etudiant etudiant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Offre offre;

    // Composition : CV et lettre de motivation (F3.1)
    @OneToMany(mappedBy = "candidature", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PieceJointe> pieces = new ArrayList<>();

    @OneToMany(mappedBy = "candidature", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dateHeure")
    private List<Entretien> entretiens = new ArrayList<>();

    /** Une candidature dont le stage a été annulé ensuite devient ANNULEE : elle n'est plus confirmée. */
    public boolean estConfirmee() {
        return dateConfirmation != null && statut == StatutCandidature.ACCEPTEE;
    }
}
