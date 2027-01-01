package ma.ensa.backend.attestation;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.suivi.Affectation;
import ma.ensa.backend.suivi.AffectationRepository;
import ma.ensa.backend.suivi.EvaluationTuteurRepository;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.SignatureService;

/**
 * Ajout hors cahier des charges : attestation de fin de stage.
 * L'entreprise la délivre une seule fois, après la fin du stage et l'évaluation du stagiaire. L'étudiant est prévenu ;
 * le coordinateur de sa filière la voit directement dans ses conventions (sans notification ni e-mail).
 */
@Service
public class AttestationService {

    private final AttestationRepository attestationRepository;
    private final AttestationPdfService pdfService;
    private final AuthenticiteService authenticiteService;
    private final ConventionService conventionService;
    private final EvaluationTuteurRepository evaluationRepository;
    private final AffectationRepository affectationRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final NotificationService notificationService;
    private final HistoriqueService historiqueService;
    private final SignatureService signatureService;

    public AttestationService(AttestationRepository attestationRepository, AttestationPdfService pdfService,
            AuthenticiteService authenticiteService, ConventionService conventionService,
            EvaluationTuteurRepository evaluationRepository, AffectationRepository affectationRepository,
            UtilisateurCourant utilisateurCourant, NotificationService notificationService,
            HistoriqueService historiqueService, SignatureService signatureService) {
        this.signatureService = signatureService;
        this.attestationRepository = attestationRepository;
        this.pdfService = pdfService;
        this.authenticiteService = authenticiteService;
        this.conventionService = conventionService;
        this.evaluationRepository = evaluationRepository;
        this.affectationRepository = affectationRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.notificationService = notificationService;
        this.historiqueService = historiqueService;
    }

    @Transactional
    public ConventionResponse delivrer(Long conventionId) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Convention c = conventionService.trouver(conventionId);
        if (!c.getCandidature().getOffre().getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Ce stage ne concerne pas votre entreprise (RG6)");
        }
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (c.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("L'attestation se délivre pour un stage dont la convention est signée");
        }
        LocalDate aujourdhui = LocalDate.now();
        if (!aujourdhui.isAfter(c.getDateFin())) {
            throw new BusinessException("L'attestation se délivre après la fin du stage");
        }
        if (evaluationRepository.findByConventionId(conventionId).isEmpty()) {
            throw new BusinessException("Évaluez d'abord le stagiaire : l'attestation se délivre ensuite");
        }
        if (attestationRepository.findByConventionId(conventionId).isPresent()) {
            throw new BusinessException("L'attestation de ce stage est déjà délivrée");
        }
        if (entreprise.getSignature() == null || entreprise.getCachet() == null) {
            throw new BusinessException("Ajoutez d'abord votre signature et votre cachet dans « Profil et tuteurs » : ils figurent sur l'attestation");
        }

        String prefixe = "ATT-" + aujourdhui.getYear() + "-";
        int rang = attestationRepository.findFirstByNumeroStartingWithOrderByNumeroDesc(prefixe)
                .map(a -> Integer.parseInt(a.getNumero().substring(prefixe.length()))).orElse(0) + 1;
        var verification = authenticiteService.nouvelleVerification();
        Attestation a = new Attestation();
        a.setConvention(c);
        a.setNumero(prefixe + String.format("%04d", rang));
        a.setCode(verification.code());
        var encadrant = affectationRepository.findByConventionId(conventionId).map(Affectation::getEnseignant).orElse(null);
        var signature = signatureService.entreprise("Pour l'entreprise", entreprise, aujourdhui);
        byte[] pdf = pdfService.generer(c, a.getNumero(), encadrant, verification, aujourdhui, signature);
        // Seconde version, même numéro et même code, à signer et cacheter à la main
        byte[] vierge = pdfService.generer(c, a.getNumero(), encadrant, verification, aujourdhui,
                Signataire.aLaMain(signature.titre(), signature.nom(), true));
        a.setEmpreinteVierge(AuthenticiteService.empreinte(vierge));
        a.setPdfVierge(Fichiers.vierge(a.getNumero(), vierge));
        a.setEmpreinte(AuthenticiteService.empreinte(pdf));
        a.setPdf(new Fichier(a.getNumero() + ".pdf", "application/pdf", pdf));
        attestationRepository.saveAndFlush(a);

        notificationService.notifier(c.getCandidature().getEtudiant(), "ATTESTATION_DELIVREE", entreprise.getRaisonSociale()
                + " vous a délivré votre attestation de fin de stage. Téléchargez-la dans « Ma convention » ; "
                + "votre coordinateur la voit aussi, vous n'avez pas à la lui envoyer.");
        historiqueService.tracer(entreprise, "Attestation de fin de stage",
                a.getNumero() + " · " + c.getCandidature().getEtudiant().getNomComplet());
        return conventionService.detail(conventionId);
    }

    /** Étudiant concerné, entreprise, coordinateur de la filière, encadrant ou jury : mêmes droits que la convention (RG6). */
    @Transactional(readOnly = true)
    public Fichier pdf(Long conventionId, boolean vierge) {
        conventionService.detail(conventionId); // refuse l'accès si la convention n'est pas visible
        return attestationRepository.findByConventionId(conventionId).map(a -> Fichiers.charger(vierge && a.getPdfVierge() != null ? a.getPdfVierge() : a.getPdf()))
                .orElseThrow(() -> new ResourceNotFoundException("L'attestation de ce stage n'est pas encore délivrée"));
    }
}
