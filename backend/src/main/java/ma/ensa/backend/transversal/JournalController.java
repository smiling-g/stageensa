package ma.ensa.backend.transversal;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import ma.ensa.backend.securite.UtilisateurCourant;

/** F7.5 : journal des actions importantes, consultable par le coordinateur (300 dernières). */
@RestController
@RequestMapping("/api/journal")
public class JournalController {

    public record JournalResponse(Long id, LocalDateTime dateHeure, String auteur, String roleAuteur, String action, String details) {
        static JournalResponse de(JournalAction j) {
            return new JournalResponse(j.getId(), j.getDateHeure(), j.getAuteur(), j.getRoleAuteur(), j.getAction(), j.getDetails());
        }
    }

    private final JournalActionRepository journalRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final ma.ensa.backend.referentiel.AnneeUniversitaireRepository anneeRepository;

    public JournalController(JournalActionRepository journalRepository, UtilisateurCourant utilisateurCourant,
            ma.ensa.backend.referentiel.AnneeUniversitaireRepository anneeRepository) {
        this.anneeRepository = anneeRepository;
        this.journalRepository = journalRepository;
        this.utilisateurCourant = utilisateurCourant;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<JournalResponse> journal(@RequestParam(required = false) String recherche, @RequestParam(required = false) Long anneeId) {
        utilisateurCourant.coordinateur();
        String q = recherche == null ? "" : recherche.trim().toLowerCase();
        List<JournalAction> lignes;
        if (anneeId == null) {
            lignes = journalRepository.findTop300ByOrderByDateHeureDesc();
        } else {
            var p = anneeRepository.periode(anneeId);
            lignes = journalRepository.findTop300ByDateHeureGreaterThanEqualAndDateHeureLessThanOrderByDateHeureDesc(p.debut(), p.fin());
        }
        return lignes.stream()
                .filter(j -> q.isEmpty() || (j.getAuteur() + " " + j.getAction() + " " + j.getDetails()).toLowerCase().contains(q))
                .map(JournalResponse::de).toList();
    }
}
