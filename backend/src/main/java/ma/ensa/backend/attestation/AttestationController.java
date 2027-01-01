package ma.ensa.backend.attestation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.convention.dto.ConventionResponse;

/** Attestation de fin de stage (ajout hors cahier des charges). Aucune règle ici : tout est dans AttestationService. */
@RestController
@RequestMapping("/api/conventions/{conventionId}/attestation")
public class AttestationController {

    private final AttestationService attestationService;

    public AttestationController(AttestationService attestationService) {
        this.attestationService = attestationService;
    }

    // ENTREPRISE
    @PostMapping
    public ResponseEntity<ConventionResponse> delivrer(@PathVariable Long conventionId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(attestationService.delivrer(conventionId));
    }

    @GetMapping
    public ResponseEntity<byte[]> pdf(@PathVariable Long conventionId, @RequestParam(defaultValue = "false") boolean vierge) {
        return Fichiers.telecharger(attestationService.pdf(conventionId, vierge)); // vierge : version à imprimer
    }
}
