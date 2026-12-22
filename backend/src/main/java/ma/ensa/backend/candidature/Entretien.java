package ma.ensa.backend.candidature;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F3.4 : entretien en présentiel (lieu) ou à distance (lien visio). RG21 : date future. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Entretien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime dateHeure;

    private String lieu;

    private String lienVisio;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Candidature candidature;
}
