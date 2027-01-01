package ma.ensa.backend.candidature;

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
import ma.ensa.backend.candidature.dto.CandidatureResponse;
import ma.ensa.backend.candidature.dto.EntretienRequest;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.offre.dto.MotifRequest;

/** API du module 3. Aucune règle ici : tout est dans CandidatureService. */
@RestController
@RequestMapping("/api/candidatures")
public class CandidatureController {

    private final CandidatureService candidatureService;

    public CandidatureController(CandidatureService candidatureService) {
        this.candidatureService = candidatureService;
    }

    // ETUDIANT : formulaire multipart (offreId, message, cv, lettre)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CandidatureResponse> postuler(@RequestParam Long offreId,
            @RequestParam(required = false) String message,
            @RequestPart(required = false) MultipartFile cv,
            @RequestPart MultipartFile lettre) {
        return ResponseEntity.status(HttpStatus.CREATED).body(candidatureService.postuler(offreId, message, cv, lettre));
    }

    // ETUDIANT
    @GetMapping("/mes-candidatures")
    public List<CandidatureResponse> mesCandidatures() {
        return candidatureService.mesCandidatures();
    }

    // ENTREPRISE
    @GetMapping("/recues")
    public List<CandidatureResponse> recues() {
        return candidatureService.candidaturesRecues();
    }

    @GetMapping("/offre/{offreId}")
    public List<CandidatureResponse> parOffre(@PathVariable Long offreId) {
        return candidatureService.candidaturesDeLOffre(offreId);
    }

    @GetMapping("/{id}")
    public CandidatureResponse detail(@PathVariable Long id) {
        return candidatureService.detail(id);
    }

    @GetMapping("/{id}/pieces/{pieceId}")
    public ResponseEntity<byte[]> piece(@PathVariable Long id, @PathVariable Long pieceId) {
        return Fichiers.telecharger(candidatureService.piece(id, pieceId));
    }

    @PostMapping("/{id}/examiner")
    public CandidatureResponse examiner(@PathVariable Long id) {
        return candidatureService.mettreEnExamen(id);
    }

    @PostMapping("/{id}/entretiens")
    public CandidatureResponse planifierEntretien(@PathVariable Long id, @Valid @RequestBody EntretienRequest req) {
        return candidatureService.planifierEntretien(id, req);
    }

    @PostMapping("/{id}/accepter")
    public CandidatureResponse accepter(@PathVariable Long id) {
        return candidatureService.accepter(id);
    }

    @PostMapping("/{id}/refuser")
    public CandidatureResponse refuser(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return candidatureService.refuser(id, req.motif());
    }

    @PostMapping("/{id}/retirer")
    public CandidatureResponse retirer(@PathVariable Long id) {
        return candidatureService.retirer(id);
    }

    @PostMapping("/{id}/confirmer")
    public CandidatureResponse confirmer(@PathVariable Long id) {
        return candidatureService.confirmer(id);
    }
}
