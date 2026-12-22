package ma.ensa.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Crée le premier coordinateur (général, sans filière) au démarrage, à partir des variables d'environnement
 * COORDINATEUR_EMAIL et COORDINATEUR_MOT_DE_PASSE, si aucun coordinateur n'existe encore.
 * Il crée ensuite les comptes enseignants (F1.3) et les autres coordinateurs. Aucun mot de passe dans Git.
 */
@Component
@org.springframework.core.annotation.Order(10)
public class CoordinateurInitial implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(CoordinateurInitial.class);

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String motDePasse;
    private final String nom;
    private final String prenom;

    public CoordinateurInitial(UtilisateurRepository utilisateurRepository, PasswordEncoder passwordEncoder,
            @Value("${stageensa.coordinateur.email:}") String email,
            @Value("${stageensa.coordinateur.mot-de-passe:}") String motDePasse,
            @Value("${stageensa.coordinateur.nom:Coordinateur}") String nom,
            @Value("${stageensa.coordinateur.prenom:Principal}") String prenom) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.motDePasse = motDePasse;
        this.nom = nom;
        this.prenom = prenom;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!utilisateurRepository.findByRole(Role.COORDINATEUR).isEmpty()) return;
        if (email.isBlank() || motDePasse.isBlank()) {
            LOG.warn("Aucun coordinateur : définissez COORDINATEUR_EMAIL et COORDINATEUR_MOT_DE_PASSE pour créer le premier");
            return;
        }
        if (motDePasse.length() < 8) {
            LOG.error("COORDINATEUR_MOT_DE_PASSE doit contenir au moins 8 caractères : premier coordinateur non créé");
            return;
        }
        Coordinateur c = new Coordinateur(email.trim().toLowerCase(), nom, prenom);
        c.setMotDePasse(passwordEncoder.encode(motDePasse));
        utilisateurRepository.save(c);
        LOG.info("Premier coordinateur créé : {}", c.getEmail());
    }
}
