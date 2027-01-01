package ma.ensa.backend.favori;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.OffreRepository;
import ma.ensa.backend.offre.dto.OffreResponse;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.utilisateur.Etudiant;

/**
 * Valeur ajoutée : offres favorites de l'étudiant connecté (chaque étudiant ne voit que les siennes, RG6).
 */
@RestController
@RequestMapping("/api/favoris")
public class FavoriController {

    private final OffreFavoriteRepository favoriRepository;
    private final OffreRepository offreRepository;
    private final UtilisateurCourant utilisateurCourant;

    public FavoriController(OffreFavoriteRepository favoriRepository, OffreRepository offreRepository,
            UtilisateurCourant utilisateurCourant) {
        this.favoriRepository = favoriRepository;
        this.offreRepository = offreRepository;
        this.utilisateurCourant = utilisateurCourant;
    }

    /** Les offres favorites, la plus récente d'abord (une offre clôturée reste listée, avec son statut). */
    @GetMapping
    @Transactional(readOnly = true)
    public List<OffreResponse> liste() {
        Etudiant e = utilisateurCourant.etudiant();
        return favoriRepository.findByEtudiantIdOrderByDateAjoutDesc(e.getId()).stream()
                .map(f -> OffreResponse.de(f.getOffre())).toList();
    }

    @GetMapping("/ids")
    @Transactional(readOnly = true)
    public List<Long> ids() {
        Etudiant e = utilisateurCourant.etudiant();
        return favoriRepository.findByEtudiantIdOrderByDateAjoutDesc(e.getId()).stream()
                .map(f -> f.getOffre().getId()).toList();
    }

    @PostMapping("/{offreId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void ajouter(@PathVariable Long offreId) {
        Etudiant e = utilisateurCourant.etudiant();
        if (favoriRepository.findByEtudiantIdAndOffreId(e.getId(), offreId).isPresent()) {
            return;
        }
        Offre o = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre " + offreId + " introuvable"));
        // Seules les offres que l'étudiant peut voir (RG11) peuvent être mises en favori
        if (!o.estVisiblePour(e)) {
            throw new BusinessException("Seule une offre publiée pour votre filière et votre année, et encore ouverte, peut être ajoutée aux favoris (RG11)");
        }
        favoriRepository.save(new OffreFavorite(e, o));
    }

    @DeleteMapping("/{offreId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void retirer(@PathVariable Long offreId) {
        Etudiant e = utilisateurCourant.etudiant();
        favoriRepository.findByEtudiantIdAndOffreId(e.getId(), offreId).ifPresent(favoriRepository::delete);
    }
}
