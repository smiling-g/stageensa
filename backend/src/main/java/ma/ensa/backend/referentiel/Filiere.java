package ma.ensa.backend.referentiel;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Filiere {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String nom;

    // RG16 : la dernière année de la filière donne accès aux PFE
    private int nombreAnnees;

    // Département de l'ENSA Khouribga auquel la filière est rattachée
    private String departement;

    /** Le cycle ingénieur dure 3 ans, après les années préparatoires. */
    public static final int ANNEES_CYCLE = 3;

    private static final String[] RANGS = {"première", "deuxième", "troisième"};

    /** L'année enregistrée compte depuis le bac (3 à 5) ; partout, on affiche et on saisit l'année du cycle ingénieur (1 à 3). */
    public int anneeDuCycle(int anneeEtude) {
        return Math.max(1, Math.min(ANNEES_CYCLE, anneeEtude - anneesPreparatoires()));
    }

    /** Inverse : année enregistrée qui correspond à une année du cycle (1 à 3). */
    public int anneeEtude(int anneeDuCycle) {
        return anneeDuCycle + anneesPreparatoires();
    }

    private int anneesPreparatoires() {
        return Math.max(0, nombreAnnees - ANNEES_CYCLE);
    }

    /** « troisième année du cycle ingénieur ». */
    public String libelleAnnee(int anneeEtude) {
        return RANGS[anneeDuCycle(anneeEtude) - 1] + " année du cycle ingénieur";
    }

    public Filiere(String code, String nom, int nombreAnnees) {
        this.code = code;
        this.nom = nom;
        this.nombreAnnees = nombreAnnees;
    }
}
