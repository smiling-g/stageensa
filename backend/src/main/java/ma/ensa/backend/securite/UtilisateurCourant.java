package ma.ensa.backend.securite;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Donne l'utilisateur qui fait la requête, et vérifie son rôle (RG6).
 * L'utilisateur est lu dans le jeton JWT ; il est rechargé à chaque requête,
 * donc un compte désactivé est bloqué tout de suite, même avec un jeton encore valide (RG5).
 */
@Component
public class UtilisateurCourant {

    private final UtilisateurRepository utilisateurRepository;

    public UtilisateurCourant(UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    /** Vrai si une requête porte un jeton (faux dans les tâches planifiées et les tests sans connexion). */
    public boolean estConnecte() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken);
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

    /** Réglages et comptes communs à toute l'école : coordinateur général (sans filière) seulement. */
    public Coordinateur coordinateurGeneral() {
        Coordinateur c = coordinateur();
        if (c.getFiliere() == null) return c;
        throw new AccesRefuseException("Cette action est réservée au coordinateur général");
    }

    /** Décisions sur un stage : coordinateur d'une filière seulement, le coordinateur général consulte (RG6). */
    public Coordinateur coordinateurDeFiliere() {
        Coordinateur c = coordinateur();
        if (c.getFiliere() != null) return c;
        throw new AccesRefuseException("Cette décision revient au coordinateur de la filière : le coordinateur général consulte");
    }

    /** F1.4 : l'id vient du jeton JWT vérifié par Spring Security (sujet du jeton). */
    private Long idCourant() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            try {
                return Long.valueOf(jwt.getToken().getSubject());
            } catch (NumberFormatException e) {
                throw new AccesRefuseException("Jeton invalide");
            }
        }
        throw new AccesRefuseException("Utilisateur non identifié");
    }
}
