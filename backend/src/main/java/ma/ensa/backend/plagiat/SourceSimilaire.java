package ma.ensa.backend.plagiat;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Un rapport déjà déposé qui ressemble au rapport analysé. */
@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class SourceSimilaire {

    private Long rapportSourceId;

    private String etudiantSource;

    private String filiereSource;

    private String anneeSource;

    @Column(length = 500)
    private String sujetSource;

    // Part du rapport analysé (en %) que l'on retrouve dans ce rapport
    private double tauxSource;

    private int motsCommuns;
}
