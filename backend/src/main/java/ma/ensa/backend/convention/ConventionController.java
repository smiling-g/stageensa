package ma.ensa.backend.convention;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.convention.dto.AvenantRequest;
import ma.ensa.backend.convention.dto.ConventionRequest;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.convention.dto.ValidationConventionRequest;
import ma.ensa.backend.offre.dto.MotifRequest;

/** API du module 4. Aucune règle ici : tout est dans ConventionService. */
@RestController
@RequestMapping("/api/conventions")
public class ConventionController {

    private final ConventionService conventionService;

    public ConventionController(ConventionService conventionService) {
        this.conventionService = conventionService;
    }

    @GetMapping("/mes-conventions")
    public List<ConventionResponse> mesConventions() {
        return conventionService.mesConventions();
    }

    // COORDINATEUR
    @GetMapping("/a-valider")
    public List<ConventionResponse> aValider() {
        return conventionService.aValider();
    }

    @GetMapping("/{id}")
    public ConventionResponse detail(@PathVariable Long id) {
        return conventionService.detail(id);
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean vierge) {
        return Fichiers.telecharger(conventionService.pdf(id, vierge)); // vierge : version à imprimer, sans signature ni cachet
    }

    @GetMapping("/{id}/version-signee")
    public ResponseEntity<byte[]> versionSignee(@PathVariable Long id) {
        return Fichiers.telecharger(conventionService.versionSignee(id));
    }

    // ENTREPRISE
    @PutMapping("/{id}")
    public ConventionResponse completer(@PathVariable Long id, @RequestBody ConventionRequest req) {
        return conventionService.completer(id, req);
    }

    @PostMapping("/{id}/soumettre")
    public ConventionResponse soumettre(@PathVariable Long id) {
        return conventionService.soumettre(id);
    }

    @PostMapping("/{id}/corriger")
    public ConventionResponse corriger(@PathVariable Long id) {
        return conventionService.corriger(id);
    }

    // COORDINATEUR
    @PostMapping("/{id}/signature/confirmer")
    public ConventionResponse confirmerSignature(@PathVariable Long id) {
        return conventionService.confirmerSignature(id);
    }

    @PostMapping("/{id}/signature/rejeter")
    public ConventionResponse rejeterSignature(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return conventionService.rejeterSignature(id, req.motif());
    }

    @PostMapping("/{id}/valider")
    public ConventionResponse valider(@PathVariable Long id, @Valid @RequestBody ValidationConventionRequest req) {
        return conventionService.valider(id, req.enseignantId());
    }

    @PostMapping("/{id}/refuser")
    public ConventionResponse refuser(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return conventionService.refuser(id, req.motif());
    }

    @PostMapping("/{id}/annuler")
    public ConventionResponse annuler(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return conventionService.annuler(id, req.motif());
    }

    // ETUDIANT : fichier "fichier" en multipart
    @PostMapping(path = "/{id}/version-signee", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ConventionResponse deposerVersionSignee(@PathVariable Long id, @RequestPart MultipartFile fichier) {
        return conventionService.deposerVersionSignee(id, fichier);
    }

    // ETUDIANT : signature en ligne (ajout), au choix à la place du dépôt ci-dessus
    @PostMapping("/{id}/signer-en-ligne")
    public ConventionResponse signerEnLigne(@PathVariable Long id) {
        return conventionService.signerEnLigne(id);
    }

    @PostMapping("/{id}/avenants")
    public ConventionResponse ajouterAvenant(@PathVariable Long id, @Valid @RequestBody AvenantRequest req) {
        return conventionService.ajouterAvenant(id, req);
    }
}
