package ma.ensa.backend.plagiat;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Passage du rapport analysé que l'on retrouve dans un autre rapport. */
@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class PassageSimilaire {

    @Column(length = 1200)
    private String extrait;

    private int pageRapport;

    private String etudiantSource;

    private String anneeSource;

    private int pageSource;

    private int motsPassage;
}
