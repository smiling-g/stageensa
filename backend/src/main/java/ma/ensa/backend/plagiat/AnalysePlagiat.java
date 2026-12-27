package ma.ensa.backend.plagiat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.soutenance.RapportFinal;

/**
 * Ajout hors cahier des charges : analyse anti-plagiat d'un rapport final.
 * Garde aussi le texte extrait du PDF, pour comparer les rapports suivants sans relire chaque PDF.
 */
@Entity
@Getter @Setter @NoArgsConstructor
public class AnalysePlagiat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private RapportFinal rapport;

    @Column(columnDefinition = "TEXT")
    private String texte;

    // Date de dépôt du rapport dont on a extrait le texte : s'il est redéposé, on relit le nouveau PDF
    private LocalDateTime versionRapport;

    private int nombreMots;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutAnalyse statut = StatutAnalyse.EN_ATTENTE;

    // Part du rapport (en %) que l'on retrouve dans d'autres rapports
    private double taux;

    private int rapportsCompares;

    private LocalDateTime dateAnalyse;

    @ElementCollection
    @CollectionTable(name = "analyse_plagiat_source", joinColumns = @JoinColumn(name = "analyse_id"))
    @OrderColumn(name = "rang")
    private List<SourceSimilaire> sources = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "analyse_plagiat_passage", joinColumns = @JoinColumn(name = "analyse_id"))
    @OrderColumn(name = "rang")
    private List<PassageSimilaire> passages = new ArrayList<>();
}
