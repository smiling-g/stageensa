package ma.ensa.backend.soutenance;

import ma.ensa.backend.utilisateur.Enseignant;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class MembreJury {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoleJury role;

    // F6.5 : note sur 20 saisie par ce membre (vide tant qu'elle n'est pas saisie)
    private Double note;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Enseignant enseignant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Jury jury;
}
