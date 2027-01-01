package ma.ensa.backend.candidature;

import ma.ensa.backend.commun.Fichier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class PieceJointe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypePiece type;

    private String nomFichier;

    // PERSIST seulement : le CV du profil peut être réutilisé, il ne doit pas être supprimé avec la pièce
    @ManyToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.PERSIST)
    private Fichier fichier;

    /** Taille lue seule : afficher une liste ne doit pas télécharger chaque CV en entier. */
    @org.hibernate.annotations.Formula("(select f.taille from fichier f where f.id = fichier_id)")
    private Long tailleFichier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Candidature candidature;
}
