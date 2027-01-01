package ma.ensa.backend.transversal;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.HtmlUtils;

import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * F7.1, RG44 : envoi des e-mails de notification avec Spring Mail (JavaMail), par le serveur SMTP de Resend.
 * - L'e-mail part seulement après la validation de la transaction : jamais d'e-mail pour une action annulée.
 * - Un échec d'envoi est journalisé mais n'empêche jamais l'action métier (la notification dans l'application reste).
 * - Désactivé par défaut (MAIL_ACTIF) et toujours en démo locale ; MAIL_REDIRECTION envoie tout vers une seule boîte de test.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    /** Objet de l'e-mail selon le type de notification. */
    private static final Map<String, String> SUJETS = Map.ofEntries(
            Map.entry("NOUVELLE_CANDIDATURE", "Nouvelle candidature reçue"),
            Map.entry("CANDIDATURE_ACCEPTEE", "Votre candidature est acceptée"),
            Map.entry("CANDIDATURE_REFUSEE", "Réponse à votre candidature"),
            Map.entry("CANDIDATURE_ANNULEE", "Candidature annulée"),
            Map.entry("CANDIDATURE_CONFIRMEE", "Stage confirmé par l'étudiant"),
            Map.entry("ACCEPTATION_EXPIREE", "Acceptation expirée"),
            Map.entry("ENTRETIEN_PLANIFIE", "Entretien planifié"),
            Map.entry("OFFRE_VALIDEE", "Votre offre est publiée"),
            Map.entry("OFFRE_REFUSEE", "Votre offre est à corriger"),
            Map.entry("COMPTE_VALIDE", "Votre compte entreprise est validé"),
            Map.entry("COMPTE_REFUSE", "Votre compte entreprise"),
            Map.entry("ENTREPRISE_A_VALIDER", "Compte entreprise à valider"),
            Map.entry("CONVENTION_A_VALIDER", "Convention à valider"),
            Map.entry("CONVENTION_VALIDEE", "Convention validée"),
            Map.entry("CONVENTION_REFUSEE", "Convention refusée"),
            Map.entry("CONVENTION_ANNULEE", "Convention annulée"),
            Map.entry("CONVENTION_SIGNEE", "Convention signée"),
            Map.entry("CONVENTION_A_SIGNER", "Votre convention est prête à signer en ligne"),
            Map.entry("SIGNATURE_A_VERIFIER", "Convention signée à vérifier"),
            Map.entry("SIGNATURE_REJETEE", "Convention signée à déposer de nouveau"),
            Map.entry("CONVENTION_NON_SIGNEE", "Alerte : convention non signée"),
            Map.entry("AVENANT_AJOUTE", "Avenant ajouté à la convention"),
            Map.entry("AFFECTATION", "Encadrement pédagogique"),
            Map.entry("COMMENTAIRE", "Nouveau commentaire sur un rapport"),
            Map.entry("RAPPORT_EN_RETARD", "Rapport d'avancement en retard"),
            Map.entry("EVALUATION_TUTEUR", "Évaluation du tuteur"),
            Map.entry("FICHE_EVALUATION", "Fiche d'évaluation d'un stagiaire"),
            Map.entry("ATTESTATION_DELIVREE", "Votre attestation de fin de stage"),
            Map.entry("SOUTENANCE_PLANIFIEE", "Soutenance planifiée"),
            Map.entry("RESULTAT_PFE", "Résultat de votre PFE"),
            Map.entry("PV_DEVERROUILLE", "Notes de soutenance déverrouillées"));

    private final JavaMailSender mailSender;
    private final boolean actif;
    private final String expediteur;
    private final String redirection;
    private final String siteUrl;

    public EmailService(JavaMailSender mailSender,
            @Value("${stageensa.mail.actif:false}") boolean actif,
            @Value("${stageensa.mail.expediteur:}") String expediteur,
            @Value("${stageensa.mail.redirection:}") String redirection,
            @Value("${stageensa.site.url:https://stageensa.vercel.app}") String siteUrl) {
        this.mailSender = mailSender;
        this.actif = actif;
        this.expediteur = expediteur;
        this.redirection = redirection == null ? "" : redirection.trim();
        this.siteUrl = siteUrl.replaceAll("/+$", "");
    }

    public String getSiteUrl() {
        return siteUrl;
    }

    /** E-mail qui accompagne une notification de l'application (RG44). */
    /**
     * F7.1 : e-mail « lors des événements importants » seulement ; les autres notifications restent dans l'application (cloche).
     * Évite aussi de dépasser le quota d'envoi du service d'e-mails.
     * Choix d'Ichraq : pas d'e-mail au coordinateur pour une entreprise à valider (notification dans l'application seulement).
     */
    static final java.util.Set<String> IMPORTANTS = java.util.Set.of(
            "CANDIDATURE_ACCEPTEE", "CANDIDATURE_REFUSEE", "CANDIDATURE_CONFIRMEE", "ACCEPTATION_EXPIREE", "ENTRETIEN_PLANIFIE",
            "OFFRE_VALIDEE", "OFFRE_REFUSEE", "COMPTE_VALIDE", "COMPTE_REFUSE",
            "CONVENTION_VALIDEE", "CONVENTION_REFUSEE", "CONVENTION_ANNULEE", "CONVENTION_NON_SIGNEE",
            "CANDIDATURE_ANNULEE", "CONVENTION_SIGNEE", "CONVENTION_A_SIGNER", "SIGNATURE_REJETEE",
            "AFFECTATION", "RAPPORT_EN_RETARD", "SOUTENANCE_PLANIFIEE", "RESULTAT_PFE",
            "ATTESTATION_DELIVREE");

    public void notification(Utilisateur destinataire, String type, String message) {
        if (!IMPORTANTS.contains(type)) return;
        String sujet = SUJETS.getOrDefault(type, "Nouvelle notification");
        String espace = "/espace/" + destinataire.getRole().name().toLowerCase() + "/notifications";
        envoyer(destinataire.getEmail(), sujet, "Bonjour " + destinataire.getNomComplet() + ",", message,
                "Ouvrir mon espace", siteUrl + espace);
    }

    /** E-mail générique : un titre, un texte, un bouton. */
    public void envoyer(String a, String sujet, String salutation, String texte, String bouton, String lien) {
        String html = gabarit(sujet, salutation, texte, bouton, lien);
        Runnable envoi = () -> envoyerMaintenant(a, "NIStage ENSAKH · " + sujet, html, texte, lien);
        // Après la validation de la transaction : pas d'e-mail pour une action annulée
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    envoi.run();
                }
            });
        } else {
            envoi.run();
        }
    }

    private void envoyerMaintenant(String a, String sujet, String html, String texte, String lien) {
        if (!actif) {
            log.info("[e-mail désactivé] à {} : {} | {} {}", a, sujet, texte, lien == null ? "" : lien);
            return;
        }
        // Comptes de démonstration (adresses inventées) : l'e-mail reviendrait en erreur (« bounced »),
        // ce qui use le quota et nuit à la réputation de l'expéditeur. La notification reste dans le site.
        if (redirection.isEmpty() && adresseFictive(a)) {
            log.info("[e-mail non envoyé : adresse de démonstration] {} : {}", a, sujet);
            return;
        }
        String vers = redirection.isEmpty() ? a : redirection;
        try {
            var mime = mailSender.createMimeMessage();
            var m = new MimeMessageHelper(mime, true, "UTF-8");
            m.setFrom(expediteur);
            m.setTo(vers);
            m.setSubject(redirection.isEmpty() ? sujet : sujet + " (pour " + a + ")");
            m.setText(texte + (lien == null ? "" : "\n\n" + lien), html);
            mailSender.send(mime);
            log.info("E-mail envoyé à {} : {}", vers, sujet);
        } catch (Exception e) {
            // L'action métier est déjà validée : on journalise seulement
            log.warn("Échec de l'envoi de l'e-mail à {} ({}) : {}", vers, sujet, e.getMessage());
        }
    }

    /**
     * Adresse inventée, qui ne peut recevoir aucun e-mail : domaines réservés aux tests (.test, .example, .invalid,
     * .localhost, example.com…) et domaines des entreprises de démonstration (« …-demo.ma »).
     */
    static boolean adresseFictive(String email) {
        if (email == null || email.isBlank()) return true;
        String e = email.trim().toLowerCase();
        int arobase = e.lastIndexOf('@');
        if (arobase < 0) return true;
        String domaine = e.substring(arobase + 1);
        return domaine.endsWith(".test") || domaine.endsWith(".example") || domaine.endsWith(".invalid")
                || domaine.endsWith(".localhost") || domaine.endsWith("-demo.ma")
                || domaine.equals("example.com") || domaine.equals("example.org") || domaine.equals("example.net");
    }

    /** Mise en page HTML simple, aux couleurs de la plateforme. */
    private static String gabarit(String sujet, String salutation, String texte, String bouton, String lien) {
        String t = HtmlUtils.htmlEscape(texte).replace("\n", "<br>");
        String b = lien == null ? "" : """
                <p style="margin:28px 0 8px"><a href="%s" style="background:#b91f1f;color:#ffffff;text-decoration:none;padding:12px 22px;border-radius:10px;font-weight:700;display:inline-block">%s</a></p>
                """.formatted(HtmlUtils.htmlEscape(lien), HtmlUtils.htmlEscape(bouton));
        return """
                <div style="background:#f8f2f0;padding:32px 12px;font-family:Arial,Helvetica,sans-serif;color:#2b0b12">
                  <div style="max-width:560px;margin:0 auto;background:#ffffff;border-radius:16px;overflow:hidden;border:1px solid #f0e2e2">
                    <div style="background:#7a1018;padding:20px 28px;color:#ffffff">
                      <strong style="font-size:18px">NIStage ENSAKH</strong><br>
                      <span style="font-size:12px;opacity:.8">ENSA Khouribga · stages et PFE</span>
                    </div>
                    <div style="padding:28px">
                      <h2 style="margin:0 0 16px;font-size:20px">%s</h2>
                      <p style="margin:0 0 12px">%s</p>
                      <p style="margin:0;line-height:1.55">%s</p>
                      %s
                    </div>
                    <div style="padding:16px 28px;background:#fbf6f4;font-size:12px;color:#7d5c62">
                      E-mail automatique : merci de ne pas y répondre.
                    </div>
                  </div>
                </div>
                """.formatted(HtmlUtils.htmlEscape(sujet), HtmlUtils.htmlEscape(salutation), t, b);
    }
}
