package ma.ensa.backend.offre;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.utilisateur.Entreprise;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Offre de stage ou de PFE (module 2). Les règles RG7 à RG14 sont dans OffreService.
 */
@Entity
@Getter @Setter @NoArgsConstructor
public class Offre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titre;

    @Column(columnDefinition = "TEXT")
    private String description;

    // STRING : on stocke le mot "PFE" dans la base, pas un numéro
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeOffre type;

    // RG8 : fourchette selon le type
    private int dureeMois;

    private LocalDate dateDebut;

    private LocalDate dateFin;

    private String lieu;

    // RG13, RG20
    private int nombrePlaces;

    // RG10, RG11
    private LocalDate dateLimite;

    // RG9 : une offre commence en BROUILLON
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutOffre statut = StatutOffre.BROUILLON;

    @Column(columnDefinition = "TEXT")
    private String motifRefus;

    private LocalDateTime dateCreation = LocalDateTime.now();

    // RG7 : publiée par une seule entreprise
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Entreprise entreprise;

    // RG7 : une ou plusieurs filières
    @ManyToMany
    @JoinTable(name = "offre_filiere")
    private Set<Filiere> filieres = new HashSet<>();

    // F2.1 : compétences demandées
    @ManyToMany
    @JoinTable(name = "offre_competence")
    private Set<Competence> competences = new HashSet<>();

    // RG47, RG48
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AnneeUniversitaire anneeUniversitaire;

    // F2.3 : une décision par filière (voir ValidationFiliere)
    @OneToMany(mappedBy = "offre", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ValidationFiliere> validations = new ArrayList<>();

    // RG11 : visible des étudiants seulement si PUBLIEE et date limite non dépassée
    public boolean estVisible() {
        return statut == StatutOffre.PUBLIEE
                && dateLimite != null
                && !dateLimite.isBefore(LocalDate.now());
    }

    /** Ligne de validation de cette filière (null si l'offre ne s'adresse pas à elle ou n'a pas été soumise). */
    public ValidationFiliere validationPour(Filiere filiere) {
        if (filiere == null) return null;
        return validations.stream().filter(v -> v.getFiliere().getId().equals(filiere.getId())).findFirst().orElse(null);
    }

    /** Visible de cet étudiant : sa filière l'a validée, et elle concerne son année ou une année suivante (RG11, RG16). */
    public boolean estVisiblePour(ma.ensa.backend.utilisateur.Etudiant etudiant) {
        return etudiant.typesVisibles().contains(type) && estVisiblePour(etudiant.getFiliere());
    }

    /** RG11 + F2.3 : visible des étudiants de cette filière seulement si le coordinateur de la filière l'a validée. */
    public boolean estVisiblePour(Filiere filiere) {
        ValidationFiliere v = validationPour(filiere);
        return estVisible() && v != null && v.getStatut() == StatutValidationFiliere.VALIDEE;
    }
}
