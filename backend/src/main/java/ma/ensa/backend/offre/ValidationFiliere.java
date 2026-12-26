package ma.ensa.backend.offre;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.utilisateur.Coordinateur;

/**
 * F2.3 : validation d'une offre filière par filière. Une offre destinée à IID et GI a deux lignes :
 * le coordinateur GI décide pour les étudiants GI, le coordinateur IID pour les étudiants IID.
 * Un étudiant ne voit l'offre que si la ligne de sa filière est VALIDEE.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"offre_id", "filiere_id"}))
@Getter @Setter @NoArgsConstructor
public class ValidationFiliere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Offre offre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Filiere filiere;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutValidationFiliere statut = StatutValidationFiliere.EN_ATTENTE;

    // Coordinateur de la filière qui a décidé (null tant que la ligne est en attente)
    @ManyToOne(fetch = FetchType.LAZY)
    private Coordinateur coordinateur;

    private LocalDateTime dateDecision;

    @Column(columnDefinition = "TEXT")
    private String motif;

    public ValidationFiliere(Offre offre, Filiere filiere, StatutValidationFiliere statut) {
        this.offre = offre;
        this.filiere = filiere;
        this.statut = statut;
    }

    public void decider(Coordinateur coordinateur, StatutValidationFiliere decision, String motif) {
        this.coordinateur = coordinateur;
        this.statut = decision;
        this.motif = motif;
        this.dateDecision = LocalDateTime.now();
    }
}
