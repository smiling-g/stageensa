package ma.ensa.backend.plagiat;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ma.ensa.backend.plagiat.dto.AnalyseResponse;
import ma.ensa.backend.plagiat.dto.TableauPlagiatResponse;

/** Ajout hors cahier des charges : résultat anti-plagiat d'un rapport final (encadrant, jury, coordinateur). */
@RestController
@RequestMapping("/api/plagiat")
public class PlagiatController {

    private final PlagiatService plagiatService;

    public PlagiatController(PlagiatService plagiatService) {
        this.plagiatService = plagiatService;
    }

    /** Centre anti-plagiat : tous les rapports finals visibles de l'année, du plus suspect au moins suspect. */
    @GetMapping("/rapports")
    public TableauPlagiatResponse tableau(@RequestParam(required = false) Long anneeId) {
        return plagiatService.tableau(anneeId);
    }

    @GetMapping("/conventions/{conventionId}")
    public AnalyseResponse consulter(@PathVariable Long conventionId) {
        return plagiatService.consulter(conventionId);
    }

    @PostMapping("/conventions/{conventionId}/analyser")
    public AnalyseResponse relancer(@PathVariable Long conventionId) {
        return plagiatService.relancer(conventionId);
    }
}
