package ma.ensa.backend.compte;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.compte.dto.CompteDtos.MotDePasseRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ProfilEntrepriseRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ProfilEtudiantRequest;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.utilisateur.SignatureService;

@RestController
@RequestMapping("/api/profil")
public class ProfilController {

    private final ProfilService profilService;
    private final SignatureService signatureService;

    public ProfilController(ProfilService profilService, SignatureService signatureService) {
        this.signatureService = signatureService;
        this.profilService = profilService;
    }

    @GetMapping
    public UtilisateurResponse profil() {
        return profilService.profil();
    }

    @PutMapping("/etudiant")
    public UtilisateurResponse modifierEtudiant(@RequestBody ProfilEtudiantRequest req) {
        return profilService.modifierEtudiant(req);
    }

    @PostMapping(path = "/cv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UtilisateurResponse deposerCv(@RequestPart MultipartFile fichier) {
        return profilService.deposerCv(fichier);
    }

    @GetMapping("/cv")
    public ResponseEntity<byte[]> cv() {
        return Fichiers.telecharger(profilService.cv());
    }

    @PostMapping(path = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UtilisateurResponse deposerLogo(@RequestPart MultipartFile fichier) {
        return profilService.deposerLogo(fichier);
    }

    @GetMapping("/logo")
    public ResponseEntity<byte[]> logo() {
        return Fichiers.afficher(profilService.logo());
    }

    @DeleteMapping("/logo")
    public UtilisateurResponse supprimerLogo() {
        return profilService.supprimerLogo();
    }

    // ENTREPRISE, ENSEIGNANT, COORDINATEUR : images placées sur les PDF qu'ils signent
    @PostMapping(path = "/signature", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UtilisateurResponse deposerSignature(@RequestPart MultipartFile fichier) {
        return signatureService.deposer(SignatureService.Image.SIGNATURE, fichier);
    }

    @GetMapping("/signature")
    public ResponseEntity<byte[]> signature() {
        return Fichiers.afficher(signatureService.image(SignatureService.Image.SIGNATURE));
    }

    @DeleteMapping("/signature")
    public UtilisateurResponse retirerSignature() {
        return signatureService.retirer(SignatureService.Image.SIGNATURE);
    }

    // ENTREPRISE, COORDINATEUR (cachet de l'école)
    @PostMapping(path = "/cachet", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UtilisateurResponse deposerCachet(@RequestPart MultipartFile fichier) {
        return signatureService.deposer(SignatureService.Image.CACHET, fichier);
    }

    @GetMapping("/cachet")
    public ResponseEntity<byte[]> cachet() {
        return Fichiers.afficher(signatureService.image(SignatureService.Image.CACHET));
    }

    @DeleteMapping("/cachet")
    public UtilisateurResponse retirerCachet() {
        return signatureService.retirer(SignatureService.Image.CACHET);
    }

    @PutMapping("/entreprise")
    public UtilisateurResponse modifierEntreprise(@Valid @RequestBody ProfilEntrepriseRequest req) {
        return profilService.modifierEntreprise(req);
    }

    @PutMapping("/mot-de-passe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changerMotDePasse(@Valid @RequestBody MotDePasseRequest req) {
        profilService.changerMotDePasse(req);
    }
}
