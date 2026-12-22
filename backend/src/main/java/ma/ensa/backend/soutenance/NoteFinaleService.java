package ma.ensa.backend.soutenance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import org.springframework.stereotype.Service;

import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.transversal.ParametreService;

/**
 * F6.5, RG41, RG42 : calcul de la note finale, de l'admission et de la mention.
 * PFE : ponderation jury (60 %) + ponderation tuteur (40 %). Autres stages : évaluation du tuteur seule.
 */
@Service
public class NoteFinaleService {

    private final ParametreService parametreService;

    public NoteFinaleService(ParametreService parametreService) {
        this.parametreService = parametreService;
    }

    /** Moyenne des notes du jury, ou null si les trois notes ne sont pas encore saisies. */
    public Double moyenneJury(Soutenance s) {
        if (s == null || s.getJury() == null || s.getJury().getMembres().isEmpty()
                || s.getJury().getMembres().stream().map(MembreJury::getNote).anyMatch(Objects::isNull)) {
            return null;
        }
        return arrondir(s.getJury().getMembres().stream().mapToDouble(MembreJury::getNote).average().orElse(0));
    }

    /** Met à jour noteFinale, admis et mention de la convention si toutes les notes nécessaires existent. */
    public void calculer(Convention c, EvaluationTuteur evaluation, Soutenance soutenance) {
        if (evaluation == null) return;
        double tuteur = evaluation.calculerMoyenne();
        double finale;
        if (c.getCandidature().getOffre().getType() == TypeOffre.PFE) {
            Double jury = moyenneJury(soutenance);
            if (jury == null) return;
            int pJury = parametreService.entier(ParametreService.PONDERATION_JURY);
            int pTuteur = parametreService.entier(ParametreService.PONDERATION_TUTEUR);
            finale = (pJury * jury + pTuteur * tuteur) / (pJury + pTuteur);
        } else {
            finale = tuteur;
        }
        finale = arrondir(finale);
        c.setNoteFinale(finale);
        boolean admis = finale >= parametreService.entier(ParametreService.NOTE_ADMISSION);
        c.setAdmis(admis);
        c.setMention(admis ? mention(finale) : null);
    }

    // RG42, RG46 : passable [10,12[, assez bien [12,14[, bien [14,16[, très bien >= 16 (seuils dans la table de paramètres)
    private Mention mention(double note) {
        if (note >= parametreService.entier(ParametreService.MENTION_TRES_BIEN)) return Mention.TRES_BIEN;
        if (note >= parametreService.entier(ParametreService.MENTION_BIEN)) return Mention.BIEN;
        if (note >= parametreService.entier(ParametreService.MENTION_ASSEZ_BIEN)) return Mention.ASSEZ_BIEN;
        return Mention.PASSABLE;
    }

    private static double arrondir(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
