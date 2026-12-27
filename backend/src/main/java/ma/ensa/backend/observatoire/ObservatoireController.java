package ma.ensa.backend.observatoire;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Ajout hors cahier des charges : observatoire des compétences (coordinateurs). */
@RestController
@RequestMapping("/api/observatoire")
public class ObservatoireController {

    private final ObservatoireService observatoireService;

    public ObservatoireController(ObservatoireService observatoireService) {
        this.observatoireService = observatoireService;
    }

    @GetMapping
    public ObservatoireResponse observatoire(@RequestParam(required = false) Long anneeId,
            @RequestParam(required = false) Long filiereId) {
        return observatoireService.observatoire(anneeId, filiereId);
    }
}
