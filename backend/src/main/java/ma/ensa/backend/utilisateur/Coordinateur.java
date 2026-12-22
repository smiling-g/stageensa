package ma.ensa.backend.utilisateur;

import ma.ensa.backend.referentiel.Filiere;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Coordinateur extends Utilisateur {

    private String nom;

    private String prenom;

    // Responsable d'une filière (RG6 : il accède aux données de sa filière)
    @ManyToOne(fetch = FetchType.LAZY)
    private Filiere filiere;

    public Coordinateur(String email, String nom, String prenom) {
        super(email, Role.COORDINATEUR);
        this.nom = nom;
        this.prenom = prenom;
    }

    @Override
    public String getNomComplet() {
        return prenom + " " + nom;
    }
}
