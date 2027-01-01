package ma.ensa.backend.suivi;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ma.ensa.backend.commun.Fichiers;

/** Fiche d'évaluation en PDF (ajout hors cahier des charges). Aucune règle ici : tout est dans FicheEvaluationService. */
@RestController
public class FicheEvaluationController {

    private final FicheEvaluationService ficheService;

    public FicheEvaluationController(FicheEvaluationService ficheService) {
        this.ficheService = ficheService;
    }

    @GetMapping("/api/suivi/conventions/{conventionId}/fiche-evaluation")
    public ResponseEntity<byte[]> pdf(@PathVariable Long conventionId, @RequestParam(defaultValue = "false") boolean vierge) {
        return Fichiers.telecharger(ficheService.pdf(conventionId, vierge)); // vierge : version à imprimer
    }
}
