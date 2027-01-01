package ma.ensa.backend.compte;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;
import ma.ensa.backend.compte.dto.CompteDtos.CompteRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ImportResponse;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceResponse;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.offre.dto.MotifRequest;
import ma.ensa.backend.utilisateur.Role;

/** Gestion des comptes par le coordinateur (rôle COORDINATEUR exigé par SecurityConfig). */
@RestController
@RequestMapping("/api/comptes")
public class CompteController {

    private final CompteService compteService;

    public CompteController(CompteService compteService) {
        this.compteService = compteService;
    }

    @GetMapping
    public List<UtilisateurResponse> lister(@RequestParam(required = false) Role role, @RequestParam(required = false) Long anneeId) {
        return compteService.lister(role, anneeId);
    }

    @GetMapping("/{id}")
    public UtilisateurResponse detail(@PathVariable Long id) {
        return compteService.detail(id);
    }

    @PostMapping("/enseignants")
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurResponse creerEnseignant(@Valid @RequestBody CompteRequest req) {
        return compteService.creerEnseignant(req);
    }

    @PostMapping("/coordinateurs")
    @ResponseStatus(HttpStatus.CREATED)
    public UtilisateurResponse creerCoordinateur(@Valid @RequestBody CompteRequest req) {
        return compteService.creerCoordinateur(req);
    }

    @GetMapping("/entreprises/en-attente")
    public List<UtilisateurResponse> entreprisesEnAttente() {
        return compteService.entreprisesEnAttente();
    }

    @PostMapping("/entreprises/{id}/valider")
    public UtilisateurResponse validerEntreprise(@PathVariable Long id) {
        return compteService.validerEntreprise(id);
    }

    @PostMapping("/entreprises/{id}/refuser")
    public UtilisateurResponse refuserEntreprise(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return compteService.refuserEntreprise(id, req.motif());
    }

    @PostMapping("/{id}/activer")
    public UtilisateurResponse activer(@PathVariable Long id) {
        return compteService.changerActivation(id, true);
    }

    @PostMapping("/{id}/desactiver")
    public UtilisateurResponse desactiver(@PathVariable Long id) {
        return compteService.changerActivation(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        compteService.supprimer(id);
    }

    @GetMapping("/liste-ecole")
    public List<ReferenceResponse> listeEcole(@RequestParam(required = false) Long anneeId) {
        return compteService.listeEcole(anneeId);
    }

    @PostMapping(path = "/liste-ecole", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResponse importerListe(@RequestPart MultipartFile fichier) {
        return compteService.importerListe(fichier);
    }

    // F1.1 : ajout, correction et retrait d'un étudiant de la liste, un par un
    @PostMapping("/liste-ecole/etudiants")
    @ResponseStatus(HttpStatus.CREATED)
    public ReferenceResponse ajouterALaListe(@Valid @RequestBody ReferenceRequest req) {
        return compteService.ajouterALaListe(req);
    }

    @PutMapping("/liste-ecole/etudiants/{id}")
    public ReferenceResponse modifierDansLaListe(@PathVariable Long id, @Valid @RequestBody ReferenceRequest req) {
        return compteService.modifierDansLaListe(id, req);
    }

    @DeleteMapping("/liste-ecole/etudiants/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerDeLaListe(@PathVariable Long id) {
        compteService.retirerDeLaListe(id);
    }
}
