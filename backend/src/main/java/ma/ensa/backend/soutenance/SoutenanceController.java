package ma.ensa.backend.soutenance;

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
import ma.ensa.backend.offre.dto.MotifRequest;
import ma.ensa.backend.referentiel.ReferentielController.SalleDto;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.NoteRequest;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.RapportFinalResponse;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SalleRequest;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SoutenanceRequest;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SoutenanceResponse;

/** API du module 6. Aucune règle ici : tout est dans SoutenanceService. */
@RestController
@RequestMapping("/api/soutenances")
public class SoutenanceController {

    private final SoutenanceService soutenanceService;

    public SoutenanceController(SoutenanceService soutenanceService) {
        this.soutenanceService = soutenanceService;
    }

    // ETUDIANT : fichier "fichier" en multipart
    @PostMapping(path = "/conventions/{conventionId}/rapport-final", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RapportFinalResponse> deposerRapportFinal(@PathVariable Long conventionId, @RequestPart MultipartFile fichier) {
        return ResponseEntity.status(HttpStatus.CREATED).body(soutenanceService.deposerRapportFinal(conventionId, fichier));
    }

    @GetMapping("/conventions/{conventionId}/rapport-final")
    public ResponseEntity<byte[]> rapportFinal(@PathVariable Long conventionId) {
        return Fichiers.telecharger(soutenanceService.fichierRapportFinal(conventionId));
    }

    // COORDINATEUR
    @PostMapping
    public SoutenanceResponse planifier(@Valid @RequestBody SoutenanceRequest req) {
        return soutenanceService.planifier(req);
    }

    @PostMapping("/salles")
    public ResponseEntity<SalleDto> creerSalle(@Valid @RequestBody SalleRequest req) {
        var s = soutenanceService.creerSalle(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(new SalleDto(s.getId(), s.getNom(), s.getCapacite()));
    }

    @GetMapping
    public List<SoutenanceResponse> planning(@RequestParam(required = false) Long anneeId) {
        return soutenanceService.planning(anneeId);
    }

    @GetMapping("/{id}")
    public SoutenanceResponse detail(@PathVariable Long id) {
        return soutenanceService.detail(id);
    }

    // ENSEIGNANT (membre du jury)
    @PostMapping("/{id}/note")
    public SoutenanceResponse noter(@PathVariable Long id, @Valid @RequestBody NoteRequest req) {
        return soutenanceService.noter(id, req.note());
    }

    // COORDINATEUR
    @PostMapping("/{id}/pv/valider")
    public SoutenanceResponse validerPv(@PathVariable Long id) {
        return soutenanceService.validerPv(id);
    }

    @PostMapping("/{id}/pv/deverrouiller")
    public SoutenanceResponse deverrouiller(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return soutenanceService.deverrouiller(id, req.motif());
    }

    @GetMapping("/{id}/pv")
    public ResponseEntity<byte[]> pv(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean vierge) {
        return Fichiers.telecharger(soutenanceService.pdfPv(id, vierge)); // vierge : version à imprimer, sans signature ni cachet
    }
}
