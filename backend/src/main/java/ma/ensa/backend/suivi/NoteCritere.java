package ma.ensa.backend.suivi;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class NoteCritere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // RG36 : de 0 à 20
    private int note;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private CritereEvaluation critere;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private EvaluationTuteur evaluation;
}
