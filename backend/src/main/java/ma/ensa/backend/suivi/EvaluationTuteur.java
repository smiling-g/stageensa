package ma.ensa.backend.suivi;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ma.ensa.backend.convention.Convention;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F5.4, RG36 : une seule par stage, après la date de fin, critères notés de 0 à 20. */
@Entity
@Getter @Setter @NoArgsConstructor
public class EvaluationTuteur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate dateEvaluation = LocalDate.now();

    @Column(columnDefinition = "TEXT")
    private String appreciation;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Convention convention;

    @OneToMany(mappedBy = "evaluation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<NoteCritere> notes = new ArrayList<>();

    public double calculerMoyenne() {
        return notes.stream().mapToInt(NoteCritere::getNote).average().orElse(0);
    }
}
