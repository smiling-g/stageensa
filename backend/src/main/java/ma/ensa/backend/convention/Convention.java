package ma.ensa.backend.convention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.soutenance.Mention;
import ma.ensa.backend.utilisateur.TuteurEntreprise;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Convention de stage (module 4). Règles RG24 à RG30 dans ConventionService.
 * La note finale est ici car tous les stages en ont une, avec ou sans soutenance (RG37, RG41).
 */
@Entity
@Getter @Setter @NoArgsConstructor
public class Convention {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // RG30 : CONV-ANNEE-NNNN, attribué à la validation
    @Column(unique = true)
    private String numero;

    private LocalDate dateDebut;

    private LocalDate dateFin;

    @Column(columnDefinition = "TEXT")
    private String sujet;

    @Column(columnDefinition = "TEXT")
    private String missions;

    // RG25 : strictement positive si prévue
    private BigDecimal gratificationMensuelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutConvention statut = StatutConvention.BROUILLON;

    @Column(columnDefinition = "TEXT")
    private String motifRefus;

    // RG30 : PDF généré à la validation
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier pdf;

    // Même document sans signature ni cachet, à imprimer pour signer et cacheter à la main
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier pdfVierge;

    // F4.5 : version signée déposée
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier versionSignee;

    // Motif du dernier rejet de la version signée (fichier illisible, signature manquante...), null sinon
    @Column(columnDefinition = "TEXT")
    private String motifRejetSignature;

    private Double noteFinale;

    // Coordinateur qui a validé et jour de la validation : ils figurent sur le PDF, aussi quand l'étudiant signe en ligne
    @ManyToOne(fetch = FetchType.LAZY)
    private ma.ensa.backend.utilisateur.Coordinateur validateur;

    private LocalDate dateValidation;

    private Boolean admis;

    @Enumerated(EnumType.STRING)
    private Mention mention;

    // RG28 : pour ne pas alerter deux fois
    private boolean alerteEnvoyee;

    // RG24 : une convention par candidature confirmée, et inversement
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Candidature candidature;

    // RG31 : tuteur désigné par l'entreprise (0..1 tant que la convention n'est pas complétée)
    @ManyToOne(fetch = FetchType.LAZY)
    private TuteurEntreprise tuteur;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AnneeUniversitaire anneeUniversitaire;

    // RG29 : modifications après signature
    @OneToMany(mappedBy = "convention", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dateAvenant")
    private List<Avenant> avenants = new ArrayList<>();

    /** L'étudiant a déposé la version signée : le coordinateur doit l'ouvrir avant que la convention soit SIGNEE. */
    public boolean signatureAVerifier() {
        return statut == StatutConvention.VALIDEE && versionSignee != null;
    }
}
