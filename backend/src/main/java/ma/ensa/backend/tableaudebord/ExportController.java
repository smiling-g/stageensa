package ma.ensa.backend.tableaudebord;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import ma.ensa.backend.tableaudebord.ExportService.FichierCsv;

/** F7.4 : exports CSV du coordinateur (rôle COORDINATEUR exigé par SecurityConfig). */
@RestController
@RequestMapping("/api/exports")
public class ExportController {

    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @GetMapping("/etudiants-sans-stage")
    public ResponseEntity<byte[]> etudiantsSansStage(@RequestParam(required = false) Long anneeId) {
        return csv(service.etudiantsSansStage(anneeId));
    }

    @GetMapping("/conventions")
    public ResponseEntity<byte[]> conventions(@RequestParam(required = false) Long anneeId) {
        return csv(service.conventions(anneeId));
    }

    @GetMapping("/soutenances")
    public ResponseEntity<byte[]> soutenances(@RequestParam(required = false) Long anneeId) {
        return csv(service.soutenances(anneeId));
    }

    private static ResponseEntity<byte[]> csv(FichierCsv f) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(f.nom()).build().toString())
                .body(f.contenu());
    }
}
