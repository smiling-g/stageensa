package ma.ensa.backend.suivi;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionRepository;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.NoteFinaleService;
import ma.ensa.backend.soutenance.SoutenanceRepository;
import ma.ensa.backend.suivi.dto.SuiviDtos.AffectationResponse;
import ma.ensa.backend.suivi.dto.SuiviDtos.ChargeEnseignant;
import ma.ensa.backend.suivi.dto.SuiviDtos.StageEncadrement;
import ma.ensa.backend.suivi.dto.SuiviDtos.CritereDto;
import ma.ensa.backend.suivi.dto.SuiviDtos.EvaluationRequest;
import ma.ensa.backend.suivi.dto.SuiviDtos.EvaluationResponse;
import ma.ensa.backend.suivi.dto.SuiviDtos.RapportResponse;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Module 5 : encadrement et suivi du stage (F5.1 à F5.4, RG31 à RG36).
 * Au démarrage, crée la grille de critères d'évaluation si elle est vide.
 */
@Service
public class SuiviService implements ApplicationRunner {

    private static final long TAILLE_MAX_RAPPORT = 10L * 1024 * 1024;
    private static final String[] CRITERES_PAR_DEFAUT = {
        "Qualité du travail réalisé", "Autonomie et initiative", "Intégration dans l'équipe",
        "Assiduité et ponctualité", "Communication écrite et orale"};

    private final AffectationRepository affectationRepository;
    private final RapportAvancementRepository rapportRepository;
    private final EvaluationTuteurRepository evaluationRepository;
    private final CritereEvaluationRepository critereRepository;
    private final ConventionRepository conventionRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final ParametreService parametreService;
    private final NotificationService notificationService;
    private final NoteFinaleService noteFinaleService;

    private final ma.ensa.backend.transversal.HistoriqueService historiqueService;

    private final ma.ensa.backend.soutenance.RapportFinalRepository rapportFinalRepository;

    public SuiviService(AffectationRepository affectationRepository, RapportAvancementRepository rapportRepository,
            EvaluationTuteurRepository evaluationRepository, CritereEvaluationRepository critereRepository,
            ConventionRepository conventionRepository, SoutenanceRepository soutenanceRepository,
            UtilisateurRepository utilisateurRepository, AnneeUniversitaireRepository anneeRepository,
            UtilisateurCourant utilisateurCourant, ParametreService parametreService,
            NotificationService notificationService, NoteFinaleService noteFinaleService,
            ma.ensa.backend.transversal.HistoriqueService historiqueService,
            ma.ensa.backend.soutenance.RapportFinalRepository rapportFinalRepository) {
        this.rapportFinalRepository = rapportFinalRepository;
        this.historiqueService = historiqueService;
        this.affectationRepository = affectationRepository;
        this.rapportRepository = rapportRepository;
        this.evaluationRepository = evaluationRepository;
        this.critereRepository = critereRepository;
        this.conventionRepository = conventionRepository;
        this.soutenanceRepository = soutenanceRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.anneeRepository = anneeRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.parametreService = parametreService;
        this.notificationService = notificationService;
        this.noteFinaleService = noteFinaleService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (critereRepository.count() == 0) {
            for (String libelle : CRITERES_PAR_DEFAUT) critereRepository.save(new CritereEvaluation(libelle));
        }
    }

    // ===================== Coordinateur : affectation (F5.1) =====================

    /** F5.1, RG31, RG32 : affecte (ou remplace) l'encadrant pédagogique d'une convention validée ou signée. */
    @Transactional
    public AffectationResponse affecter(Long conventionId, Long enseignantId) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Convention c = trouverConvention(conventionId);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (coord.getFiliere() != null && !coord.getFiliere().getId().equals(c.getCandidature().getEtudiant().getFiliere().getId())) {
            throw new AccesRefuseException("Cette convention ne concerne pas votre filière (RG6)");
        }
        if (c.getStatut() != StatutConvention.VALIDEE && c.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("Un encadrant s'affecte à une convention VALIDEE ou SIGNEE");
        }
        Enseignant enseignant = utilisateurRepository.findById(enseignantId)
                .filter(u -> u instanceof Enseignant).map(u -> (Enseignant) u)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant " + enseignantId + " introuvable"));
        Affectation a = affectationRepository.findByConventionId(conventionId).orElseGet(Affectation::new);
        if (a.getId() != null && a.getEnseignant().getId().equals(enseignantId)) {
            return AffectationResponse.de(a);
        }
        // RG32 : 8 étudiants maximum par enseignant et par année universitaire
        int max = parametreService.entier(ParametreService.MAX_ETUDIANTS_ENCADRANT);
        if (affectationRepository.countByEnseignantIdAndConventionAnneeUniversitaireId(enseignantId,
                c.getAnneeUniversitaire().getId()) >= max) {
            throw new BusinessException(enseignant.getNomComplet() + " encadre déjà " + max + " étudiants cette année (RG32)");
        }
        // RG31 : exactement un encadrant (l'affectation est remplacée, jamais doublée)
        a.setConvention(c);
        a.setEnseignant(enseignant);
        a.setDateAffectation(LocalDate.now());
        affectationRepository.save(a);
        notificationService.notifier(enseignant, "AFFECTATION",
                "Vous encadrez " + c.getCandidature().getEtudiant().getNomComplet() + " (« " + c.getSujet() + " »).");
        notificationService.notifier(c.getCandidature().getEtudiant(), "AFFECTATION",
                "Votre encadrant pédagogique est " + enseignant.getNomComplet() + ".");
        historiqueService.tracer(coord, "Affectation d'encadrant", enseignant.getNomComplet() + " encadre " + c.getCandidature().getEtudiant().getNomComplet());
        return AffectationResponse.de(a);
    }

    /** F5.1 : stages VALIDEE ou SIGNEE de l'année en cours (périmètre du coordinateur, RG6) et leur encadrant. */
    @Transactional(readOnly = true)
    public List<StageEncadrement> encadrement() {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Long anneeId = anneeRepository.findFirstByClotureeFalseOrderByDateDebutDesc().map(a -> a.getId()).orElse(-1L);
        return conventionRepository.findAll().stream()
                .filter(c -> c.getAnneeUniversitaire().getId().equals(anneeId))
                .filter(c -> c.getStatut() == StatutConvention.VALIDEE || c.getStatut() == StatutConvention.SIGNEE)
                .filter(c -> coord.getFiliere() == null
                        || coord.getFiliere().getId().equals(c.getCandidature().getEtudiant().getFiliere().getId()))
                .map(c -> {
                    var et = c.getCandidature().getEtudiant();
                    var aff = affectationRepository.findFirstByConventionId(c.getId()).orElse(null);
                    return new StageEncadrement(c.getId(), c.getNumero(), c.getStatut().name(), c.getCandidature().getOffre().getType().name(),
                            et.getNomComplet(), et.getFiliere().getCode(), c.getCandidature().getOffre().getEntreprise().getRaisonSociale(),
                            c.getSujet(), c.getDateDebut(), c.getDateFin(), rapportFinalRepository.findByConventionId(c.getId()).isPresent(),
                            aff == null ? null : aff.getEnseignant().getId(),
                            aff == null ? null : aff.getEnseignant().getNomComplet());
                })
                .sorted(java.util.Comparator.comparing((StageEncadrement x) -> x.enseignantId() != null).thenComparing(StageEncadrement::dateDebut))
                .toList();
    }

    /** F5.1 : charge de chaque enseignant pour l'année en cours, pour choisir l'encadrant. */
    @Transactional(readOnly = true)
    public List<ChargeEnseignant> chargeEnseignants() {
        utilisateurCourant.coordinateur();
        int max = parametreService.entier(ParametreService.MAX_ETUDIANTS_ENCADRANT);
        Long anneeId = anneeRepository.findFirstByClotureeFalseOrderByDateDebutDesc().map(a -> a.getId()).orElse(-1L);
        var charges = affectationRepository.chargesParEnseignant(anneeId).stream()
                .collect(java.util.stream.Collectors.toMap(l -> (Long) l[0], l -> (Long) l[1]));
        return utilisateurRepository.findByRole(Role.ENSEIGNANT).stream()
                .sorted(java.util.Comparator.comparing(u -> u.getNomComplet(), java.text.Collator.getInstance(java.util.Locale.FRENCH)))
                .map(u -> new ChargeEnseignant(u.getId(), u.getNomComplet(), u.getEmail(),
                        charges.getOrDefault(u.getId(), 0L), max))
                .toList();
    }

    /** L'enseignant consulte les stages qu'il encadre (RG6). */
    @Transactional(readOnly = true)
    public List<ConventionResponse> mesEtudiants() {
        Enseignant e = utilisateurCourant.enseignant();
        return affectationRepository.findByEnseignantIdOrderByIdDesc(e.getId()).stream()
                .map(a -> ConventionResponse.de(a.getConvention())).toList();
    }

    // ===================== Rapports d'avancement (F5.2, F5.3) =====================

    /** F5.2, RG34 : dépôt entre la date de début et 15 jours après la date de fin. */
    @Transactional
    public RapportResponse deposerRapport(Long conventionId, String titre, MultipartFile fichier) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Convention c = trouverConvention(conventionId);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!c.getCandidature().getEtudiant().getId().equals(etudiant.getId())) {
            throw new AccesRefuseException("Cette convention ne vous appartient pas (RG6)");
        }
        if (c.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("Les rapports d'avancement se déposent pour un stage dont la convention est SIGNEE (RG27)");
        }
        int delai = parametreService.entier(ParametreService.DELAI_RAPPORT_APRES_FIN_JOURS);
        LocalDate aujourdhui = LocalDate.now();
        if (aujourdhui.isBefore(c.getDateDebut()) || aujourdhui.isAfter(c.getDateFin().plusDays(delai))) {
            throw new BusinessException("Un rapport se dépose entre le début du stage et " + delai + " jours après sa fin (RG34)");
        }
        if (titre == null || titre.isBlank()) throw new BusinessException("Le titre du rapport est obligatoire");
        RapportAvancement r = new RapportAvancement();
        r.setConvention(c);
        r.setTitre(titre.trim());
        r.setFichier(Fichiers.pdf(fichier, "Rapport d'avancement", TAILLE_MAX_RAPPORT));
        rapportRepository.save(r);
        affectationRepository.findByConventionId(conventionId).ifPresent(a -> notificationService.notifier(a.getEnseignant(),
                "RAPPORT_DEPOSE", etudiant.getNomComplet() + " a déposé le rapport « " + r.getTitre() + " »."));
        return RapportResponse.de(r);
    }

    @Transactional(readOnly = true)
    public List<RapportResponse> rapports(Long conventionId) {
        conventionVisible(conventionId);
        return rapportRepository.findByConventionIdOrderByDateDepotDesc(conventionId).stream().map(RapportResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public Fichier fichierRapport(Long rapportId) {
        RapportAvancement r = trouverRapport(rapportId);
        conventionVisible(r.getConvention().getId());
        if (r.getFichier() == null) throw new ResourceNotFoundException("Aucun fichier pour ce rapport");
        return Fichiers.charger(r.getFichier());
    }

    /** F5.3, RG35 : commentaire horodaté de l'encadrant ou de l'entreprise (pour le tuteur), jamais supprimé. */
    @Transactional
    public RapportResponse commenter(Long rapportId, String contenu) {
        Utilisateur u = utilisateurCourant.get();
        RapportAvancement r = trouverRapport(rapportId);
        Convention c = r.getConvention();
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        boolean encadrant = u instanceof Enseignant && affectationRepository.existsByConventionIdAndEnseignantId(c.getId(), u.getId());
        boolean entreprise = u instanceof Entreprise && c.getCandidature().getOffre().getEntreprise().getId().equals(u.getId());
        if (!encadrant && !entreprise) {
            throw new AccesRefuseException("Seuls l'encadrant et l'entreprise (tuteur) commentent ce rapport (F5.3)");
        }
        Commentaire com = new Commentaire();
        com.setRapport(r);
        com.setAuteur(u);
        com.setContenu(contenu.trim());
        com.setDateHeure(LocalDateTime.now());
        r.getCommentaires().add(com);
        rapportRepository.saveAndFlush(r);
        notificationService.notifier(c.getCandidature().getEtudiant(), "COMMENTAIRE",
                u.getNomComplet() + " a commenté votre rapport « " + r.getTitre() + " ».");
        return RapportResponse.de(r);
    }

    // ===================== Évaluation du tuteur (F5.4) =====================

    @Transactional(readOnly = true)
    public List<CritereDto> criteres() {
        return critereRepository.findAll().stream().map(c -> new CritereDto(c.getId(), c.getLibelle())).toList();
    }

    /** F5.4, RG36 : une seule évaluation, après la fin du stage, chaque critère de la grille noté de 0 à 20. */
    @Transactional
    public EvaluationResponse evaluer(Long conventionId, EvaluationRequest req) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Convention c = trouverConvention(conventionId);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!c.getCandidature().getOffre().getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Cette convention ne concerne pas votre entreprise (RG6)");
        }
        if (c.getStatut() != StatutConvention.SIGNEE) throw new BusinessException("Seul un stage dont la convention est SIGNEE s'évalue");
        if (!LocalDate.now().isAfter(c.getDateFin())) {
            throw new BusinessException("L'évaluation n'est possible qu'après la date de fin du stage (RG36)");
        }
        if (evaluationRepository.findByConventionId(conventionId).isPresent()) {
            throw new BusinessException("Ce stage a déjà été évalué : une seule évaluation par stage (RG36)");
        }
        List<CritereEvaluation> grille = critereRepository.findAll();
        Set<Long> notes = new HashSet<>();
        req.notes().forEach(n -> notes.add(n.critereId()));
        if (notes.size() != req.notes().size() || !notes.equals(new HashSet<>(grille.stream().map(CritereEvaluation::getId).toList()))) {
            throw new BusinessException("Chaque critère de la grille doit être noté une seule fois (F5.4)");
        }
        EvaluationTuteur e = new EvaluationTuteur();
        e.setConvention(c);
        e.setAppreciation(req.appreciation());
        req.notes().forEach(n -> {
            NoteCritere nc = new NoteCritere();
            nc.setEvaluation(e);
            nc.setCritere(grille.stream().filter(g -> g.getId().equals(n.critereId())).findFirst().orElseThrow());
            nc.setNote(n.note());
            e.getNotes().add(nc);
        });
        evaluationRepository.save(e);
        // RG41 : la note finale est calculée dès que tout est disponible
        noteFinaleService.calculer(c, e, soutenanceRepository.findByConventionId(conventionId).orElse(null));
        notificationService.notifier(c.getCandidature().getEtudiant(), "EVALUATION_TUTEUR", "Votre tuteur a évalué votre stage.");
        historiqueService.tracer(entreprise, "Évaluation du tuteur", "Stage de " + c.getCandidature().getEtudiant().getNomComplet());
        return EvaluationResponse.de(e);
    }

    @Transactional(readOnly = true)
    public EvaluationResponse evaluation(Long conventionId) {
        conventionVisible(conventionId);
        return evaluationRepository.findByConventionId(conventionId).map(EvaluationResponse::de)
                .orElseThrow(() -> new ResourceNotFoundException("Ce stage n'a pas encore été évalué"));
    }

    // ===================== Système (scheduler) =====================

    /** RG33 : stage en cours sans rapport depuis 15 jours : l'étudiant et l'encadrant sont alertés. */
    @Transactional
    public int rappelerRapportsEnRetard() {
        int frequence = parametreService.entier(ParametreService.FREQUENCE_RAPPORT_JOURS);
        LocalDate aujourdhui = LocalDate.now();
        int n = 0;
        for (Convention c : conventionRepository.findByStatutOrderByIdAsc(StatutConvention.SIGNEE)) {
            if (aujourdhui.isBefore(c.getDateDebut()) || aujourdhui.isAfter(c.getDateFin())) continue;
            LocalDate dernier = rapportRepository.findByConventionIdOrderByDateDepotDesc(c.getId()).stream()
                    .findFirst().map(r -> r.getDateDepot().toLocalDate()).orElse(c.getDateDebut());
            if (dernier.plusDays(frequence).isBefore(aujourdhui)) {
                String msg = "Aucun rapport d'avancement depuis plus de " + frequence + " jours pour le stage de "
                        + c.getCandidature().getEtudiant().getNomComplet() + " (RG33).";
                notificationService.notifier(c.getCandidature().getEtudiant(), "RAPPORT_EN_RETARD", msg);
                affectationRepository.findByConventionId(c.getId())
                        .ifPresent(a -> notificationService.notifier(a.getEnseignant(), "RAPPORT_EN_RETARD", msg));
                n++;
            }
        }
        return n;
    }

    // ===================== Outils internes =====================

    private Convention trouverConvention(Long id) {
        return conventionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Convention " + id + " introuvable"));
    }

    private RapportAvancement trouverRapport(Long id) {
        return rapportRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Rapport " + id + " introuvable"));
    }

    // RG6 : étudiant concerné, entreprise, encadrant, membre du jury ou coordinateur de la filière
    private Convention conventionVisible(Long id) {
        Utilisateur u = utilisateurCourant.get();
        Convention c = trouverConvention(id);
        var cand = c.getCandidature();
        boolean ok = (u instanceof Etudiant && cand.getEtudiant().getId().equals(u.getId()))
                || (u instanceof Entreprise && cand.getOffre().getEntreprise().getId().equals(u.getId()))
                || (u instanceof Enseignant && (affectationRepository.existsByConventionIdAndEnseignantId(id, u.getId())
                        || soutenanceRepository.estMembreDuJury(id, u.getId())))
                || (u instanceof Coordinateur co && (co.getFiliere() == null
                        || co.getFiliere().getId().equals(cand.getEtudiant().getFiliere().getId())));
        if (!ok) throw new AccesRefuseException("Accès refusé à ce stage (RG6)");
        return c;
    }
}
