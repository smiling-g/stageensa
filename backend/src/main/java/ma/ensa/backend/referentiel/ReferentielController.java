package ma.ensa.backend.referentiel;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ma.ensa.backend.referentiel.dto.AnneeDto;
import ma.ensa.backend.referentiel.dto.CompetenceDto;
import ma.ensa.backend.referentiel.dto.FiliereDto;

/** Listes de référence pour les formulaires du front (lecture seule, sans règle de gestion). */
@RestController
@RequestMapping("/api/referentiel")
@Transactional(readOnly = true)
public class ReferentielController {

    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;
    private final AnneeUniversitaireRepository anneeRepository;

    public ReferentielController(FiliereRepository filiereRepository, CompetenceRepository competenceRepository,
            AnneeUniversitaireRepository anneeRepository) {
        this.filiereRepository = filiereRepository;
        this.competenceRepository = competenceRepository;
        this.anneeRepository = anneeRepository;
    }

    @GetMapping("/filieres")
    public List<FiliereDto> filieres() {
        return filiereRepository.findAll(Sort.by("nom")).stream().map(FiliereDto::de).toList();
    }

    @GetMapping("/competences")
    public List<CompetenceDto> competences() {
        return competenceRepository.findAll(Sort.by("nom")).stream().map(CompetenceDto::de).toList();
    }

    @GetMapping("/annees")
    public List<AnneeDto> annees() {
        return anneeRepository.findAll(Sort.by(Sort.Direction.DESC, "dateDebut")).stream().map(AnneeDto::de).toList();
    }
}
