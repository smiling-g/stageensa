package ma.ensa.backend.convention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Dates;
import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.authenticite.TypeDocument;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.dto.AvenantRequest;
import ma.ensa.backend.convention.dto.ConventionRequest;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.SoutenanceRepository;
import ma.ensa.backend.suivi.AffectationRepository;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.TuteurEntreprise;
import ma.ensa.backend.utilisateur.TuteurEntrepriseRepository;
import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * Module 4 : conventions de stage (F4.1 à F4.5).
 * Cycle (RG26, diagramme D5) : BROUILLON -> A_VALIDER -> VALIDEE -> SIGNEE, + REFUSEE (motif) et ANNULEE (avant signature).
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

    public ConventionService(ConventionRepository conventionRepository, TuteurEntrepriseRepository tuteurRepository,
            ConventionPdfService pdfService, UtilisateurCourant utilisateurCourant,
            HistoriqueService historiqueService, NotificationService notificationService,
            ParametreService parametreService, AffectationRepository affectationRepository,
            SoutenanceRepository soutenanceRepository, AuthenticiteService authenticiteService) {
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
            c.setTuteur(t);
        }
        if (req.dateDebut() != null) c.setDateDebut(req.dateDebut());
        if (req.dateFin() != null) c.setDateFin(req.dateFin());
        if (req.sujet() != null) c.setSujet(req.sujet().trim());
        if (req.missions() != null) c.setMissions(req.missions().trim());
        c.setGratificationMensuelle(req.gratificationMensuelle());
        return ConventionResponse.de(c);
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
        return ConventionResponse.de(c);
    }

    // ===================== Coordinateur =====================

    /** F4.3, F4.4, RG27, RG30 : A_VALIDER -> VALIDEE, numéro CONV-ANNEE-NNNN et PDF. */
    @Transactional
    public ConventionResponse valider(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, StatutConvention.A_VALIDER, "validée");
        // RG27 : validée avant la date de début du stage
        if (!LocalDate.now().isBefore(c.getDateDebut())) {
            throw new BusinessException("Une convention doit être validée avant la date de début du stage (RG27)");
        }
        String prefixe = "CONV-" + LocalDate.now().getYear() + "-";
        long rang = conventionRepository.countByNumeroStartingWith(prefixe) + 1;
        c.setNumero(prefixe + String.format("%04d", rang));
        c.setStatut(StatutConvention.VALIDEE);
        c.setMotifRefus(null);
        // RG30 : PDF généré à partir de la version validée, avec son QR code de vérification (ajout)
        emettrePdf(c, LocalDate.now(), true);
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.VALIDE, null);
        String msg = "La convention " + c.getNumero() + " est validée : téléchargez-la, faites-la signer et déposez la version signée.";
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_VALIDEE", msg);
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_VALIDEE", msg);
        return ConventionResponse.de(c);
    }

    /** F4.3, RG26 : A_VALIDER -> REFUSEE, motif obligatoire. */
    @Transactional
    public ConventionResponse refuser(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, StatutConvention.A_VALIDER, "refusée");
        if (vide(motif)) throw new BusinessException("Le motif du refus est obligatoire (RG26)");
        c.setStatut(StatutConvention.REFUSEE);
        c.setMotifRefus(motif.trim());
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.REFUSE, motif.trim());
        String msg = "La convention de stage « " + c.getSujet() + " » est refusée : " + motif.trim();
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_REFUSEE", msg);
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_REFUSEE", msg);
        return ConventionResponse.de(c);
    }

    /** RG26 : annulation par le coordinateur, seulement avant la signature. */
    @Transactional
    public ConventionResponse annuler(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Convention c = conventionDuCoordinateur(id, coord);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (c.getStatut() == StatutConvention.SIGNEE || c.getStatut() == StatutConvention.REFUSEE
                || c.getStatut() == StatutConvention.ANNULEE) {
            throw new BusinessException("Une convention " + c.getStatut() + " ne peut pas être annulée (RG26)");
        }
        if (vide(motif)) throw new BusinessException("Le motif de l'annulation est obligatoire");
        c.setStatut(StatutConvention.ANNULEE);
        c.setMotifRefus(motif.trim());
        historiqueService.enregistrer(coord, "CONVENTION", c.getId(), Decision.REFUSE, "Annulation : " + motif.trim());
        notificationService.notifier(c.getCandidature().getEtudiant(), "CONVENTION_ANNULEE",
                "La convention de stage « " + c.getSujet() + " » est annulée : " + motif.trim());
        return ConventionResponse.de(c);
    }

    /** F4.3 : conventions à valider (filière du coordinateur). */
    @Transactional(readOnly = true)
    public List<ConventionResponse> aValider() {
        Coordinateur coord = utilisateurCourant.coordinateur();
        return conventionRepository.findByStatutOrderByIdAsc(StatutConvention.A_VALIDER).stream()
                .filter(c -> concerneFiliere(coord, c)).map(ConventionResponse::de).toList();
    }

    // ===================== Étudiant =====================

    /** F4.5, RG27 : l'étudiant dépose la version signée avant le début du stage. VALIDEE -> SIGNEE. */
    @Transactional
    public ConventionResponse deposerVersionSignee(Long id, MultipartFile fichier) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Convention c = trouver(id);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!c.getCandidature().getEtudiant().getId().equals(etudiant.getId())) {
            throw new AccesRefuseException("Cette convention ne vous appartient pas (RG6)");
        }
        verifierStatut(c, StatutConvention.VALIDEE, "signée");
        if (LocalDate.now().isAfter(c.getDateDebut())) {
            throw new BusinessException("La convention signée doit être déposée avant la date de début du stage (RG27)");
        }
        // RG31 : exactement un tuteur et un encadrant pédagogique avant la signature
        if (c.getTuteur() == null) throw new BusinessException("Un tuteur en entreprise doit être désigné (RG31)");
        if (!affectationRepository.existsByConventionId(c.getId())) {
            throw new BusinessException("Le coordinateur doit d'abord affecter un encadrant pédagogique (RG31)");
        }
        c.setVersionSignee(Fichiers.pdf(fichier, "Convention signée", TAILLE_MAX_SIGNEE));
        c.setStatut(StatutConvention.SIGNEE);
        notificationService.notifierCoordinateurs(etudiant.getFiliere(), "CONVENTION_SIGNEE",
                "La convention " + c.getNumero() + " de " + etudiant.getNomComplet() + " est signée.");
        notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_SIGNEE",
                "La convention " + c.getNumero() + " est signée.");
        historiqueService.tracer(etudiant, "Convention signée", "Convention " + c.getNumero() + " : version signée déposée");
        return ConventionResponse.de(c);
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
        Avenant a = new Avenant();
        a.setConvention(c);
        a.setMotif(req.motif().trim());
        a.setModification(req.modification().trim());
        c.getAvenants().add(a);
        notificationService.notifier(c.getCandidature().getEtudiant(), "AVENANT_AJOUTE",
                "Un avenant a été ajouté à la convention " + c.getNumero() + " : " + req.motif().trim());
        historiqueService.tracer(u, "Avenant", "Convention " + c.getNumero() + " : " + req.motif());
        return ConventionResponse.de(c);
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
        return liste.stream().map(ConventionResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public ConventionResponse detail(Long id) {
        return ConventionResponse.de(conventionVisible(id));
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
            return emettrePdf(c, actuel.getDateDepot().toLocalDate(), false);
        }
        return actuel;
    }

    /** PDF de la convention avec son code et son QR code de vérification, enregistré dans le registre des documents. */
    private Fichier emettrePdf(Convention c, LocalDate dateValidation, boolean remplacerAnciens) {
        var verification = authenticiteService.nouvelleVerification();
        byte[] octets = pdfService.generer(c, verification, dateValidation);
        Fichier f = new Fichier(c.getNumero() + ".pdf", "application/pdf", octets);
        c.setPdf(f);
        authenticiteService.enregistrer(verification, TypeDocument.CONVENTION, c, octets, remplacerAnciens);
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
                notificationService.notifier(etudiant, "CONVENTION_NON_SIGNEE", msg);
                notificationService.notifier(c.getCandidature().getOffre().getEntreprise(), "CONVENTION_NON_SIGNEE", msg);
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
