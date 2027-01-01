package ma.ensa.backend.suivi;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.suivi.dto.SuiviDtos.AffectationRequest;
import ma.ensa.backend.suivi.dto.SuiviDtos.AffectationResponse;
import ma.ensa.backend.suivi.dto.SuiviDtos.ChargeEnseignant;
import ma.ensa.backend.suivi.dto.SuiviDtos.StageEncadrement;
import ma.ensa.backend.suivi.dto.SuiviDtos.CommentaireRequest;
import ma.ensa.backend.suivi.dto.SuiviDtos.CritereDto;
import ma.ensa.backend.suivi.dto.SuiviDtos.EvaluationRequest;
import ma.ensa.backend.suivi.dto.SuiviDtos.EvaluationResponse;
import ma.ensa.backend.suivi.dto.SuiviDtos.RapportResponse;

/** API du module 5. Aucune règle ici : tout est dans SuiviService. */
@RestController
@RequestMapping("/api/suivi")
public class SuiviController {

    private final SuiviService suiviService;

    public SuiviController(SuiviService suiviService) {
        this.suiviService = suiviService;
    }

    // COORDINATEUR
    @PostMapping("/affectations")
    public AffectationResponse affecter(@Valid @RequestBody AffectationRequest req) {
        return suiviService.affecter(req.conventionId(), req.enseignantId());
    }

    @GetMapping("/encadrement")
    public List<StageEncadrement> encadrement(@RequestParam(required = false) Long anneeId) {
        return suiviService.encadrement(anneeId);
    }

    @GetMapping("/charge-enseignants")
    public List<ChargeEnseignant> charge(@RequestParam(required = false) Long anneeId) {
        return suiviService.chargeEnseignants(anneeId);
    }

    // ENSEIGNANT
    @GetMapping("/mes-etudiants")
    public List<ConventionResponse> mesEtudiants() {
        return suiviService.mesEtudiants();
    }

    // ETUDIANT : multipart (titre, fichier)
    @PostMapping(path = "/conventions/{conventionId}/rapports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RapportResponse> deposerRapport(@PathVariable Long conventionId, @RequestParam String titre,
            @RequestPart MultipartFile fichier) {
        return ResponseEntity.status(HttpStatus.CREATED).body(suiviService.deposerRapport(conventionId, titre, fichier));
    }

    @GetMapping("/conventions/{conventionId}/rapports")
    public List<RapportResponse> rapports(@PathVariable Long conventionId) {
        return suiviService.rapports(conventionId);
    }

    @GetMapping("/rapports/{rapportId}/fichier")
    public ResponseEntity<byte[]> fichierRapport(@PathVariable Long rapportId) {
        return Fichiers.telecharger(suiviService.fichierRapport(rapportId));
    }

    // ENSEIGNANT (encadrant) ou ENTREPRISE (tuteur)
    @PostMapping("/rapports/{rapportId}/commentaires")
    public RapportResponse commenter(@PathVariable Long rapportId, @Valid @RequestBody CommentaireRequest req) {
        return suiviService.commenter(rapportId, req.contenu());
    }

    @GetMapping("/criteres")
    public List<CritereDto> criteres() {
        return suiviService.criteres();
    }

    // ENTREPRISE
    @PostMapping("/conventions/{conventionId}/evaluation")
    public ResponseEntity<EvaluationResponse> evaluer(@PathVariable Long conventionId, @Valid @RequestBody EvaluationRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(suiviService.evaluer(conventionId, req));
    }

    @GetMapping("/conventions/{conventionId}/evaluation")
    public EvaluationResponse evaluation(@PathVariable Long conventionId) {
        return suiviService.evaluation(conventionId);
    }
}
