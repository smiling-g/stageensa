package ma.ensa.backend.suivi;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.convention.Convention;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F5.2, RG33, RG34 : rapport d'avancement périodique. */
@Entity
@Getter @Setter @NoArgsConstructor
public class RapportAvancement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String titre;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier fichier;

    private LocalDateTime dateDepot = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Convention convention;

    @OneToMany(mappedBy = "rapport", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dateHeure")
    private List<Commentaire> commentaires = new ArrayList<>();
}
