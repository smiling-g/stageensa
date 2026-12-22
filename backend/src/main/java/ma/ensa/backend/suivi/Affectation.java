package ma.ensa.backend.suivi;

import java.time.LocalDate;

import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.utilisateur.Enseignant;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** F5.1, RG31, RG32 : un encadrant par stage, 8 étudiants max par enseignant et par année. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Affectation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate dateAffectation = LocalDate.now();

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Convention convention;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Enseignant enseignant;
}
