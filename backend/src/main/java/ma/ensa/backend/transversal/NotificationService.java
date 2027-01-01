package ma.ensa.backend.transversal;

import java.util.List;
import java.util.Objects;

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

    /** Choix de conception (F1.6) : les comptes entreprises sont validés par le coordinateur général seul. */
    @Transactional
    public void notifierCoordinateurGeneral(String type, String message) {
        coordinateurs(null).forEach(u -> notifier(u, type, message));
    }

    /** Notifie ceux qui décident pour la filière. S'il n'y en a aucun, le coordinateur général est prévenu : il peut en créer un. */
    @Transactional
    public void notifierCoordinateurs(Filiere filiere, String type, String message) {
        List<Utilisateur> responsables = coordinateurs(filiere);
        if (responsables.isEmpty()) {
            notifierCoordinateurGeneral(type, message + " La filière " + filiere.getCode() + " n'a pas de coordinateur actif.");
        }
        responsables.forEach(u -> notifier(u, type, message));
    }

    private List<Utilisateur> coordinateurs(Filiere filiere) {
        Long id = filiere == null ? null : filiere.getId();
        return utilisateurRepository.findByRole(Role.COORDINATEUR).stream()
                .filter(u -> u.isActif() && u instanceof Coordinateur c
                        && Objects.equals(c.getFiliere() == null ? null : c.getFiliere().getId(), id))
                .toList();
    }
}
