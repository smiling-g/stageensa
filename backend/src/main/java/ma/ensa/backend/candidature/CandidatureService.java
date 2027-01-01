package ma.ensa.backend.candidature;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.candidature.dto.CandidatureResponse;
import ma.ensa.backend.candidature.dto.EntretienRequest;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Dates;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * Module 3 : candidatures et entretiens (F3.1 à F3.6).
 * Cycle (RG18 adaptée, diagramme D5) : SOUMISE -> EN_EXAMEN -> ENTRETIEN -> ACCEPTEE,
 * entretien facultatif : acceptation et refus depuis EN_EXAMEN ou ENTRETIEN, retrait par l'étudiant avant ACCEPTEE, ANNULEE et EXPIREE automatiques.
 */
@Service
public class CandidatureService {

    // RG17 : statuts « actifs »
    private static final EnumSet<StatutCandidature> ACTIVES =
            EnumSet.of(StatutCandidature.SOUMISE, StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN);
    // RG22 renforcée : tout ce qu'une confirmation annule
    private static final EnumSet<StatutCandidature> OUVERTES = EnumSet.of(StatutCandidature.SOUMISE,
            StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN, StatutCandidature.ACCEPTEE);
    private static final long TAILLE_MAX_PIECE = 5L * 1024 * 1024;

    private final CandidatureRepository candidatureRepository;
    private final OffreService offreService;
    private final ConventionService conventionService;
    private final UtilisateurCourant utilisateurCourant;
    private final ParametreService parametreService;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;
    private final EntityManager em;

    public CandidatureService(CandidatureRepository candidatureRepository, OffreService offreService,
            ConventionService conventionService, UtilisateurCourant utilisateurCourant,
            ParametreService parametreService, HistoriqueService historiqueService,
            NotificationService notificationService, EntityManager em) {
        this.em = em;
        this.candidatureRepository = candidatureRepository;
        this.offreService = offreService;
        this.conventionService = conventionService;
        this.utilisateurCourant = utilisateurCourant;
        this.parametreService = parametreService;
        this.historiqueService = historiqueService;
        this.notificationService = notificationService;
    }

    // ===================== Étudiant =====================

    /** F3.1 : postuler avec CV, lettre de motivation et message. */
    @Transactional
    public CandidatureResponse postuler(Long offreId, String message, MultipartFile cv, MultipartFile lettre) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Offre offre = offreService.trouver(offreId);
        offre.getAnneeUniversitaire().verifierOuverte(); // RG48
        em.lock(etudiant, LockModeType.PESSIMISTIC_WRITE); // pas de candidature pendant une confirmation
        // RG23 renforcée : un seul stage par année
        if (candidatureRepository.aDejaUnStage(etudiant.getId(), offre.getAnneeUniversitaire().getId())) {
            throw new BusinessException("Vous avez déjà confirmé un stage pour l'année " + offre.getAnneeUniversitaire().getLibelle()
                    + " : vous ne pouvez plus postuler (RG23)");
        }
        // RG11 : seulement une offre visible
        if (!offre.estVisible()) {
            throw new BusinessException("Cette offre n'est pas ouverte aux candidatures (RG11)");
        }
        // F2.3 : le coordinateur de sa filière doit l'avoir validée pour sa filière
        if (offre.getFilieres().stream().anyMatch(f -> f.getId().equals(etudiant.getFiliere().getId()))
                && !offre.estVisiblePour(etudiant.getFiliere())) {
            throw new BusinessException("Cette offre n'est pas encore validée par le coordinateur de votre filière");
        }
        // RG15 : une seule candidature par offre
        if (candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), offreId)) {
            throw new BusinessException("Vous avez déjà postulé à cette offre (RG15)");
        }
        // RG16 : offre destinée à sa filière ; PFE réservé à la dernière année
        boolean saFiliere = offre.getFilieres().stream().anyMatch(f -> f.getId().equals(etudiant.getFiliere().getId()));
        if (!saFiliere) {
            throw new BusinessException("Cette offre n'est pas destinée à votre filière (RG16)");
        }
        if (offre.getType() != etudiant.typeDeStage()) {
            throw new BusinessException("En " + etudiant.getLibelleAnnee() + ", vous pouvez postuler seulement aux offres de "
                    + libelle(etudiant.typeDeStage()) + " (RG16)");
        }
        // RG17 : nombre maximum de candidatures actives
        int max = parametreService.entier(ParametreService.CANDIDATURES_MAX_ACTIVES);
        if (candidatureRepository.countByEtudiantIdAndStatutIn(etudiant.getId(), ACTIVES) >= max) {
            throw new BusinessException("Vous avez déjà " + max + " candidatures actives : retirez-en une avant de postuler (RG17)");
        }
        // F3.1 : CV (fichier envoyé, sinon celui du profil) et lettre obligatoires
        Fichier fichierCv = (cv == null || cv.isEmpty()) ? etudiant.getCv() : Fichiers.pdf(cv, "CV", TAILLE_MAX_PIECE);
        if (fichierCv == null) {
            throw new BusinessException("Le CV est obligatoire (F3.1)");
        }
        Fichier fichierLettre = Fichiers.pdf(lettre, "Lettre de motivation", TAILLE_MAX_PIECE);

        Candidature c = new Candidature();
        c.setEtudiant(etudiant);
        c.setOffre(offre);
        c.setMessage(message);
        ajouterPiece(c, TypePiece.CV, fichierCv);
        ajouterPiece(c, TypePiece.LETTRE_MOTIVATION, fichierLettre);
        candidatureRepository.save(c);
        notificationService.notifier(offre.getEntreprise(), "NOUVELLE_CANDIDATURE",
                etudiant.getNomComplet() + " a postulé à votre offre « " + offre.getTitre() + " ».");
        historiqueService.tracer(etudiant, "Candidature", "Candidature n° " + c.getId() + " à l'offre « " + offre.getTitre() + " »");
        return reponse(c);
    }

    /** F3.2 : toutes les candidatures de l'étudiant et leur statut. */
    @Transactional(readOnly = true)
    public List<CandidatureResponse> mesCandidatures() {
        Etudiant etudiant = utilisateurCourant.etudiant();
        return candidatureRepository.findByEtudiantIdOrderByDateCandidatureDesc(etudiant.getId())
                .stream().map(this::reponse).toList();
    }

    /** F3.5, RG18 : retrait tant que la candidature n'est pas ACCEPTEE. */
    @Transactional
    public CandidatureResponse retirer(Long id) {
        Candidature c = candidatureDeLEtudiant(id);
        c.getOffre().getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!ACTIVES.contains(c.getStatut())) {
            throw new BusinessException("Une candidature " + c.getStatut() + " ne peut plus être retirée (RG18)");
        }
        c.setStatut(StatutCandidature.RETIREE);
        return reponse(c);
    }

    /**
     * F3.6 : confirmation d'une candidature acceptée.
     * RG22 (délai, annulation de toutes les autres), RG23 (un seul stage par année), RG24 (convention), RG13 (clôture).
     */
    @Transactional
    public CandidatureResponse confirmer(Long id) {
        Candidature c = candidatureDeLEtudiant(id);
        c.getOffre().getAnneeUniversitaire().verifierOuverte(); // RG48
        em.lock(c.getEtudiant(), LockModeType.PESSIMISTIC_WRITE); // deux confirmations en même temps : une seule passe
        em.flush();
        em.refresh(c);
        if (c.getStatut() != StatutCandidature.ACCEPTEE || c.estConfirmee()) {
            throw new BusinessException("Seule une candidature ACCEPTEE et non encore confirmée peut être confirmée (RG18)");
        }
        int delai = parametreService.entier(ParametreService.DELAI_CONFIRMATION_JOURS);
        if (c.getDateAcceptation().plusDays(delai).isBefore(LocalDateTime.now())) {
            throw new BusinessException("Le délai de confirmation de " + delai + " jours est dépassé (RG22)");
        }
        Offre offre = c.getOffre();
        Long anneeId = offre.getAnneeUniversitaire().getId();
        if (candidatureRepository.aDejaUnStage(c.getEtudiant().getId(), anneeId)) {
            throw new BusinessException("Vous avez déjà confirmé un stage pour l'année "
                    + offre.getAnneeUniversitaire().getLibelle() + " (RG23)");
        }
        c.setDateConfirmation(LocalDateTime.now());

        // RG22 renforcée : la confirmation annule toutes les autres candidatures ouvertes, entretiens compris
        candidatureRepository.findByEtudiantIdAndStatutInAndOffreAnneeUniversitaireId(c.getEtudiant().getId(), OUVERTES, anneeId)
                .stream().filter(autre -> !autre.getId().equals(c.getId()))
                .forEach(autre -> {
                    autre.setStatut(StatutCandidature.ANNULEE);
                    notificationService.notifier(autre.getOffre().getEntreprise(), "CANDIDATURE_ANNULEE",
                            c.getEtudiant().getNomComplet() + " a confirmé un autre stage : sa candidature à « "
                                    + autre.getOffre().getTitre() + " » est annulée.");
                });

        // RG24, F4.1 : création automatique de la convention
        conventionService.creerDepuis(c);

        // RG13 : clôture quand le nombre de confirmations atteint le nombre de places
        if (candidatureRepository.countByOffreIdAndStatutAndDateConfirmationIsNotNull(offre.getId(), StatutCandidature.ACCEPTEE) >= offre.getNombrePlaces()
                && offre.getStatut() == StatutOffre.PUBLIEE) {
            offre.setStatut(StatutOffre.CLOTUREE);
        }
        notificationService.notifier(offre.getEntreprise(), "CANDIDATURE_CONFIRMEE",
                c.getEtudiant().getNomComplet() + " a confirmé votre offre « " + offre.getTitre()
                        + " ». Complétez la convention de stage.");
        historiqueService.tracer(c.getEtudiant(), "Confirmation de stage", "Candidature n° " + c.getId() + " confirmée : convention créée (RG22, RG24)");
        return reponse(c);
    }

    // ===================== Entreprise =====================

    /** F3.3 : candidatures reçues pour une offre de l'entreprise (RG6). */
    @Transactional(readOnly = true)
    public List<CandidatureResponse> candidaturesDeLOffre(Long offreId) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Offre offre = offreService.trouver(offreId);
        if (!offre.getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Cette offre ne vous appartient pas (RG6)");
        }
        return candidatureRepository.findByOffreIdOrderByDateCandidatureAsc(offreId).stream().map(this::reponse).toList();
    }

    /** F3.3 : toutes les candidatures reçues par l'entreprise connectée, toutes offres confondues (RG6). */
    @Transactional(readOnly = true)
    public List<CandidatureResponse> candidaturesRecues() {
        return candidatureRepository.findByOffreEntrepriseIdOrderByDateCandidatureDesc(utilisateurCourant.entreprise().getId())
                .stream().map(this::reponse).toList();
    }

    /** F3.3 : SOUMISE -> EN_EXAMEN. */
    @Transactional
    public CandidatureResponse mettreEnExamen(Long id) {
        Candidature c = candidatureDeLEntreprise(id);
        c.getOffre().getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, "mise en examen", StatutCandidature.SOUMISE);
        c.setStatut(StatutCandidature.EN_EXAMEN);
        return reponse(c);
    }

    /** F3.4, RG21 : entretien dans le futur, l'étudiant est notifié. EN_EXAMEN -> ENTRETIEN (ou nouvel entretien). */
    @Transactional
    public CandidatureResponse planifierEntretien(Long id, EntretienRequest req) {
        Candidature c = candidatureDeLEntreprise(id);
        c.getOffre().getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, "planifiée en entretien", StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN);
        if (!req.dateHeure().isAfter(LocalDateTime.now())) {
            throw new BusinessException("La date de l'entretien doit être dans le futur (RG21)");
        }
        if (vide(req.lieu()) && vide(req.lienVisio())) {
            throw new BusinessException("Indiquez un lieu ou un lien de visioconférence (F3.4)");
        }
        Entretien e = new Entretien();
        e.setCandidature(c);
        e.setDateHeure(req.dateHeure());
        e.setLieu(vide(req.lieu()) ? null : req.lieu().trim());
        e.setLienVisio(vide(req.lienVisio()) ? null : req.lienVisio().trim());
        c.getEntretiens().add(e);
        c.setStatut(StatutCandidature.ENTRETIEN);
        notificationService.notifier(c.getEtudiant(), "ENTRETIEN_PLANIFIE",
                "Entretien pour « " + c.getOffre().getTitre() + " » le " + Dates.jourHeure(req.dateHeure())
                        + (e.getLieu() != null ? ", " + e.getLieu() : ", en visio : " + e.getLienVisio()));
        return reponse(c);
    }

    /** F3.3 : EN_EXAMEN ou ENTRETIEN -> ACCEPTEE (RG18 adaptée : l'entretien est facultatif). RG20 : pas plus d'acceptations que de places. */
    @Transactional
    public CandidatureResponse accepter(Long id) {
        Candidature c = candidatureDeLEntreprise(id);
        c.getOffre().getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, "acceptée", StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN);
        Offre offre = c.getOffre();
        if (candidatureRepository.countByOffreIdAndStatut(offre.getId(), StatutCandidature.ACCEPTEE) >= offre.getNombrePlaces()) {
            throw new BusinessException("Toutes les places de l'offre (" + offre.getNombrePlaces() + ") sont déjà attribuées (RG20)");
        }
        c.setStatut(StatutCandidature.ACCEPTEE);
        c.setDateAcceptation(LocalDateTime.now());
        int delai = parametreService.entier(ParametreService.DELAI_CONFIRMATION_JOURS);
        historiqueService.enregistrer(offre.getEntreprise(), "CANDIDATURE", c.getId(), Decision.VALIDE, null);
        notificationService.notifier(c.getEtudiant(), "CANDIDATURE_ACCEPTEE",
                "Votre candidature à « " + offre.getTitre() + " » est acceptée. Confirmez-la dans les " + delai + " jours (RG22).");
        return reponse(c);
    }

    /** F3.3, RG19 : refus motivé, depuis EN_EXAMEN ou ENTRETIEN (RG18 adaptée). */
    @Transactional
    public CandidatureResponse refuser(Long id, String motif) {
        Candidature c = candidatureDeLEntreprise(id);
        c.getOffre().getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierStatut(c, "refusée", StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN);
        if (vide(motif)) {
            throw new BusinessException("Le motif du refus est obligatoire (RG19)");
        }
        c.setStatut(StatutCandidature.REFUSEE);
        c.setMotifRefus(motif.trim());
        historiqueService.enregistrer(c.getOffre().getEntreprise(), "CANDIDATURE", c.getId(), Decision.REFUSE, motif.trim());
        notificationService.notifier(c.getEtudiant(), "CANDIDATURE_REFUSEE",
                "Votre candidature à « " + c.getOffre().getTitre() + " » est refusée : " + motif.trim());
        return reponse(c);
    }

    // ===================== Lecture commune =====================

    /** Détail : l'étudiant concerné, l'entreprise de l'offre ou un coordinateur (RG6). */
    @Transactional(readOnly = true)
    public CandidatureResponse detail(Long id) {
        return reponse(candidatureVisible(id));
    }

    /** Fichier d'une pièce jointe (mêmes droits que le détail). */
    @Transactional(readOnly = true)
    public Fichier piece(Long candidatureId, Long pieceId) {
        return candidatureVisible(candidatureId).getPieces().stream()
                .filter(p -> p.getId().equals(pieceId)).findFirst()
                .map(p -> Fichiers.charger(p.getFichier()))
                .orElseThrow(() -> new ResourceNotFoundException("Pièce jointe introuvable"));
    }

    // ===================== Système (scheduler) =====================

    /** RG22 : sans confirmation dans le délai, l'acceptation expire et la place est libérée. */
    @Transactional
    public int expirerAcceptations() {
        int delai = parametreService.entier(ParametreService.DELAI_CONFIRMATION_JOURS);
        List<Candidature> expirees = candidatureRepository.findByStatutAndDateConfirmationIsNullAndDateAcceptationBefore(
                StatutCandidature.ACCEPTEE, LocalDateTime.now().minusDays(delai));
        expirees.forEach(c -> {
            c.setStatut(StatutCandidature.EXPIREE);
            notificationService.notifier(c.getEtudiant(), "ACCEPTATION_EXPIREE",
                    "Votre acceptation pour « " + c.getOffre().getTitre() + " » a expiré faute de confirmation (RG22).");
        });
        return expirees.size();
    }

    // ===================== Outils internes =====================

    private Candidature trouver(Long id) {
        return candidatureRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature " + id + " introuvable"));
    }

    private Candidature candidatureDeLEtudiant(Long id) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Candidature c = trouver(id);
        if (!c.getEtudiant().getId().equals(etudiant.getId())) {
            throw new AccesRefuseException("Cette candidature ne vous appartient pas (RG6)");
        }
        return c;
    }

    private Candidature candidatureDeLEntreprise(Long id) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Candidature c = trouver(id);
        if (!c.getOffre().getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Cette candidature ne concerne pas vos offres (RG6)");
        }
        return c;
    }

    private Candidature candidatureVisible(Long id) {
        Utilisateur u = utilisateurCourant.get();
        Candidature c = trouver(id);
        boolean autorise = (u instanceof Etudiant e && e.getId().equals(c.getEtudiant().getId()))
                || (u instanceof Entreprise en && en.getId().equals(c.getOffre().getEntreprise().getId()))
                || u instanceof Coordinateur;
        if (!autorise) {
            throw new AccesRefuseException("Accès refusé à cette candidature (RG6)");
        }
        return c;
    }

    private void verifierStatut(Candidature c, String action, StatutCandidature... autorises) {
        if (!EnumSet.copyOf(List.of(autorises)).contains(c.getStatut())) {
            throw new BusinessException("Une candidature " + c.getStatut() + " ne peut pas être " + action + " (RG18)");
        }
    }

    private void ajouterPiece(Candidature c, TypePiece type, Fichier fichier) {
        PieceJointe p = new PieceJointe();
        p.setCandidature(c);
        p.setType(type);
        p.setNomFichier(fichier.getNom());
        p.setFichier(fichier);
        c.getPieces().add(p);
    }

    private CandidatureResponse reponse(Candidature c) {
        return CandidatureResponse.de(c, parametreService.entier(ParametreService.DELAI_CONFIRMATION_JOURS));
    }

    private static String libelle(TypeOffre type) {
        return switch (type) {
            case STAGE_INITIATION -> "stage d'initiation";
            case STAGE_ETE -> "stage d'été";
            case PFE -> "PFE";
        };
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }
}
