package ma.ensa.backend.transversal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * F7.1, RG44 : chaque changement d'état important crée une notification dans l'application.
 * Chaque notification part aussi par e-mail (EmailService, après validation de la transaction).
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EmailService emailService;

    public NotificationService(NotificationRepository notificationRepository, UtilisateurRepository utilisateurRepository,
            EmailService emailService) {
        this.notificationRepository = notificationRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.emailService = emailService;
    }

    @Transactional
    public void notifier(Utilisateur destinataire, String type, String message) {
        Notification n = new Notification();
        n.setDestinataire(destinataire);
        n.setType(type);
        n.setMessage(ma.ensa.backend.commun.MessagesUtilisateur.sansRepere(message));
        notificationRepository.save(n);
        // RG44 : la même information part par e-mail (comptes actifs seulement, RG5)
        if (destinataire.isActif()) {
            emailService.notification(destinataire, type, n.getMessage());
        }
    }

    /** Notifie les coordinateurs de la filière (et ceux sans filière, qui voient tout). */
    @Transactional
    /** Choix de conception (F1.6) : les comptes entreprises sont validés par le coordinateur général seul. */
    public void notifierCoordinateurGeneral(String type, String message) {
        utilisateurRepository.findByRole(Role.COORDINATEUR).stream()
                .filter(u -> u instanceof Coordinateur c && c.getFiliere() == null)
                .forEach(u -> notifier(u, type, message));
    }

    public void notifierCoordinateurs(Filiere filiere, String type, String message) {
        utilisateurRepository.findByRole(Role.COORDINATEUR).stream()
                .filter(u -> u instanceof Coordinateur c && (c.getFiliere() == null
                        || filiere == null || c.getFiliere().getId().equals(filiere.getId())))
                .forEach(u -> notifier(u, type, message));
    }
}
