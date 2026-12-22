package ma.ensa.backend.referentiel;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Filiere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String nom;

    // RG16 : la dernière année de la filière donne accès aux PFE
    private int nombreAnnees;

    // Département de l'ENSA Khouribga auquel la filière est rattachée
    private String departement;

    public Filiere(String code, String nom, int nombreAnnees) {
        this.code = code;
        this.nom = nom;
        this.nombreAnnees = nombreAnnees;
    }
}
