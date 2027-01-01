package ma.ensa.backend.utilisateur.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import ma.ensa.backend.utilisateur.TuteurEntreprise;

/** Tuteur en entreprise : sert à la fois de requête et de réponse. */
public record TuteurDto(Long id, @NotBlank(message = "Le nom du tuteur est obligatoire") String nom, String prenom,
        @Email(message = "L'adresse e-mail n'est pas valide") String email, String telephone, String fonction) {

    public static TuteurDto de(TuteurEntreprise t) {
        return new TuteurDto(t.getId(), t.getNom(), t.getPrenom(), t.getEmail(), t.getTelephone(), t.getFonction());
    }
}
