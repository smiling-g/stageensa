package ma.ensa.backend.utilisateur;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter @Setter @NoArgsConstructor
public class Entreprise extends Utilisateur {

    @Column(nullable = false)
    private String raisonSociale;

    private String secteur;

    private String ville;

    private String responsable;

    // F1.2, RG3 : compte en attente tant que le coordinateur ne l'a pas validé
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutCompteEntreprise statutCompte = StatutCompteEntreprise.EN_ATTENTE;

    // Composition : les tuteurs appartiennent à l'entreprise
    @OneToMany(mappedBy = "entreprise", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TuteurEntreprise> tuteurs = new ArrayList<>();

    public Entreprise(String email, String raisonSociale, String secteur, String ville, String responsable) {
        super(email, Role.ENTREPRISE);
        this.raisonSociale = raisonSociale;
        this.secteur = secteur;
        this.ville = ville;
        this.responsable = responsable;
    }

    @Override
    public String getNomComplet() {
        return raisonSociale;
    }
}
