package ma.ensa.backend.taches;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import ma.ensa.backend.candidature.CandidatureService;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.suivi.SuiviService;

/**
 * Tâches automatiques du système (acteur « Système » des cas d'utilisation) :
 * RG13 clôture des offres échues, RG22 expiration des acceptations, RG28 alerte convention, RG33 rappel des rapports.
 * Exécutées chaque nuit à 2 h, et à la demande par le coordinateur.
 */
@Service
@EnableScheduling
public class TachesPlanifiees {

    private static final Logger LOG = LoggerFactory.getLogger(TachesPlanifiees.class);

    private final OffreService offreService;
    private final CandidatureService candidatureService;
    private final ConventionService conventionService;
    private final SuiviService suiviService;

    public TachesPlanifiees(OffreService offreService, CandidatureService candidatureService,
            ConventionService conventionService, SuiviService suiviService) {
        this.offreService = offreService;
        this.candidatureService = candidatureService;
        this.conventionService = conventionService;
        this.suiviService = suiviService;
    }

    @Scheduled(cron = "0 0 2 * * *")
    public void nuit() {
        LOG.info("Tâches automatiques : {}", executer());
    }

    /** Lance les quatre tâches et renvoie le nombre d'éléments traités par chacune. */
    public Map<String, Integer> executer() {
        Map<String, Integer> resultat = new LinkedHashMap<>();
        resultat.put("offresCloturees (RG13)", offreService.cloturerOffresEchues());
        resultat.put("acceptationsExpirees (RG22)", candidatureService.expirerAcceptations());
        resultat.put("alertesConvention (RG28)", conventionService.alerterNonSignees());
        resultat.put("rappelsRapport (RG33)", suiviService.rappelerRapportsEnRetard());
        return resultat;
    }
}
