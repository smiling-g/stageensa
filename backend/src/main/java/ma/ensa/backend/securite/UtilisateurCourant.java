package ma.ensa.backend.securite;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Donne l'utilisateur qui fait la requête, et vérifie son rôle (RG6).
 * PROVISOIRE (avant le Jour 4) : l'utilisateur est lu dans l'en-tête "X-Utilisateur-Id".
 * Au Jour 4, seule la méthode idCourant() changera : elle lira le jeton JWT.
 */
@Component
public class UtilisateurCourant {

    private final UtilisateurRepository utilisateurRepository;

    public UtilisateurCourant(UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    public Utilisateur get() {
        Utilisateur u = utilisateurRepository.findById(idCourant())
                .orElseThrow(() -> new AccesRefuseException("Utilisateur inconnu"));
        if (!u.isActif()) {
            throw new AccesRefuseException("Compte désactivé (RG5)");
        }
        return u;
    }

    public Etudiant etudiant() {
        if (get() instanceof Etudiant e) return e;
        throw new AccesRefuseException("Action réservée aux étudiants");
    }

    public Entreprise entreprise() {
        if (get() instanceof Entreprise e) return e;
        throw new AccesRefuseException("Action réservée aux entreprises");
    }

    public Enseignant enseignant() {
        if (get() instanceof Enseignant e) return e;
        throw new AccesRefuseException("Action réservée aux enseignants");
    }

    public Coordinateur coordinateur() {
        if (get() instanceof Coordinateur c) return c;
        throw new AccesRefuseException("Action réservée au coordinateur");
    }

    private Long idCourant() {
        var attributs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        String entete = attributs == null ? null : attributs.getRequest().getHeader("X-Utilisateur-Id");
        if (entete == null || entete.isBlank()) {
            throw new AccesRefuseException("Utilisateur non identifié");
        }
        try {
            return Long.valueOf(entete.trim());
        } catch (NumberFormatException e) {
            throw new AccesRefuseException("Utilisateur non identifié");
        }
    }
}
