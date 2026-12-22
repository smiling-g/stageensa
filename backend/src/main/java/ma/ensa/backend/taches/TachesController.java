package ma.ensa.backend.taches;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ma.ensa.backend.securite.UtilisateurCourant;

/** Le coordinateur peut lancer les tâches automatiques sans attendre la nuit (utile en démonstration). */
@RestController
@RequestMapping("/api/taches")
public class TachesController {

    private final TachesPlanifiees taches;
    private final UtilisateurCourant utilisateurCourant;

    public TachesController(TachesPlanifiees taches, UtilisateurCourant utilisateurCourant) {
        this.taches = taches;
        this.utilisateurCourant = utilisateurCourant;
    }

    @PostMapping("/executer")
    public Map<String, Integer> executer() {
        utilisateurCourant.coordinateur();
        return taches.executer();
    }
}
