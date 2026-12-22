package ma.ensa.backend.transversal;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.securite.UtilisateurCourant;

/** F7.1 : chaque utilisateur consulte ses notifications (RG6 : seulement les siennes). */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    public record NotificationResponse(Long id, String type, String message, LocalDateTime dateCreation, boolean lue) {
        static NotificationResponse de(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getDateCreation(), n.isLue());
        }
    }

    public record NombreResponse(long nonLues) {
    }

    private final NotificationRepository notificationRepository;
    private final UtilisateurCourant utilisateurCourant;

    public NotificationController(NotificationRepository notificationRepository, UtilisateurCourant utilisateurCourant) {
        this.notificationRepository = notificationRepository;
        this.utilisateurCourant = utilisateurCourant;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<NotificationResponse> mesNotifications() {
        return notificationRepository.findByDestinataireIdOrderByDateCreationDesc(utilisateurCourant.get().getId())
                .stream().map(NotificationResponse::de).toList();
    }

    @GetMapping("/non-lues")
    @Transactional(readOnly = true)
    public NombreResponse nonLues() {
        return new NombreResponse(notificationRepository.countByDestinataireIdAndLueFalse(utilisateurCourant.get().getId()));
    }

    @PostMapping("/{id}/lue")
    @Transactional
    public NotificationResponse marquerLue(@PathVariable Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification " + id + " introuvable"));
        if (!n.getDestinataire().getId().equals(utilisateurCourant.get().getId())) {
            throw new AccesRefuseException("Cette notification ne vous est pas destinée (RG6)");
        }
        n.setLue(true);
        return NotificationResponse.de(n);
    }

    @PostMapping("/tout-lire")
    @Transactional
    public NombreResponse toutLire() {
        Long id = utilisateurCourant.get().getId();
        notificationRepository.findByDestinataireIdOrderByDateCreationDesc(id).forEach(n -> n.setLue(true));
        return new NombreResponse(0);
    }
}
