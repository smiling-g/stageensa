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
 * Point d'extension prévu pour l'envoi d'e-mails (tâche de Nouhaila).
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UtilisateurRepository utilisateurRepository;

    public NotificationService(NotificationRepository notificationRepository, UtilisateurRepository utilisateurRepository) {
        this.notificationRepository = notificationRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    @Transactional
    public void notifier(Utilisateur destinataire, String type, String message) {
        Notification n = new Notification();
        n.setDestinataire(destinataire);
        n.setType(type);
        n.setMessage(message);
        notificationRepository.save(n);
    }

    /** Notifie les coordinateurs de la filière (et ceux sans filière, qui voient tout). */
    @Transactional
    public void notifierCoordinateurs(Filiere filiere, String type, String message) {
        utilisateurRepository.findByRole(Role.COORDINATEUR).stream()
                .filter(u -> u instanceof Coordinateur c && (c.getFiliere() == null
                        || filiere == null || c.getFiliere().getId().equals(filiere.getId())))
                .forEach(u -> notifier(u, type, message));
    }
}
