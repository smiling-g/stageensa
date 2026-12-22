package ma.ensa.backend.soutenance;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** RG39 : exactement trois enseignants distincts, dont l'encadrant. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Jury {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate dateConstitution = LocalDate.now();

    @OneToMany(mappedBy = "jury", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MembreJury> membres = new ArrayList<>();
}
