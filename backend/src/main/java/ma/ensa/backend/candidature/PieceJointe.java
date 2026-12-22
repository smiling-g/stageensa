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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Candidature candidature;
}
