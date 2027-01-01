package ma.ensa.backend.utilisateur;

import ma.ensa.backend.offre.TypeOffre;
import java.util.HashSet;
import java.util.Set;

import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.referentiel.Filiere;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Etudiant extends Utilisateur {

    // RG4 : numéro d'étudiant unique
    @Column(nullable = false, unique = true)
    private String numeroEtudiant;

    private String nom;

    private String prenom;

    // RG4, RG16 : année d'étude comptée depuis le bac (3 à 5) ; on affiche toujours l'année du cycle ingénieur (1 à 3)
    private int anneeEtude;

    private String liensProfessionnels;

    // F1.5 : CV déposé dans le profil
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.PERSIST)
    private Fichier cv;

    // RG4 : rattaché à une filière et à une année
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Filiere filiere;

    @ManyToOne(fetch = FetchType.LAZY)
    private AnneeUniversitaire anneeUniversitaire;

    @ManyToMany
    @JoinTable(name = "etudiant_competence")
    private Set<Competence> competences = new HashSet<>();

    public Etudiant(String email, String numeroEtudiant, String nom, String prenom, int anneeEtude, Filiere filiere) {
        super(email, Role.ETUDIANT);
        this.numeroEtudiant = numeroEtudiant;
        this.nom = nom;
        this.prenom = prenom;
        this.anneeEtude = anneeEtude;
        this.filiere = filiere;
    }

    /** « troisième année du cycle ingénieur ». */
    public String getLibelleAnnee() {
        return filiere.libelleAnnee(anneeEtude);
    }

    // RG16 : dernière année de la filière
    public boolean estEnDerniereAnnee() {
        return filiere != null && anneeEtude >= filiere.getNombreAnnees();
    }

    /** Le type de stage de son année : initiation (première année du cycle ingénieur), été (deuxième), PFE (troisième). */
    public TypeOffre typeDeStage() {
        int reste = filiere == null ? 2 : Math.max(0, Math.min(2, filiere.getNombreAnnees() - anneeEtude));
        return java.util.Arrays.stream(TypeOffre.values()).filter(t -> t.getAnneesAvantLaFin() == reste).findFirst().orElseThrow();
    }

    /** RG16 renforcée : il voit les offres de son année et des années suivantes, jamais celles des années passées. */
    public java.util.List<TypeOffre> typesVisibles() {
        int reste = typeDeStage().getAnneesAvantLaFin();
        return java.util.Arrays.stream(TypeOffre.values()).filter(t -> t.getAnneesAvantLaFin() <= reste).toList();
    }

    @Override
    public String getNomComplet() {
        return prenom + " " + nom;
    }
}
