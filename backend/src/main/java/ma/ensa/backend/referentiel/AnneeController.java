package ma.ensa.backend.referentiel;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.referentiel.dto.AnneeDto;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.utilisateur.Coordinateur;

/** RG48 : le coordinateur ouvre une nouvelle année et clôture l'ancienne (archivée, lecture seule). */
@RestController
@RequestMapping("/api/annees")
public class AnneeController {

    public record AnneeRequest(@NotBlank String libelle, @NotNull LocalDate dateDebut, @NotNull LocalDate dateFin) {
    }

    private final AnneeUniversitaireRepository anneeRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final HistoriqueService historiqueService;

    public AnneeController(AnneeUniversitaireRepository anneeRepository, UtilisateurCourant utilisateurCourant,
            HistoriqueService historiqueService) {
        this.anneeRepository = anneeRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.historiqueService = historiqueService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AnneeDto creer(@Valid @RequestBody AnneeRequest req) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        if (!req.dateFin().isAfter(req.dateDebut())) {
            throw new BusinessException("La date de fin doit être après la date de début");
        }
        if (anneeRepository.findAll().stream().anyMatch(a -> a.getLibelle().equalsIgnoreCase(req.libelle().trim()))) {
            throw new BusinessException("L'année " + req.libelle() + " existe déjà");
        }
        AnneeUniversitaire a = anneeRepository.save(new AnneeUniversitaire(req.libelle().trim(), req.dateDebut(), req.dateFin()));
        historiqueService.tracer(coord, "Ouverture d'année", a.getLibelle());
        return AnneeDto.de(a);
    }

    /** RG48 : à la clôture, les données de l'année sont archivées et restent consultables en lecture seule. */
    @PostMapping("/{id}/cloturer")
    @Transactional
    public AnneeDto cloturer(@PathVariable Long id) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        if (coord.getFiliere() != null) {
            throw new BusinessException("Seul le coordinateur général (sans filière) peut clôturer une année : elle concerne toutes les filières");
        }
        AnneeUniversitaire a = anneeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Année " + id + " introuvable"));
        a.verifierOuverte();
        boolean autreOuverte = anneeRepository.findAll().stream().anyMatch(x -> !x.isCloturee() && !x.getId().equals(id));
        if (!autreOuverte) {
            throw new BusinessException("Ouvrez d'abord la nouvelle année universitaire avant de clôturer " + a.getLibelle());
        }
        a.setCloturee(true);
        historiqueService.tracer(coord, "Clôture d'année (RG48)", a.getLibelle() + " archivée en lecture seule");
        return AnneeDto.de(a);
    }
}
