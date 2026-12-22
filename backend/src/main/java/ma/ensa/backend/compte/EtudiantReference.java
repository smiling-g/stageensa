package ma.ensa.backend.compte;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.Filiere;

/**
 * F1.1 : liste des étudiants de l'école, importée par le coordinateur (CSV).
 * Un étudiant ne peut s'inscrire que si son numéro et son e-mail y figurent ;
 * sa filière et son année d'étude viennent de cette liste (RG4).
 */
@Entity
@Getter @Setter @NoArgsConstructor
public class EtudiantReference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String numeroEtudiant;

    @Column(nullable = false)
    private String nom;

    @Column(nullable = false)
    private String prenom;

    @Column(nullable = false)
    private String email;

    private int anneeEtude;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Filiere filiere;

    @ManyToOne(fetch = FetchType.LAZY)
    private AnneeUniversitaire anneeUniversitaire;
}
