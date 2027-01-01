package ma.ensa.backend.convention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.attestation.AttestationRepository;
import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Dates;
import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.authenticite.TypeDocument;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.dto.AvenantRequest;
import ma.ensa.backend.convention.dto.ConventionRequest;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.SoutenanceRepository;
import ma.ensa.backend.suivi.Affectation;
import ma.ensa.backend.suivi.AffectationRepository;
import ma.ensa.backend.suivi.AffectationService;
import ma.ensa.backend.suivi.EvaluationTuteurRepository;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.SignatureService;
import ma.ensa.backend.utilisateur.TuteurEntreprise;
import ma.ensa.backend.utilisateur.TuteurEntrepriseRepository;
import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * Module 4 : conventions de stage (F4.1 à F4.5).
 * Cycle (RG26, diagramme D5) : BROUILLON -> A_VALIDER -> VALIDEE -> SIGNEE, + REFUSEE (motif) et ANNULEE (avant signature).
 * Précisions ajoutées au sujet : l'encadrant est choisi à la validation ; une convention refusée est corrigée par
 * l'entreprise (REFUSEE -> BROUILLON) ; le coordinateur vérifie le fichier signé avant le statut SIGNEE.
 */
@Service
public class ConventionService {

    private static final long TAILLE_MAX_SIGNEE = 10L * 1024 * 1024;

    private final ConventionRepository conventionRepository;
    private final TuteurEntrepriseRepository tuteurRepository;
    private final ConventionPdfService pdfService;
    private final UtilisateurCourant utilisateurCourant;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;
    private final ParametreService parametreService;
    private final AffectationRepository affectationRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final AuthenticiteService authenticiteService;
    private final AffectationService affectationService;
    private final EvaluationTuteurRepository evaluationRepository;
    private final AttestationRepository attestationRepository;
    private final SignatureService signatureService;

    public ConventionService(ConventionRepository conventionRepository, TuteurEntrepriseRepository tuteurRepository,
            ConventionPdfService pdfService, UtilisateurCourant utilisateurCourant,
            HistoriqueService historiqueService, NotificationService notificationService,
            ParametreService parametreService, AffectationRepository affectationRepository,
            SoutenanceRepository soutenanceRepository, AuthenticiteService authenticiteService,
            AffectationService affectationService, EvaluationTuteurRepository evaluationRepository,
            AttestationRepository attestationRepository,
            SignatureService signatureService) {
        this.signatureService = signatureService;
        this.attestationRepository = attestationRepository;
        this.affectationService = affectationService;
        this.evaluationRepository = evaluationRepository;
        this.conventionRepository = conventionRepository;
        this.tuteurRepository = tuteurRepository;
        this.pdfService = pdfService;
        this.utilisateurCourant = utilisateurCourant;
        this.historiqueService = historiqueService;
        this.notificationService = notificationService;
        this.parametreService = parametreService;
        this.affectationRepository = affectationRepository;
        this.soutenanceRepository = soutenanceRepository;
        this.authenticiteService = authenticiteService;
    }

    // ===================== Système =====================

    /** F4.1, RG24 : convention créée à la confirmation, pré-remplie depuis l'offre. Une seule par candidature. */
    @Transactional
    public Convention creerDepuis(Candidature candidature) {
        if (conventionRepository.findByCandidatureId(candidature.getId()).isPresent()) {
            throw new BusinessException("Une convention existe déjà pour cette candidature (RG24)");
        }
        var offre = candidature.getOffre();
        Convention c = new Convention();
        c.setCandidature(candidature);
        c.setAnneeUniversitaire(offre.getAnneeUniversitaire());
        c.setDateDebut(offre.getDateDebut());
        c.setDateFin(offre.getDateFin());
        c.setSujet(offre.getTitre());
        c.setMissions(offre.getDescription());
        return conventionRepository.save(c);
    }

    // ===================== Entreprise =====================

    /** F4.2 : l'entreprise complète la convention (tuteur, sujet, missions, période, gratification). */
    @Transactional
    public ConventionResponse completer(Long id, ConventionRequest req) {
        Convention c = conventionDeLEntreprise(id);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (c.getStatut() == StatutConvention.SIGNEE) {
            throw new BusinessException("Une convention signée n'est plus modifiable : passez par un avenant (RG29)");
        }
        verifierStatut(c, StatutConvention.BROUILLON, "complétée");
        if (req.tuteurId() != null) {
            TuteurEntreprise t = tuteurRepository.findById(req.tuteurId())
                    .orElseThrow(() -> new ResourceNotFoundException("Tuteur introuvable"));
            if (!t.getEntreprise().getId().equals(c.getCandidature().getOffre().getEntreprise().getId())) {
                throw new AccesRefuseException("Ce tuteur n'appartient pas à votre entreprise (RG6)");
            }
            if (t.estArchive()) throw new BusinessException("Ce tuteur n'est plus dans votre liste : choisissez-en un autre");
            c.setTuteur(t);
        }
        if (req.dateDebut() != null) c.setDateDebut(req.dateDebut());
        if (req.dateFin() != null) c.setDateFin(req.dateFin());
        if (req.sujet() != null) c.setSujet(req.sujet().trim());
        if (req.missions() != null) c.setMissions(req.missions().trim());
        c.setGratificationMensuelle(req.gratificationMensuelle());
        return reponse(c);
    }

    /** Après un refus, l'entreprise corrige la convention et la renvoie : REFUSEE -> BROUILLON. L'étudiant garde son stage. */
    @Transactional
    public ConventionResponse corriger(Long id) {
        Convention c = conventionDeLEntreprise(id);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, StatutConvention.REFUSEE, "corrigée");
        c.setStatut(StatutConvention.BROUILLON);
        return reponse(c);
    }

    /** RG25, RG26 : BROUILLON -> A_VALIDER si la convention est complète. */
    @Transactional
    public ConventionResponse soumettre(Long id) {
        Convention c = conventionDeLEntreprise(id);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, StatutConvention.BROUILLON, "soumise");
        // RG25 : étudiant, entreprise (déjà liés), tuteur, période, sujet et missions
        if (c.getTuteur() == null) throw new BusinessException("Désignez un tuteur en entreprise (RG25)");
        if (c.getDateDebut() == null || c.getDateFin() == null || !c.getDateFin().isAfter(c.getDateDebut())) {
            throw new BusinessException("La période du stage est incomplète ou incohérente (RG25)");
        }
        if (vide(c.getSujet()) || vide(c.getMissions())) {
            throw new BusinessException("Le sujet et les missions sont obligatoires (RG25)");
        }
        // RG25 : gratification strictement positive si elle est prévue
        if (c.getGratificationMensuelle() != null && c.getGratificationMensuelle().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Le montant mensuel de la gratification doit être strictement positif (RG25)");
        }
        c.setStatut(StatutConvention.A_VALIDER);
        notificationService.notifierCoordinateurs(c.getCandidature().getEtudiant().getFiliere(), "CONVENTION_A_VALIDER",
                "La convention de " + c.getCandidature().getEtudiant().getNomComplet() + " est à valider.");
        historiqueService.tracer(utilisateurCourant.get(), "Soumission de convention", "Convention n° " + c.getId() + " envoyée au coordinateur");
        return reponse(c);
    }

    // ===================== Coordinateur =====================

    /** F4.3, F4.4, F5.1, RG27, RG30, RG31 : A_VALIDER -> VALIDEE, encadrant désigné, numéro CONV-ANNEE-NNNN et PDF. */
    @Transactional
    public ConventionResponse valider(Long id, Long enseignantId) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, StatutConvention.A_VALIDER, "validée");
        // RG27 : validée avant la date de début du stage
        if (!LocalDate.now().isBefore(c.getDateDebut())) {
            throw new BusinessException("Une convention doit être validée avant la date de début du stage (RG27)");
        }
        // RG31, RG32 : l'encadrant est choisi maintenant, pour que le PDF à signer porte son nom
        if (enseignantId == null) throw new BusinessException("Choisissez l'encadrant pédagogique du stage (RG31)");
        Affectation affectation = affectationService.designer(coord, c, enseignantId);
        String prefixe = "CONV-" + LocalDate.now().getYear() + "-";
        // Le numéro suivant le plus grand (et non le nombre de conventions) : jamais deux fois le même, même s'il manque un numéro
        int rang = conventionRepository.findFirstByNumeroStartingWithOrderByNumeroDesc(prefixe)
                .map(x -> Integer.parseInt(x.getNumero().substring(prefixe.length()))).orElse(0) + 1;
        c.setNumero(prefixe + String.format("%04d", rang));
        c.setStatut(StatutConvention.VALIDEE);
        c.setMotifRefus(null);
        c.setValidateur(coord);
        c.setDateValidation(LocalDate.now());
        // RG30 : PDF généré à partir de la version validée, avec son QR code de vérification (ajout)
        emettrePdf(c, LocalDate.now(), true, true);
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.VALIDE, null);
        String msg = "La convention " + c.getNumero() + " est validée. Encadrant pédagogique : "
                + affectation.getEnseignant().getNomComplet() + ". ";
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_VALIDEE",
                msg + "Téléchargez-la puis signez-la en ligne ou déposez la version signée à la main, avant le début du stage.");
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_VALIDEE",
                msg + "L'étudiant la signe.");
        return reponse(c);
    }

    /** F4.3, RG26 : A_VALIDER -> REFUSEE, motif obligatoire. */
    @Transactional
    public ConventionResponse refuser(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, StatutConvention.A_VALIDER, "refusée");
        if (vide(motif)) throw new BusinessException("Le motif du refus est obligatoire (RG26)");
        c.setStatut(StatutConvention.REFUSEE);
        c.setMotifRefus(motif.trim());
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.REFUSE, motif.trim());
        String msg = "La convention de stage « " + c.getSujet() + " » est refusée : " + motif.trim() + " ";
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_REFUSEE",
                msg + "L'entreprise doit la corriger ; votre stage reste réservé.");
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_REFUSEE",
                msg + "Corrigez-la puis envoyez-la de nouveau.");
        return reponse(c);
    }

    /** RG26 : annulation par le coordinateur, seulement avant la signature. L'étudiant peut de nouveau postuler. */
    @Transactional
    public ConventionResponse annuler(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (c.getStatut() == StatutConvention.SIGNEE || c.getStatut() == StatutConvention.ANNULEE) {
            throw new BusinessException("Une convention " + c.getStatut() + " ne peut pas être annulée (RG26)");
        }
        if (vide(motif)) throw new BusinessException("Le motif de l'annulation est obligatoire");
        c.setStatut(StatutConvention.ANNULEE);
        c.setMotifRefus(motif.trim());
        // Le stage est perdu : sa candidature est annulée et la place de l'offre est libérée
        c.getCandidature().setStatut(StatutCandidature.ANNULEE);
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.REFUSE, "Annulation : " + motif.trim());
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_ANNULEE",
                "La convention de stage « " + c.getSujet() + " » est annulée : " + motif.trim() + " Vous pouvez de nouveau postuler.");
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_ANNULEE", "La convention de stage de "
                + c.getCandidature().getEtudiant().getNomComplet() + " est annulée : " + motif.trim());
        return reponse(c);
    }

    /** F4.3 : conventions à valider (filière du coordinateur). */
    @Transactional(readOnly = true)
    public List<ConventionResponse> aValider() {
        Coordinateur coord = utilisateurCourant.coordinateur();
        return reponses(conventionRepository.findByStatutOrderByIdAsc(StatutConvention.A_VALIDER).stream()
                .filter(c -> concerneFiliere(coord, c)).toList());
    }

    /** RG27, RG31 : le coordinateur a ouvert le fichier déposé et confirme qu'il est signé. VALIDEE -> SIGNEE. */
    @Transactional
    public ConventionResponse confirmerSignature(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = conventionAvecSignature(id, coord);
        c.setStatut(StatutConvention.SIGNEE);
        c.setMotifRejetSignature(null);
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.VALIDE, "Signature vérifiée");
        String msg = "La convention " + c.getNumero() + " de " + c.getCandidature().getEtudiant().getNomComplet()
                + " est signée : le stage est officiel.";
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_SIGNEE", msg);
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_SIGNEE", msg);
        return reponse(c);
    }

    /** Le fichier déposé n'est pas bon (signature manquante, illisible...) : l'étudiant en dépose un autre. */
    @Transactional
    public ConventionResponse rejeterSignature(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = conventionAvecSignature(id, coord);
        if (vide(motif)) throw new BusinessException("Le motif du rejet est obligatoire");
        c.setVersionSignee(null);
        c.setMotifRejetSignature(motif.trim());
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.REFUSE, "Version signée rejetée : " + motif.trim());
        notificationService.notifier(c.getCandidature().getEtudiant(), "SIGNATURE_REJETEE", "La version signée de la convention "
                + c.getNumero() + " est rejetée : " + motif.trim() + " Déposez un nouveau fichier.");
        return reponse(c);
    }

    private Convention conventionAvecSignature(Long id, Coordinateur coord) {
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!c.signatureAVerifier()) throw new BusinessException("Aucune version signée n'est à vérifier pour cette convention (RG26)");
        return c;
    }

    /**
     * F5.1, RG29, RG31 : remplace l'encadrant. Avant la signature, un nouveau PDF remplace l'ancien ;
     * après la signature, la convention ne change plus et le remplacement est écrit dans un avenant.
     */
    @Transactional
    public Affectation changerEncadrant(Long id, Long enseignantId) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (c.getStatut() != StatutConvention.VALIDEE && c.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("L'encadrant se choisit à la validation de la convention (RG31)");
        }
        Enseignant ancien = encadrantDe(c);
        if (ancien != null && ancien.getId().equals(enseignantId)) return affectationRepository.findByConventionId(id).orElseThrow();
        String ancienNom = ancien == null ? null : ancien.getNomComplet();
        Affectation a = affectationService.designer(coord, c, enseignantId);
        String nouveau = a.getEnseignant().getNomComplet();
        var etudiant = c.getCandidature().getEtudiant();
        if (ancien != null) {
            notificationService.notifier(ancien, "AFFECTATION", "Vous n'encadrez plus " + etudiant.getNomComplet() + " : " + nouveau + " prend le relais.");
        }
        if (c.getStatut() == StatutConvention.SIGNEE) {
            if (ancien != null) {
                ajouterAvenant(c, "Changement d'encadrant pédagogique", nouveau + " remplace " + ancienNom + ".");
            }
            notificationService.notifier(etudiant, "AFFECTATION", "Votre encadrant pédagogique est maintenant " + nouveau
                    + (ancien == null ? "." : " : un avenant a été ajouté à votre convention."));
        } else {
            LocalDate dateValidation = dateValidation(c);
            c.setValidateur(coord); // la nouvelle version porte sa signature
            emettrePdf(c, dateValidation, true, true);
            boolean dejaDeposee = c.getVersionSignee() != null;
            if (dejaDeposee) {
                c.setVersionSignee(null);
                c.setMotifRejetSignature("L'encadrant a changé : la convention à signer a été mise à jour.");
            }
            notificationService.notifier(etudiant, "AFFECTATION", "Votre encadrant pédagogique est maintenant " + nouveau
                    + ". La convention " + c.getNumero() + " a été mise à jour : téléchargez la nouvelle version"
                    + (dejaDeposee ? " et faites-la signer de nouveau." : " avant de la faire signer."));
        }
        return a;
    }

    // ===================== Étudiant =====================

    /** F4.5, RG27 : l'étudiant dépose la version signée avant le début du stage ; le coordinateur la vérifie ensuite. */
    @Transactional
    public ConventionResponse deposerVersionSignee(Long id, MultipartFile fichier) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Convention c = conventionASigner(id, etudiant);
        c.setVersionSignee(Fichiers.pdf(fichier, "Convention signée", TAILLE_MAX_SIGNEE));
        c.setMotifRejetSignature(null);
        notificationService.notifierCoordinateurs(etudiant.getFiliere(), "SIGNATURE_A_VERIFIER",
                etudiant.getNomComplet() + " a déposé la version signée de la convention " + c.getNumero() + " : vérifiez-la.");
        historiqueService.tracer(etudiant, "Version signée déposée", "Convention " + c.getNumero() + " : à vérifier par le coordinateur");
        return reponse(c);
    }

    /**
     * Ajout hors cahier des charges : l'étudiant signe en ligne, au choix, au lieu d'imprimer. Le site réunit sur le PDF les
     * signatures et cachets de chaque compte : il n'y a plus de fichier à vérifier, la convention passe VALIDEE -> SIGNEE.
     */
    @Transactional
    public ConventionResponse signerEnLigne(Long id) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Convention c = conventionASigner(id, etudiant);
        if (c.getVersionSignee() != null) throw new BusinessException("Vous avez déjà déposé une version signée : le coordinateur la vérifie");
        if (etudiant.getSignature() == null) throw new BusinessException("Ajoutez d'abord votre signature dans votre profil");
        Entreprise entreprise = c.getCandidature().getOffre().getEntreprise();
        List<String> manque = signatureService.manquePourLaConvention(entreprise, coordinateurDe(c));
        if (!manque.isEmpty()) {
            throw new BusinessException("Signature en ligne impossible pour l'instant, il manque : " + String.join(", ", manque));
        }
        LocalDate emission = c.getPdf().getDateDepot().toLocalDate(); // jour où l'entreprise et l'école ont signé
        LocalDate aujourdhui = LocalDate.now();
        c.setVersionSignee(emettrePdf(c, dateValidation(c), true, signatureService.etudiant("Le stagiaire", etudiant, aujourdhui),
                signatureService.entreprise("Pour l'entreprise", entreprise, emission),
                signatureService.filiere(coordinateurDe(c), emission),
                signatureService.ecole("Pour l'école", emission)));
        c.setMotifRejetSignature(null);
        c.setStatut(StatutConvention.SIGNEE);
        String msg = "La convention " + c.getNumero() + " de " + etudiant.getNomComplet() + " est signée en ligne : le stage est officiel.";
        notificationService.notifier(etudiant, "CONVENTION_SIGNEE", msg);
        notificationService.notifier(entreprise, "CONVENTION_SIGNEE", msg);
        historiqueService.tracer(etudiant, "Convention signée en ligne", "Convention " + c.getNumero());
        return reponse(c);
    }

    /**
     * L'entreprise ou l'école ajoute plus tard la signature ou le cachet qui manquait : les conventions validées et pas encore
     * signées par l'étudiant sont complétées (même numéro, même contenu). Une convention signée n'est jamais modifiée.
     * Les versions déjà téléchargées restent valables : il ne leur manque qu'une image.
     */
    @EventListener
    @Transactional
    public void completerSignatures(SignatureService.ImageAjoutee ajout) {
        Utilisateur auteur = ajout.auteur();
        LocalDate aujourdhui = LocalDate.now();
        // Le coordinateur général signe et cachette pour toutes les filières
        Coordinateur ecole = signatureService.representantEcole();
        boolean parEcole = ecole != null && ecole.getId().equals(auteur.getId());
        for (Convention c : conventionRepository.findByStatutOrderByIdAsc(StatutConvention.VALIDEE)) {
            Entreprise entreprise = c.getCandidature().getOffre().getEntreprise();
            boolean parEntreprise = entreprise.getId().equals(auteur.getId());
            Coordinateur coordinateur = coordinateurDe(c);
            boolean parFiliere = coordinateur != null && coordinateur.getId().equals(auteur.getId());
            if ((!parEntreprise && !parFiliere && !parEcole) || c.getVersionSignee() != null || c.getAnneeUniversitaire().isCloturee()) continue;
            emettrePdf(c, dateValidation(c), false, null,
                    signatureService.entreprise("Pour l'entreprise", entreprise, parEntreprise ? aujourdhui : dateValidation(c)),
                    signatureService.filiere(coordinateur, parFiliere ? aujourdhui : dateValidation(c)),
                    signatureService.ecole("Pour l'école", parEcole ? aujourdhui : dateValidation(c)));
            if (signatureService.manquePourLaConvention(entreprise, coordinateur).isEmpty()) {
                notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_A_SIGNER", "La convention " + c.getNumero()
                        + " porte maintenant les signatures et les cachets de l'entreprise et de l'école : vous pouvez la signer en ligne.");
            }
        }
    }

    /** Coordinateur de la filière qui signe cette convention. */
    private Coordinateur coordinateurDe(Convention c) {
        return signatureService.coordinateurFiliere(c.getValidateur(), c.getCandidature().getEtudiant().getFiliere());
    }

    private static LocalDate dateValidation(Convention c) {
        if (c.getDateValidation() != null) return c.getDateValidation();
        return c.getPdf() == null ? LocalDate.now() : c.getPdf().getDateDepot().toLocalDate();
    }

    /** RG27, RG31 : convention validée de cet étudiant, avant le début du stage, avec un tuteur et un encadrant. */
    private Convention conventionASigner(Long id, Etudiant etudiant) {
        Convention c = trouver(id);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!c.getCandidature().getEtudiant().getId().equals(etudiant.getId())) {
            throw new AccesRefuseException("Cette convention ne vous appartient pas (RG6)");
        }
        verifierStatut(c, StatutConvention.VALIDEE, "signée");
        // Après un rejet, l'étudiant peut toujours déposer un nouveau fichier : il avait respecté le délai la première fois
        if (LocalDate.now().isAfter(c.getDateDebut()) && c.getMotifRejetSignature() == null) {
            throw new BusinessException("La convention signée doit être déposée avant la date de début du stage (RG27)");
        }
        // RG31 : exactement un tuteur et un encadrant pédagogique avant la signature
        if (c.getTuteur() == null) throw new BusinessException("Un tuteur en entreprise doit être désigné (RG31)");
        if (!affectationRepository.existsByConventionId(c.getId())) {
            throw new BusinessException("Le coordinateur doit d'abord affecter un encadrant pédagogique (RG31)");
        }
        return c;
    }

    // ===================== Avenants =====================

    /** RG29 : une convention SIGNEE ne se modifie que par avenant (entreprise ou coordinateur). */
    @Transactional
    public ConventionResponse ajouterAvenant(Long id, AvenantRequest req) {
        Convention c = conventionVisible(id);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        Utilisateur u = utilisateurCourant.get();
        if (!(u instanceof Entreprise) && !(u instanceof Coordinateur)) {
            throw new AccesRefuseException("Seuls l'entreprise et le coordinateur peuvent ajouter un avenant");
        }
        verifierStatut(c, StatutConvention.SIGNEE, "modifiée par avenant");
        ajouterAvenant(c, req.motif().trim(), req.modification().trim());
        notificationService.notifier(c.getCandidature().getEtudiant(), "AVENANT_AJOUTE",
                "Un avenant a été ajouté à la convention " + c.getNumero() + " : " + req.motif().trim());
        historiqueService.tracer(u, "Avenant", "Convention " + c.getNumero() + " : " + req.motif());
        return reponse(c);
    }

    private static void ajouterAvenant(Convention c, String motif, String modification) {
        Avenant a = new Avenant();
        a.setConvention(c);
        a.setMotif(motif);
        a.setModification(modification);
        c.getAvenants().add(a);
    }

    // ===================== Lecture =====================

    /** F4.5 : suivi des conventions de l'utilisateur connecté (RG6). */
    @Transactional(readOnly = true)
    public List<ConventionResponse> mesConventions() {
        Utilisateur u = utilisateurCourant.get();
        List<Convention> liste;
        if (u instanceof Etudiant e) liste = conventionRepository.findByCandidatureEtudiantIdOrderByIdDesc(e.getId());
        else if (u instanceof Entreprise en) liste = conventionRepository.findByCandidatureOffreEntrepriseIdOrderByIdDesc(en.getId());
        else if (u instanceof Coordinateur co) liste = conventionRepository.findAll().stream().filter(c -> concerneFiliere(co, c)).toList();
        else throw new AccesRefuseException("Accès réservé aux étudiants, entreprises et coordinateurs");
        return reponses(liste);
    }

    /** Une seule requête pour les encadrants, une pour les évaluations, une pour les attestations, même pour une longue liste. */
    @Transactional(readOnly = true)
    public List<ConventionResponse> reponses(List<Convention> liste) {
        if (liste.isEmpty()) return List.of();
        List<Long> ids = liste.stream().map(Convention::getId).toList();
        Map<Long, Enseignant> encadrants = new HashMap<>();
        affectationRepository.findByConventionIdIn(ids).forEach(a -> encadrants.put(a.getConvention().getId(), a.getEnseignant()));
        Set<Long> evaluees = new HashSet<>(evaluationRepository.conventionsEvaluees(ids));
        Map<Long, String> attestations = new HashMap<>();
        attestationRepository.numerosParConvention(ids).forEach(l -> attestations.put((Long) l[0], (String) l[1]));
        Coordinateur ecole = liste.stream().anyMatch(c -> c.getStatut() == StatutConvention.VALIDEE) ? signatureService.representantEcole() : null;
        return liste.stream().map(c -> ConventionResponse.de(c, encadrants.get(c.getId()), evaluees.contains(c.getId()),
                attestations.get(c.getId()), c.getStatut() != StatutConvention.VALIDEE ? List.of()
                        : signatureService.manquePourLaConvention(c.getCandidature().getOffre().getEntreprise(), coordinateurDe(c), ecole))).toList();
    }

    private ConventionResponse reponse(Convention c) {
        return reponses(List.of(c)).get(0);
    }

    private Enseignant encadrantDe(Convention c) {
        return affectationRepository.findByConventionId(c.getId()).map(Affectation::getEnseignant).orElse(null);
    }

    @Transactional(readOnly = true)
    public ConventionResponse detail(Long id) {
        return reponse(conventionVisible(id));
    }

    @Transactional
    public Fichier pdf(Long id, boolean vierge) {
        Fichier electronique = pdf(id);
        Convention c = trouver(id);
        // Sans version à imprimer (convention émise avant cet ajout), le PDF ne porte lui-même aucune signature
        return vierge && c.getPdfVierge() != null ? Fichiers.charger(c.getPdfVierge()) : electronique;
    }

    @Transactional
    public Fichier pdf(Long id) {
        Convention c = conventionVisible(id);
        if (c.getPdf() == null) throw new ResourceNotFoundException("Le PDF est généré à la validation (RG30)");
        Fichier actuel = Fichiers.charger(c.getPdf());
        boolean enVigueur = c.getStatut() == StatutConvention.VALIDEE || c.getStatut() == StatutConvention.SIGNEE;
        if (enVigueur && !authenticiteService.estEnregistre(actuel.getContenu())) {
            // PDF émis avant l'ajout du QR code : on garde son empreinte (les copies déjà téléchargées restent
            // reconnues) et on le régénère une fois, avec le QR code et la date de validation d'origine.
            authenticiteService.enregistrerAncien(TypeDocument.CONVENTION, c, actuel.getContenu());
            return emettrePdf(c, actuel.getDateDepot().toLocalDate(), false, false);
        }
        return actuel;
    }

    /**
     * PDF de la convention avec son code et son QR code de vérification, enregistré dans le registre des documents.
     * @param enLigne true : les signatures du coordinateur de la filière, du coordinateur général (avec le cachet de l'école)
     *                et de l'entreprise (avec son cachet) sont placés sur le PDF s'ils sont dans leurs profils. false : tout le monde signe à la main.
     */
    private Fichier emettrePdf(Convention c, LocalDate dateValidation, boolean remplacerAnciens, boolean enLigne) {
        if (!enLigne) return emettrePdf(c, dateValidation, remplacerAnciens, null, null, signatureService.filiereALaMain(coordinateurDe(c)), null);
        return emettrePdf(c, dateValidation, remplacerAnciens, null,
                signatureService.entreprise("Pour l'entreprise", c.getCandidature().getOffre().getEntreprise(), LocalDate.now()),
                signatureService.filiere(coordinateurDe(c), LocalDate.now()),
                signatureService.ecole("Pour l'école", LocalDate.now()));
    }

    private Fichier emettrePdf(Convention c, LocalDate dateValidation, boolean remplacerAnciens, Signataire pourEtudiant,
            Signataire pourEntreprise, Signataire coordinateur, Signataire pourEcole) {
        var verification = authenticiteService.nouvelleVerification();
        // L'école est représentée par le coordinateur général ; le coordinateur de la filière, qui a validé, signe aussi (sans cachet)
        String representant = ConventionPdfService.representant(signatureService.representantEcole());
        byte[] octets = pdfService.generer(c, encadrantDe(c), representant, verification, dateValidation,
                pourEtudiant, pourEntreprise, coordinateur, pourEcole);
        byte[] vierge = pdfService.generer(c, encadrantDe(c), representant, verification, dateValidation, null, null,
                signatureService.filiereALaMain(coordinateurDe(c)), null);
        Fichier f = new Fichier(c.getNumero() + ".pdf", "application/pdf", octets);
        c.setPdf(f);
        c.setPdfVierge(Fichiers.vierge(c.getNumero(), vierge));
        authenticiteService.enregistrer(verification, TypeDocument.CONVENTION, c, octets, vierge, remplacerAnciens);
        return f;
    }

    @Transactional(readOnly = true)
    public Fichier versionSignee(Long id) {
        Convention c = conventionVisible(id);
        if (c.getVersionSignee() == null) throw new ResourceNotFoundException("Aucune version signée déposée");
        return Fichiers.charger(c.getVersionSignee());
    }

    // ===================== Système (scheduler) =====================

    /** RG28 : convention non signée à J-7 du début du stage : étudiant, entreprise et coordinateurs alertés (une fois). */
    @Transactional
    public int alerterNonSignees() {
        LocalDate limite = LocalDate.now().plusDays(parametreService.entier(ParametreService.ALERTE_CONVENTION_JOURS));
        int n = 0;
        for (StatutConvention st : List.of(StatutConvention.BROUILLON, StatutConvention.A_VALIDER, StatutConvention.VALIDEE)) {
            for (Convention c : conventionRepository.findByStatutOrderByIdAsc(st)) {
                if (c.isAlerteEnvoyee() || c.getDateDebut() == null || c.getDateDebut().isAfter(limite)) continue;
                var etudiant = c.getCandidature().getEtudiant();
                String msg = "La convention de " + etudiant.getNomComplet() + " (stage du " + Dates.jour(c.getDateDebut())
                        + ") n'est pas encore signée (RG28).";
                // Version signée déjà déposée : seul le coordinateur a encore quelque chose à faire
                if (!c.signatureAVerifier()) {
                    notificationService.notifier(etudiant, "CONVENTION_NON_SIGNEE", msg);
                    notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_NON_SIGNEE", msg);
                }
                notificationService.notifierCoordinateurs(etudiant.getFiliere(), "CONVENTION_NON_SIGNEE", msg);
                c.setAlerteEnvoyee(true);
                n++;
            }
        }
        return n;
    }

    // ===================== Outils internes =====================

    public Convention trouver(Long id) {
        return conventionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Convention " + id + " introuvable"));
    }

    private Convention conventionDeLEntreprise(Long id) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Convention c = trouver(id);
        if (!c.getCandidature().getOffre().getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Cette convention ne concerne pas votre entreprise (RG6)");
        }
        return c;
    }

    private Convention conventionDuCoordinateur(Long id, Coordinateur coord) {
        Convention c = trouver(id);
        if (!concerneFiliere(coord, c)) throw new AccesRefuseException("Cette convention ne concerne pas votre filière (RG6)");
        return c;
    }

    // RG6 : étudiant concerné, entreprise, coordinateur de la filière, encadrant ou membre du jury
    private Convention conventionVisible(Long id) {
        Utilisateur u = utilisateurCourant.get();
        Convention c = trouver(id);
        var cand = c.getCandidature();
        boolean autorise = (u instanceof Etudiant e && e.getId().equals(cand.getEtudiant().getId()))
                || (u instanceof Entreprise en && en.getId().equals(cand.getOffre().getEntreprise().getId()))
                || (u instanceof Coordinateur co && concerneFiliere(co, c))
                || (u instanceof Enseignant && (affectationRepository.existsByConventionIdAndEnseignantId(c.getId(), u.getId())
                        || soutenanceRepository.estMembreDuJury(c.getId(), u.getId())));
        if (!autorise) throw new AccesRefuseException("Accès refusé à cette convention (RG6)");
        return c;
    }

    private boolean concerneFiliere(Coordinateur coord, Convention c) {
        return coord.getFiliere() == null
                || coord.getFiliere().getId().equals(c.getCandidature().getEtudiant().getFiliere().getId());
    }

    private void verifierStatut(Convention c, StatutConvention attendu, String action) {
        if (c.getStatut() != attendu) {
            throw new BusinessException("Une convention " + c.getStatut() + " ne peut pas être " + action
                    + " : elle doit être " + attendu + " (RG26)");
        }
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }
}
