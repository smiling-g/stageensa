package ma.ensa.backend.convention;

import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** RG29 : une convention SIGNEE ne se modifie que par avenant. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Avenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate dateAvenant = LocalDate.now();

    @Column(nullable = false, columnDefinition = "TEXT")
    private String motif;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String modification;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Convention convention;
}
