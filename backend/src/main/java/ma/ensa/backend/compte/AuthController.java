package ma.ensa.backend.compte;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.ensa.backend.compte.dto.CompteDtos.ConnexionRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ConnexionResponse;
import ma.ensa.backend.compte.dto.CompteDtos.InscriptionEntrepriseRequest;
import ma.ensa.backend.compte.dto.CompteDtos.InscriptionEtudiantRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceResponse;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.compte.dto.CompteDtos.VerifierEtudiantRequest;

/** Routes publiques d'authentification (sauf /moi). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final ProfilService profilService;

    public AuthController(AuthService authService, ProfilService profilService) {
        this.authService = authService;
        this.profilService = profilService;
    }

    @PostMapping("/connexion")
    public ConnexionResponse connexion(@Valid @RequestBody ConnexionRequest req) {
        return authService.connexion(req);
    }

    @PostMapping("/verifier-etudiant")
    public ReferenceResponse verifierEtudiant(@Valid @RequestBody VerifierEtudiantRequest req) {
        return authService.verifierEtudiant(req.numeroEtudiant(), req.email());
    }

    @PostMapping("/inscription/etudiant")
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurResponse inscrireEtudiant(@Valid @RequestBody InscriptionEtudiantRequest req) {
        return authService.inscrireEtudiant(req);
    }

    @PostMapping("/inscription/entreprise")
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurResponse inscrireEntreprise(@Valid @RequestBody InscriptionEntrepriseRequest req) {
        return authService.inscrireEntreprise(req);
    }

    /** Compte connecté (jeton requis). */
    @GetMapping("/moi")
    public UtilisateurResponse moi() {
        return profilService.profil();
    }
}
