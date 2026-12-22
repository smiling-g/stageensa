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
import ma.ensa.backend.compte.dto.CompteDtos.MotDePasseOublieRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ReinitialisationRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceResponse;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.compte.dto.CompteDtos.VerifierEtudiantRequest;

/** Routes publiques d'authentification (sauf /moi). */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final ProfilService profilService;

    private final MotDePasseOublieService motDePasseOublieService;

    public AuthController(AuthService authService, ProfilService profilService, MotDePasseOublieService motDePasseOublieService) {
        this.authService = authService;
        this.profilService = profilService;
        this.motDePasseOublieService = motDePasseOublieService;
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

    /** Mot de passe oublié : même réponse que le compte existe ou non. */
    @PostMapping("/mot-de-passe-oublie")
    public java.util.Map<String, String> motDePasseOublie(@Valid @RequestBody MotDePasseOublieRequest req) {
        motDePasseOublieService.demander(req.email());
        return java.util.Map.of("message", "Si un compte actif correspond à cette adresse, un e-mail avec un lien vient d'être envoyé.");
    }

    @PostMapping("/reinitialiser-mot-de-passe")
    public java.util.Map<String, String> reinitialiser(@Valid @RequestBody ReinitialisationRequest req) {
        motDePasseOublieService.reinitialiser(req.jeton(), req.motDePasse());
        return java.util.Map.of("message", "Mot de passe modifié : vous pouvez vous connecter.");
    }
}
