package ma.ensa.backend.suivi;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** F5.1, RG31, RG32 : désigne l'encadrant pédagogique d'un stage (à la validation de la convention, ou pour le remplacer). */
@Service
public class AffectationService {

    private final AffectationRepository affectationRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ParametreService parametreService;
    private final NotificationService notificationService;
    private final HistoriqueService historiqueService;

    public AffectationService(AffectationRepository affectationRepository, UtilisateurRepository utilisateurRepository,
            ParametreService parametreService, NotificationService notificationService, HistoriqueService historiqueService) {
        this.affectationRepository = affectationRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.parametreService = parametreService;
        this.notificationService = notificationService;
        this.historiqueService = historiqueService;
    }

    /** RG31 : exactement un encadrant, l'affectation est remplacée et jamais doublée. L'enseignant est prévenu. */
    @Transactional
    public Affectation designer(Coordinateur coord, Convention c, Long enseignantId) {
        Enseignant enseignant = utilisateurRepository.findById(enseignantId)
                .filter(u -> u instanceof Enseignant).map(u -> (Enseignant) u)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant " + enseignantId + " introuvable"));
        Affectation a = affectationRepository.findByConventionId(c.getId()).orElseGet(Affectation::new);
        if (a.getId() != null && a.getEnseignant().getId().equals(enseignantId)) return a;
        if (!enseignant.isActif()) throw new BusinessException("Le compte de " + enseignant.getNomComplet() + " est désactivé (RG5)");
        // RG32 : 8 étudiants maximum par enseignant et par année universitaire
        int max = parametreService.entier(ParametreService.MAX_ETUDIANTS_ENCADRANT);
        if (affectationRepository.countByEnseignantIdAndConventionAnneeUniversitaireIdAndConventionStatutNot(enseignantId,
                c.getAnneeUniversitaire().getId(), StatutConvention.ANNULEE) >= max) {
            throw new BusinessException(enseignant.getNomComplet() + " encadre déjà " + max + " étudiants cette année (RG32)");
        }
        a.setConvention(c);
        a.setEnseignant(enseignant);
        a.setDateAffectation(LocalDate.now());
        affectationRepository.save(a);
        String etudiant = c.getCandidature().getEtudiant().getNomComplet();
        notificationService.notifier(enseignant, "AFFECTATION", "Vous encadrez " + etudiant + " (« " + c.getSujet() + " »).");
        historiqueService.tracer(coord, "Affectation d'encadrant", enseignant.getNomComplet() + " encadre " + etudiant);
        return a;
    }
}
