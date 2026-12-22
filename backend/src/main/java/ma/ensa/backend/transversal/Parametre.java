package ma.ensa.backend.transversal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** RG46 : les valeurs chiffrées des règles ne sont pas écrites en dur. */
@Entity
@Getter @Setter @NoArgsConstructor
public class Parametre {

    // Exemple : "candidature.max_actives"
    @Id
    private String cle;

    @Column(nullable = false)
    private String valeur;

    private String description;

    public Parametre(String cle, String valeur, String description) {
        this.cle = cle;
        this.valeur = valeur;
        this.description = description;
    }
}
