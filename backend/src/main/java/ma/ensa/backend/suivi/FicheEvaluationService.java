package ma.ensa.backend.suivi;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.SignatureService;

/**
 * Ajout hors cahier des charges : fiche d'évaluation en PDF, créée dès que l'entreprise enregistre l'évaluation du tuteur.
 * Un stage évalué avant cet ajout reçoit sa fiche à la première ouverture : rien à ressaisir.
 */
@Service
public class FicheEvaluationService {

    private static final String TITRE = "Pour l'entreprise";

    private final FicheEvaluationRepository ficheRepository;
    private final FicheEvaluationPdfService pdfService;
    private final EvaluationTuteurRepository evaluationRepository;
    private final AffectationRepository affectationRepository;
    private final ConventionService conventionService;
    private final AuthenticiteService authenticiteService;
    private final SignatureService signatureService;

    public FicheEvaluationService(FicheEvaluationRepository ficheRepository, FicheEvaluationPdfService pdfService,
            EvaluationTuteurRepository evaluationRepository, AffectationRepository affectationRepository,
            ConventionService conventionService, AuthenticiteService authenticiteService, SignatureService signatureService) {
        this.ficheRepository = ficheRepository;
        this.pdfService = pdfService;
        this.evaluationRepository = evaluationRepository;
        this.affectationRepository = affectationRepository;
        this.conventionService = conventionService;
        this.authenticiteService = authenticiteService;
        this.signatureService = signatureService;
    }

    /**
     * Crée la fiche : la version à imprimer, et la version signée si l'entreprise a sa signature et son cachet.
     * @param jourSignature jour écrit sous la signature (null si la fiche est créée après l'évaluation)
     */
    @Transactional
    public FicheEvaluation emettre(EvaluationTuteur e, LocalDate jourSignature) {
        var verification = authenticiteService.nouvelleVerification();
        var modele = signatureService.entreprise(TITRE, e.getConvention().getCandidature().getOffre().getEntreprise(), null);
        byte[] vierge = pdfService.generer(e, encadrant(e), verification, Signataire.aLaMain(TITRE, modele.nom(), true));
        FicheEvaluation f = new FicheEvaluation();
        f.setConvention(e.getConvention());
        f.setCode(verification.code());
        f.setEmpreinteVierge(AuthenticiteService.empreinte(vierge));
        f.setPdfVierge(Fichiers.vierge(nom(e), vierge));
        signer(f, e, jourSignature);
        return ficheRepository.saveAndFlush(f);
    }

    /** Étudiant concerné, entreprise, coordinateur de la filière, encadrant ou jury : mêmes droits que la convention (RG6). */
    @Transactional
    public Fichier pdf(Long conventionId, boolean vierge) {
        conventionService.detail(conventionId); // refuse l'accès si la convention n'est pas visible
        EvaluationTuteur e = evaluationRepository.findByConventionId(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("La fiche d'évaluation sera disponible quand le tuteur aura évalué ce stage"));
        FicheEvaluation f = ficheRepository.findByConventionId(conventionId).orElseGet(() -> emettre(e, null));
        if (!vierge && f.getPdf() == null) signer(f, e, null); // signature ou cachet ajouté depuis
        return Fichiers.charger(vierge || f.getPdf() == null ? f.getPdfVierge() : f.getPdf());
    }

    /** Même document, même code, avec la signature et le cachet. Sans ces deux images, seule la version à imprimer existe. */
    private void signer(FicheEvaluation f, EvaluationTuteur e, LocalDate jour) {
        var entreprise = e.getConvention().getCandidature().getOffre().getEntreprise();
        if (entreprise.getSignature() == null || entreprise.getCachet() == null) return;
        byte[] pdf = pdfService.generer(e, encadrant(e), authenticiteService.verification(f.getCode()), signatureService.entreprise(TITRE, entreprise, jour));
        f.setEmpreinte(AuthenticiteService.empreinte(pdf));
        f.setPdf(new Fichier(nom(e) + ".pdf", "application/pdf", pdf));
    }

    private Enseignant encadrant(EvaluationTuteur e) {
        return affectationRepository.findByConventionId(e.getConvention().getId()).map(Affectation::getEnseignant).orElse(null);
    }

    private static String nom(EvaluationTuteur e) {
        return "Fiche-evaluation-" + e.getConvention().getNumero();
    }
}
