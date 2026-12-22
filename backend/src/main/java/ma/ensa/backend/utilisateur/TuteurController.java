package ma.ensa.backend.utilisateur;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.utilisateur.dto.TuteurDto;

/** Tuteurs de l'entreprise connectée (désignés ensuite dans les conventions, F4.2). */
@RestController
@RequestMapping("/api/tuteurs")
public class TuteurController {

    private final TuteurEntrepriseRepository tuteurRepository;
    private final UtilisateurCourant utilisateurCourant;

    public TuteurController(TuteurEntrepriseRepository tuteurRepository, UtilisateurCourant utilisateurCourant) {
        this.tuteurRepository = tuteurRepository;
        this.utilisateurCourant = utilisateurCourant;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<TuteurDto> mesTuteurs() {
        return tuteurRepository.findByEntrepriseIdOrderByNom(utilisateurCourant.entreprise().getId())
                .stream().map(TuteurDto::de).toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<TuteurDto> ajouter(@Valid @RequestBody TuteurDto req) {
        TuteurEntreprise t = new TuteurEntreprise();
        t.setEntreprise(utilisateurCourant.entreprise());
        t.setNom(req.nom().trim());
        t.setPrenom(req.prenom());
        t.setEmail(req.email());
        t.setTelephone(req.telephone());
        t.setFonction(req.fonction());
        return ResponseEntity.status(HttpStatus.CREATED).body(TuteurDto.de(tuteurRepository.save(t)));
    }
}
