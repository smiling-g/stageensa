package ma.ensa.backend.utilisateur;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Enseignant extends Utilisateur {

    private String nom;

    private String prenom;

    public Enseignant(String email, String nom, String prenom) {
        super(email, Role.ENSEIGNANT);
        this.nom = nom;
        this.prenom = prenom;
    }

    @Override
    public String getNomComplet() {
        return prenom + " " + nom;
    }
}
