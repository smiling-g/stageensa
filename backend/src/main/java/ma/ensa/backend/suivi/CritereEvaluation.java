package ma.ensa.backend.suivi;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Grille de critères de l'évaluation du tuteur (F5.4). */
@Entity
@Getter @Setter @NoArgsConstructor
public class CritereEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String libelle;

    public CritereEvaluation(String libelle) {
        this.libelle = libelle;
    }
}
