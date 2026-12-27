package ma.ensa.backend.authenticite;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.authenticite.dto.VerificationResponse;

/** Page publique « Vérifier un document » : accessible sans compte (QR code scanné par une entreprise, un jury...). */
@RestController
@RequestMapping("/api/public/verification")
public class VerificationController {

    private final AuthenticiteService authenticiteService;

    public VerificationController(AuthenticiteService authenticiteService) {
        this.authenticiteService = authenticiteService;
    }

    @GetMapping("/{code}")
    public VerificationResponse parCode(@PathVariable String code) {
        return authenticiteService.verifierCode(code);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public VerificationResponse parFichier(@RequestParam(value = "fichier", required = false) MultipartFile fichier) {
        return authenticiteService.verifierFichier(fichier);
    }
}
