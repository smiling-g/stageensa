package ma.ensa.backend.transversal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * F7.1, RG44 : chaque changement d'état important crée une notification dans l'application.
 * Point d'extension prévu pour l'envoi d'e-mails (tâche de Nouhaila).
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void notifier(Utilisateur destinataire, String type, String message) {
        Notification n = new Notification();
        n.setDestinataire(destinataire);
        n.setType(type);
        n.setMessage(message);
        notificationRepository.save(n);
    }
}
