package ma.ensa.backend.compte;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.transversal.EmailService;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Valeur ajoutée : réinitialisation du mot de passe par e-mail.
 * La réponse est toujours la même, que l'adresse existe ou non : on ne révèle pas quels comptes existent.
 */
@Service
public class MotDePasseOublieService {

    static final int DUREE_MINUTES = 30;
    private static final SecureRandom HASARD = new SecureRandom();

    private final UtilisateurRepository utilisateurRepository;
    private final JetonReinitialisationRepository jetonRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final HistoriqueService historiqueService;

    public MotDePasseOublieService(UtilisateurRepository utilisateurRepository, JetonReinitialisationRepository jetonRepository,
            PasswordEncoder passwordEncoder, EmailService emailService, HistoriqueService historiqueService) {
        this.utilisateurRepository = utilisateurRepository;
        this.jetonRepository = jetonRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.historiqueService = historiqueService;
    }

    /** Envoie un lien de réinitialisation si un compte actif correspond (RG5 : un compte désactivé n'en reçoit pas). */
    @Transactional
    public void demander(String email) {
        utilisateurRepository.findByEmailIgnoreCase(email.trim()).filter(u -> u.isActif()).ifPresent(u -> {
            // Un seul lien valable à la fois : les anciens sont annulés
            jetonRepository.findByUtilisateurIdAndUtiliseFalse(u.getId()).forEach(j -> j.setUtilise(true));
            byte[] octets = new byte[32];
            HASARD.nextBytes(octets);
            String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
            JetonReinitialisation j = new JetonReinitialisation();
            j.setUtilisateur(u);
            j.setEmpreinte(empreinte(jeton));
            j.setExpiration(LocalDateTime.now().plusMinutes(DUREE_MINUTES));
            jetonRepository.save(j);
            emailService.envoyer(u.getEmail(), "Réinitialisation de votre mot de passe", "Bonjour " + u.getNomComplet() + ",",
                    "Vous avez demandé à changer votre mot de passe. Ce lien est valable " + DUREE_MINUTES
                            + " minutes et ne sert qu'une fois. Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail : "
                            + "votre mot de passe actuel reste valable.",
                    "Choisir un nouveau mot de passe",
                    emailService.getSiteUrl() + "/reinitialiser-mot-de-passe?jeton=" + jeton);
        });
    }

    /** Remplace le mot de passe (stocké haché, RG1) si le jeton est valable. */
    @Transactional
    public void reinitialiser(String jeton, String nouveau) {
        JetonReinitialisation j = jetonRepository.findByEmpreinte(empreinte(jeton == null ? "" : jeton.trim()))
                .filter(JetonReinitialisation::estValide)
                .orElseThrow(() -> new BusinessException("Ce lien n'est plus valable : il a expiré ou a déjà servi. Faites une nouvelle demande."));
        var u = j.getUtilisateur();
        u.setMotDePasse(passwordEncoder.encode(nouveau));
        j.setUtilise(true);
        historiqueService.tracer(u, "Mot de passe réinitialisé", u.getEmail() + " a choisi un nouveau mot de passe par le lien reçu par e-mail");
    }

    static String empreinte(String jeton) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
