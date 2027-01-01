package ma.ensa.backend.utilisateur;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import ma.ensa.backend.utilisateur.dto.TuteurDto;

/** Tuteurs de l'entreprise connectée (désignés ensuite dans les conventions, F4.2). Les règles sont dans TuteurService. */
@RestController
@RequestMapping("/api/tuteurs")
public class TuteurController {

    private final TuteurService tuteurService;

    public TuteurController(TuteurService tuteurService) {
        this.tuteurService = tuteurService;
    }

    @GetMapping
    public List<TuteurDto> mesTuteurs() {
        return tuteurService.mesTuteurs();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TuteurDto ajouter(@Valid @RequestBody TuteurDto req) {
        return tuteurService.ajouter(req);
    }

    @PutMapping("/{id}")
    public TuteurDto modifier(@PathVariable Long id, @Valid @RequestBody TuteurDto req) {
        return tuteurService.modifier(id, req);
    }

    @DeleteMapping("/{id}")
    public TuteurService.SuppressionResponse supprimer(@PathVariable Long id) {
        return tuteurService.supprimer(id);
    }
}
