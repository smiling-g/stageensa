package ma.ensa.backend.referentiel;

import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class AnneeUniversitaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Exemple : "2026-2027"
    @Column(nullable = false, unique = true)
    private String libelle;

    private LocalDate dateDebut;

    private LocalDate dateFin;

    // RG48 : une année clôturée est archivée, en lecture seule
    private boolean cloturee;

    /** RG48 : refuse toute modification des données d'une année clôturée (archivée, lecture seule). */
    public void verifierOuverte() {
        if (cloturee) {
            throw new ma.ensa.backend.commun.BusinessException("L'année universitaire " + libelle
                    + " est clôturée : ses données sont archivées et en lecture seule (RG48)");
        }
    }

    public AnneeUniversitaire(String libelle, LocalDate dateDebut, LocalDate dateFin) {
        this.libelle = libelle;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
    }
}
