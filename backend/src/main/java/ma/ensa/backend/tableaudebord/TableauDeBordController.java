package ma.ensa.backend.tableaudebord;

import org.springframework.web.bind.annotation.*;

import ma.ensa.backend.tableaudebord.TableauDeBordDtos.*;

/** F7.2, F7.3 : un tableau de bord par rôle. */
@RestController
@RequestMapping("/api/tableau-de-bord")
public class TableauDeBordController {

    private final TableauDeBordService service;

    public TableauDeBordController(TableauDeBordService service) {
        this.service = service;
    }

    @GetMapping("/etudiant")
    public TableauEtudiant etudiant() {
        return service.etudiant();
    }

    @GetMapping("/coordinateur")
    public TableauCoordinateur coordinateur(@RequestParam(required = false) Long anneeId) {
        return service.coordinateur(anneeId);
    }

    @GetMapping("/entreprise")
    public TableauEntreprise entreprise() {
        return service.entreprise();
    }

    @GetMapping("/enseignant")
    public TableauEnseignant enseignant() {
        return service.enseignant();
    }
}
