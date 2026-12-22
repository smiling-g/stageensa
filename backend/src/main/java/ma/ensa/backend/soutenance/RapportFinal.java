package ma.ensa.backend.soutenance;

import java.time.LocalDateTime;

import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.convention.Convention;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F6.1, RG38 : rapport final PDF (20 Mo max), avant la programmation de la soutenance. */
@Entity
@Getter @Setter @NoArgsConstructor
public class RapportFinal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.ALL)
    private Fichier fichier;

    private long tailleOctets;

    private LocalDateTime dateDepot = LocalDateTime.now();

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Convention convention;
}
