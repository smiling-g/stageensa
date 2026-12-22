package ma.ensa.backend.utilisateur;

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

    // RG4, RG16 : année d'étude (1 à Filiere.nombreAnnees)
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

    // RG16 : dernière année de la filière
    public boolean estEnDerniereAnnee() {
        return filiere != null && anneeEtude >= filiere.getNombreAnnees();
    }

    @Override
    public String getNomComplet() {
        return prenom + " " + nom;
    }
}
