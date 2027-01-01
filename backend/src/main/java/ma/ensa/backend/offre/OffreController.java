package ma.ensa.backend.offre;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.ensa.backend.commun.PageResponse;
import ma.ensa.backend.offre.dto.MotifRequest;
import ma.ensa.backend.offre.dto.OffreRequest;
import ma.ensa.backend.offre.dto.OffreResponse;

/** API du module 2. Aucune règle ici : tout est dans OffreService. */
@RestController
@RequestMapping("/api/offres")
public class OffreController {

    private final OffreService offreService;

    public OffreController(OffreService offreService) {
        this.offreService = offreService;
    }

    // F2.4 : catalogue (étudiants)
    @GetMapping
    public PageResponse<OffreResponse> catalogue(
            @RequestParam(required = false) TypeOffre type,
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) Long entrepriseId,
            @RequestParam(required = false) Long competenceId,
            @RequestParam(required = false) Long filiereId,
            @RequestParam(required = false) Integer duree,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean parCompatibilite,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int taille) {
        return offreService.catalogue(type, ville, entrepriseId, competenceId, filiereId, duree, q, parCompatibilite, page, taille);
    }

    // F2.4 : liste du filtre par entreprise
    @GetMapping("/entreprises")
    public List<OffreResponse.EntrepriseResume> entreprises() {
        return offreService.entreprisesDuCatalogue();
    }

    // Valeur ajoutée : « Recommandé pour vous » (étudiant), selon ses compétences
    @GetMapping("/recommandees")
    public List<ma.ensa.backend.offre.dto.RecommandationResponse> recommandees(@RequestParam(defaultValue = "3") int nombre) {
        return offreService.recommandees(nombre);
    }

    @GetMapping("/{id}")
    public OffreResponse detail(@PathVariable Long id) {
        return offreService.detail(id);
    }

    // ENTREPRISE
    @GetMapping("/mes-offres")
    public List<OffreResponse> mesOffres() {
        return offreService.mesOffres();
    }

    // COORDINATEUR
    @GetMapping("/en-attente")
    public List<OffreResponse> enAttente() {
        return offreService.enAttente();
    }

    @GetMapping("/suivi")
    public List<OffreResponse> suivi() {
        return offreService.suivi();
    }

    @PostMapping
    public ResponseEntity<OffreResponse> creer(@Valid @RequestBody OffreRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(offreService.creer(req));
    }

    @PutMapping("/{id}")
    public OffreResponse modifier(@PathVariable Long id, @Valid @RequestBody OffreRequest req) {
        return offreService.modifier(id, req);
    }

    // 204 si supprimée, 200 avec l'offre si clôturée (RG14)
    @DeleteMapping("/{id}")
    public ResponseEntity<OffreResponse> supprimer(@PathVariable Long id) {
        OffreResponse cloturee = offreService.supprimer(id);
        return cloturee == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(cloturee);
    }

    @PostMapping("/{id}/soumettre")
    public OffreResponse soumettre(@PathVariable Long id) {
        return offreService.soumettre(id);
    }

    @PostMapping("/{id}/corriger")
    public OffreResponse corriger(@PathVariable Long id) {
        return offreService.corriger(id);
    }

    @PostMapping("/{id}/cloturer")
    public OffreResponse cloturer(@PathVariable Long id) {
        return offreService.cloturer(id);
    }

    @PostMapping("/{id}/valider")
    public OffreResponse valider(@PathVariable Long id) {
        return offreService.valider(id);
    }

    @PostMapping("/{id}/refuser")
    public OffreResponse refuser(@PathVariable Long id, @Valid @RequestBody MotifRequest req) {
        return offreService.refuser(id, req.motif());
    }
}
