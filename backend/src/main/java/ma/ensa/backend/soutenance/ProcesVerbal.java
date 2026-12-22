package ma.ensa.backend.soutenance;

import java.time.LocalDateTime;

import ma.ensa.backend.commun.Fichier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** RG43 : une fois le PV validé par le coordinateur, les notes sont verrouillées. */
@Entity
@Getter @Setter @NoArgsConstructor
public class ProcesVerbal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDateTime dateValidation;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier pdf;

    private boolean valide;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Soutenance soutenance;
}
