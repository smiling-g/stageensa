package ma.ensa.backend.soutenance;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.HashSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.context.ApplicationEventPublisher;

import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.authenticite.TypeDocument;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Dates;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionRepository;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.plagiat.RapportFinalDepose;
import ma.ensa.backend.referentiel.Salle;
import ma.ensa.backend.referentiel.SalleRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.RapportFinalResponse;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SalleRequest;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SoutenanceRequest;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SoutenanceResponse;
import ma.ensa.backend.suivi.Affectation;
import ma.ensa.backend.suivi.AffectationRepository;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.suivi.EvaluationTuteurRepository;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.SignatureService;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Module 6 : soutenances des PFE (F6.1 à F6.5, RG37 à RG43).
 * Rapport final -> planification (salle, jury, conflits) -> notes du jury -> PV validé (notes verrouillées).
 */
@Service
public class SoutenanceService {

    private final SoutenanceRepository soutenanceRepository;
    private final RapportFinalRepository rapportFinalRepository;
    private final ProcesVerbalRepository pvRepository;
    private final ConventionRepository conventionRepository;
    private final AffectationRepository affectationRepository;
    private final EvaluationTuteurRepository evaluationRepository;
    private final SalleRepository salleRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final ParametreService parametreService;
    private final NoteFinaleService noteFinaleService;
    private final ProcesVerbalPdfService pvPdfService;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;
    private final AuthenticiteService authenticiteService;
    private final ApplicationEventPublisher evenements;
    private final SignatureService signatureService;

    public SoutenanceService(SoutenanceRepository soutenanceRepository, RapportFinalRepository rapportFinalRepository,
            ProcesVerbalRepository pvRepository, ConventionRepository conventionRepository,
            AffectationRepository affectationRepository, EvaluationTuteurRepository evaluationRepository,
            SalleRepository salleRepository, UtilisateurRepository utilisateurRepository,
            UtilisateurCourant utilisateurCourant, ParametreService parametreService, NoteFinaleService noteFinaleService,
            ProcesVerbalPdfService pvPdfService, HistoriqueService historiqueService, NotificationService notificationService,
            AuthenticiteService authenticiteService, ApplicationEventPublisher evenements, SignatureService signatureService) {
        this.signatureService = signatureService;
        this.soutenanceRepository = soutenanceRepository;
        this.rapportFinalRepository = rapportFinalRepository;
        this.pvRepository = pvRepository;
        this.conventionRepository = conventionRepository;
        this.affectationRepository = affectationRepository;
        this.evaluationRepository = evaluationRepository;
        this.salleRepository = salleRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.parametreService = parametreService;
        this.noteFinaleService = noteFinaleService;
        this.pvPdfService = pvPdfService;
        this.historiqueService = historiqueService;
        this.notificationService = notificationService;
        this.authenticiteService = authenticiteService;
        this.evenements = evenements;
    }

    // ===================== Étudiant : rapport final (F6.1) =====================

    /** F6.1, RG37, RG38 : PFE uniquement, PDF <= 20 Mo, avant la soutenance (redépôt possible jusque-là). */
    @Transactional
    public RapportFinalResponse deposerRapportFinal(Long conventionId, MultipartFile fichier) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        Convention c = trouverConvention(conventionId);
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        if (!c.getCandidature().getEtudiant().getId().equals(etudiant.getId())) {
            throw new AccesRefuseException("Cette convention ne vous appartient pas (RG6)");
        }
        verifierPfeSigne(c);
        soutenanceRepository.findByConventionId(conventionId).ifPresent(s -> {
            if (!LocalDateTime.now().isBefore(s.getDateHeure())) {
                throw new BusinessException("Le rapport final doit être déposé avant la soutenance (RG38)");
            }
        });
        int maxMo = parametreService.entier(ParametreService.TAILLE_MAX_RAPPORT_MO);
        Fichier f = Fichiers.pdf(fichier, "Rapport final", maxMo * 1024L * 1024L);
        RapportFinal r = rapportFinalRepository.findByConventionId(conventionId).orElseGet(RapportFinal::new);
        r.setConvention(c);
        r.setFichier(f);
        r.setTailleOctets(f.getTaille());
        r.setDateDepot(LocalDateTime.now());
        rapportFinalRepository.save(r);
        // Ajout : analyse anti-plagiat, lancée une fois le dépôt enregistré
        evenements.publishEvent(new RapportFinalDepose(r.getId()));
        affectationRepository.findByConventionId(conventionId).ifPresent(a -> notificationService.notifier(a.getEnseignant(),
                "RAPPORT_FINAL", etudiant.getNomComplet() + " a déposé son rapport final."));
        return new RapportFinalResponse(r.getId(), conventionId, f.getNom(), r.getTailleOctets(), r.getDateDepot());
    }

    @Transactional(readOnly = true)
    public Fichier fichierRapportFinal(Long conventionId) {
        Convention c = trouverConvention(conventionId);
        verifierVisible(c);
        return rapportFinalRepository.findByConventionId(conventionId).map(r -> Fichiers.charger(r.getFichier()))
                .orElseThrow(() -> new ResourceNotFoundException("Aucun rapport final déposé"));
    }

    // ===================== Coordinateur : planification et jury (F6.2, F6.3, F6.4) =====================

    /** F6.2 à F6.4, RG37 à RG40 : planifie (ou replanifie) la soutenance et constitue le jury. */
    @Transactional
    public SoutenanceResponse planifier(SoutenanceRequest req) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Convention c = trouverConvention(req.conventionId());
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierFiliere(coord, c);
        verifierPfeSigne(c);
        Soutenance s = soutenanceRepository.findByConventionId(c.getId()).orElseGet(Soutenance::new);
        if (s.getId() != null && pvValide(s)) {
            throw new BusinessException("Le PV de cette soutenance est validé : elle ne peut plus être modifiée (RG43)");
        }
        // RG38 : rapport final déposé avant la soutenance
        if (rapportFinalRepository.findByConventionId(c.getId()).isEmpty()) {
            throw new BusinessException("L'étudiant n'a pas encore déposé son rapport final (RG38)");
        }
        if (!req.dateHeure().isAfter(LocalDateTime.now())) {
            throw new BusinessException("La date de soutenance doit être dans le futur");
        }
        if (!req.dateHeure().toLocalDate().isAfter(c.getDateFin())) {
            throw new BusinessException("La soutenance a lieu après la date de fin du stage (RG38)");
        }
        // RG39 : 3 enseignants distincts, dont l'encadrant pédagogique
        Affectation affectation = affectationRepository.findByConventionId(c.getId())
                .orElseThrow(() -> new BusinessException("Affectez d'abord un encadrant pédagogique : il fait partie du jury (RG39)"));
        Enseignant encadrant = affectation.getEnseignant();
        Enseignant president = enseignant(req.presidentId());
        Enseignant examinateur = enseignant(req.examinateurId());
        if (new HashSet<>(List.of(encadrant.getId(), president.getId(), examinateur.getId())).size() != 3) {
            throw new BusinessException("Le jury compte trois enseignants distincts, dont l'encadrant (RG39)");
        }
        Salle salle = salleRepository.findById(req.salleId())
                .orElseThrow(() -> new ResourceNotFoundException("Salle " + req.salleId() + " introuvable"));
        int duree = parametreService.entier(ParametreService.DUREE_SOUTENANCE_MINUTES);
        verifierConflits(s.getId(), req.dateHeure(), duree, salle, List.of(encadrant, president, examinateur));

        s.setConvention(c);
        s.setDateHeure(req.dateHeure());
        s.setDureeMinutes(duree);
        s.setSalle(salle);
        if (s.getJury() == null) s.setJury(new Jury());
        Jury jury = s.getJury();
        jury.getMembres().clear();
        jury.setDateConstitution(LocalDate.now());
        jury.getMembres().add(membre(jury, president, RoleJury.PRESIDENT));
        jury.getMembres().add(membre(jury, encadrant, RoleJury.ENCADRANT));
        jury.getMembres().add(membre(jury, examinateur, RoleJury.EXAMINATEUR));
        soutenanceRepository.save(s);

        // F6.4 : notification de l'étudiant et des membres du jury
        String msg = "Soutenance de " + c.getCandidature().getEtudiant().getNomComplet() + " le "
                + Dates.jourHeure(req.dateHeure()) + ", " + salle.getNom() + ".";
        notificationService.notifier(c.getCandidature().getEtudiant(), "SOUTENANCE_PLANIFIEE", msg);
        for (MembreJury m : jury.getMembres()) notificationService.notifier(m.getEnseignant(), "SOUTENANCE_PLANIFIEE", msg);
        historiqueService.tracer(coord, "Soutenance planifiée", msg);
        return reponse(s);
    }

    /** RG40 : aucune salle ni aucun enseignant dans deux soutenances qui se chevauchent. */
    private void verifierConflits(Long idCourant, LocalDateTime debut, int duree, Salle salle, List<Enseignant> jury) {
        LocalDateTime fin = debut.plusMinutes(duree);
        for (Soutenance autre : soutenanceRepository.findByDateHeureBetween(debut.minusDays(1), fin)) {
            if (autre.getId().equals(idCourant)) continue;
            boolean chevauche = autre.getDateHeure().isBefore(fin) && debut.isBefore(autre.getDateFin());
            if (!chevauche) continue;
            if (autre.getSalle().getId().equals(salle.getId())) {
                throw new BusinessException("La salle " + salle.getNom() + " est déjà occupée sur ce créneau (RG40)");
            }
            for (MembreJury m : autre.getJury().getMembres()) {
                for (Enseignant e : jury) {
                    if (m.getEnseignant().getId().equals(e.getId())) {
                        throw new BusinessException(e.getNomComplet() + " est déjà dans un jury sur ce créneau (RG40)");
                    }
                }
            }
        }
    }

    /** F6.3 : planning des soutenances (coordinateur : sa filière ; enseignant : ses jurys ; étudiant : la sienne). */
    @Transactional(readOnly = true)
    public List<SoutenanceResponse> planning(Long anneeId) {
        Utilisateur u = utilisateurCourant.get();
        List<Soutenance> liste;
        if (u instanceof Coordinateur co) {
            liste = soutenanceRepository.findAllByOrderByDateHeureAsc().stream().filter(s -> concerneFiliere(co, s.getConvention())).toList();
        } else if (u instanceof Enseignant e) {
            liste = soutenanceRepository.findParMembreJury(e.getId());
        } else if (u instanceof Etudiant et) {
            liste = soutenanceRepository.findAllByOrderByDateHeureAsc().stream()
                    .filter(s -> s.getConvention().getCandidature().getEtudiant().getId().equals(et.getId())).toList();
        } else {
            throw new AccesRefuseException("Accès réservé aux coordinateurs, enseignants et étudiants");
        }
        return reponses(liste.stream().filter(s -> anneeId == null || s.getConvention().getAnneeUniversitaire().getId().equals(anneeId)).toList());
    }

    @Transactional(readOnly = true)
    public SoutenanceResponse detail(Long id) {
        Soutenance s = trouver(id);
        verifierVisible(s.getConvention());
        return reponse(s);
    }

    @Transactional
    public Salle creerSalle(SalleRequest req) {
        utilisateurCourant.coordinateur();
        return salleRepository.save(new Salle(req.nom().trim(), req.capacite()));
    }

    // ===================== Jury : notes (F6.5) =====================

    /** F6.5, RG43 : chaque membre du jury saisit sa note, après le début de la soutenance et tant que le PV n'est pas validé. */
    @Transactional
    public SoutenanceResponse noter(Long id, double note) {
        Enseignant e = utilisateurCourant.enseignant();
        Soutenance s = trouver(id);
        s.getConvention().getAnneeUniversitaire().verifierOuverte(); // RG48
        MembreJury membre = s.getJury().getMembres().stream().filter(m -> m.getEnseignant().getId().equals(e.getId()))
                .findFirst().orElseThrow(() -> new AccesRefuseException("Vous n'êtes pas membre de ce jury (RG6)"));
        if (LocalDateTime.now().isBefore(s.getDateHeure())) {
            throw new BusinessException("Les notes se saisissent à partir du début de la soutenance");
        }
        if (pvValide(s)) {
            throw new BusinessException("Le PV est validé : les notes sont verrouillées. Demandez un déverrouillage motivé au coordinateur (RG43)");
        }
        membre.setNote(note);
        return reponse(s);
    }

    // ===================== Coordinateur : PV (F6.5, RG41 à RG43) =====================

    /** RG41 à RG43 : calcule la note finale, génère le PV en PDF et verrouille les notes. */
    @Transactional
    public SoutenanceResponse validerPv(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Soutenance s = trouver(id);
        Convention c = s.getConvention();
        c.getAnneeUniversitaire().verifierOuverte(); // RG48
        verifierFiliere(coord, c);
        if (pvValide(s)) throw new BusinessException("Le PV est déjà validé (RG43)");
        Double moyenneJury = noteFinaleService.moyenneJury(s);
        if (moyenneJury == null) throw new BusinessException("Les trois membres du jury doivent avoir saisi leur note (F6.5)");
        EvaluationTuteur evaluation = evaluationRepository.findByConventionId(c.getId())
                .orElseThrow(() -> new BusinessException("Le tuteur n'a pas encore évalué le stage : la note finale en dépend (RG41)"));
        noteFinaleService.calculer(c, evaluation, s);
        ProcesVerbal pv = pvRepository.findBySoutenanceId(id).orElseGet(ProcesVerbal::new);
        pv.setSoutenance(s);
        pv.setValide(true);
        pv.setDateValidation(LocalDateTime.now());
        pvRepository.save(pv);
        // Le nouveau PV remplace le précédent (s'il y a eu un déverrouillage des notes)
        emettrePv(pv, moyenneJury, evaluation, true, coord);
        historiqueService.enregistrer(coord, "PROCES_VERBAL", pv.getId(), Decision.VALIDE, null);
        notificationService.notifier(c.getCandidature().getEtudiant(), "RESULTAT_PFE", "Votre note finale est " + c.getNoteFinale()
                + "/20 : " + (Boolean.TRUE.equals(c.getAdmis()) ? "admis(e)" : "ajourné(e)") + ".");
        return reponse(s);
    }

    /** RG43 : modification des notes sur demande motivée : le coordinateur déverrouille le PV (historisé). */
    @Transactional
    public SoutenanceResponse deverrouiller(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateurDeFiliere();
        Soutenance s = trouver(id);
        verifierFiliere(coord, s.getConvention());
        s.getConvention().getAnneeUniversitaire().verifierOuverte(); // RG48
        ProcesVerbal pv = pvRepository.findBySoutenanceId(id).filter(ProcesVerbal::isValide)
                .orElseThrow(() -> new BusinessException("Seul un PV validé peut être déverrouillé (RG43)"));
        pv.setValide(false);
        historiqueService.enregistrer(coord, "PROCES_VERBAL", pv.getId(), Decision.REFUSE, "Déverrouillage : " + motif.trim());
        for (MembreJury m : s.getJury().getMembres()) {
            notificationService.notifier(m.getEnseignant(), "PV_DEVERROUILLE",
                    "Le PV de " + s.getConvention().getCandidature().getEtudiant().getNomComplet()
                            + " est déverrouillé : " + motif.trim());
        }
        return reponse(s);
    }

    @Transactional
    public Fichier pdfPv(Long id, boolean vierge) {
        Fichier electronique = pdfPv(id); // vérifie aussi les droits
        ProcesVerbal pv = pvRepository.findBySoutenanceId(id).orElseThrow();
        return vierge && pv.getPdfVierge() != null ? Fichiers.charger(pv.getPdfVierge()) : electronique;
    }

    @Transactional
    public Fichier pdfPv(Long id) {
        // Le PV contient la note de chaque membre du jury : il est réservé au coordinateur
        Coordinateur coord = utilisateurCourant.coordinateur();
        Soutenance s = trouver(id);
        verifierFiliere(coord, s.getConvention());
        ProcesVerbal pv = pvRepository.findBySoutenanceId(id).filter(p -> p.getPdf() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Le PV est généré à sa validation"));
        Fichier actuel = Fichiers.charger(pv.getPdf());
        var evaluation = evaluationRepository.findByConventionId(s.getConvention().getId());
        Double moyenneJury = noteFinaleService.moyenneJury(s);
        if (pv.isValide() && evaluation.isPresent() && moyenneJury != null && !authenticiteService.estEnregistre(actuel.getContenu())) {
            // PV émis avant l'ajout du QR code : empreinte gardée, puis régénéré une fois avec le QR code
            authenticiteService.enregistrerAncien(TypeDocument.PROCES_VERBAL, s.getConvention(), actuel.getContenu());
            return emettrePv(pv, moyenneJury, evaluation.get(), false, null);
        }
        return actuel;
    }

    /**
     * PDF du PV avec son code et son QR code de vérification, enregistré dans le registre des documents.
     * @param signataire coordinateur de la filière qui valide (null : tout le monde signe à la main)
     */
    private Fichier emettrePv(ProcesVerbal pv, Double moyenneJury, EvaluationTuteur evaluation, boolean remplacerAnciens,
            Coordinateur signataire) {
        Convention c = pv.getSoutenance().getConvention();
        var verification = authenticiteService.nouvelleVerification();
        LocalDate dateValidation = pv.getDateValidation() == null ? LocalDate.now() : pv.getDateValidation().toLocalDate();
        boolean enLigne = signataire != null;
        Coordinateur coord = signatureService.coordinateurFiliere(signataire, c.getCandidature().getEtudiant().getFiliere());
        byte[] octets = pvPdfService.generer(pv.getSoutenance(), moyenneJury, evaluation, verification, dateValidation,
                enLigne ? signatureService.filiere(coord, dateValidation) : signatureService.filiereALaMain(coord),
                enLigne ? signatureService.ecole("Pour l'école", dateValidation) : null);
        byte[] vierge = pvPdfService.generer(pv.getSoutenance(), moyenneJury, evaluation, verification, dateValidation,
                signatureService.filiereALaMain(coord), null);
        Fichier f = new Fichier("PV-" + c.getNumero() + ".pdf", "application/pdf", octets);
        pv.setPdf(f);
        pv.setPdfVierge(Fichiers.vierge("PV-" + c.getNumero(), vierge));
        authenticiteService.enregistrer(verification, TypeDocument.PROCES_VERBAL, c, octets, vierge, remplacerAnciens);
        return f;
    }

    // ===================== Outils internes =====================

    private SoutenanceResponse reponse(Soutenance s) {
        return reponses(List.of(s)).getFirst();
    }

    /** Les PV et les évaluations sont lus une seule fois pour toute la liste. */
    private List<SoutenanceResponse> reponses(List<Soutenance> liste) {
        if (liste.isEmpty()) return List.of();
        Map<Long, ProcesVerbal> pvs = pvRepository.findBySoutenanceIdIn(liste.stream().map(Soutenance::getId).toList()).stream()
                .collect(Collectors.toMap(p -> p.getSoutenance().getId(), p -> p));
        Set<Long> evaluees = Set.copyOf(evaluationRepository.conventionsEvaluees(liste.stream().map(s -> s.getConvention().getId()).toList()));
        return liste.stream().map(s -> reponse(s, Optional.ofNullable(pvs.get(s.getId())), evaluees.contains(s.getConvention().getId()))).toList();
    }

    private SoutenanceResponse reponse(Soutenance s, Optional<ProcesVerbal> pv, boolean stageEvalue) {
        // Confidentialité : chaque membre du jury voit sa note et la moyenne, jamais celles des autres ;
        // l'étudiant voit la moyenne et le résultat ; seul le coordinateur voit le détail et le PV
        Utilisateur u = utilisateurCourant.get();
        boolean coordinateur = u instanceof Coordinateur;
        boolean valide = pv.map(ProcesVerbal::isValide).orElse(false);
        Double moyenne = u instanceof Etudiant && !valide ? null : noteFinaleService.moyenneJury(s); // rien avant le PV
        return SoutenanceResponse.de(s, moyenne, valide,
                coordinateur && pv.map(p -> p.getPdf() != null).orElse(false), stageEvalue,
                m -> coordinateur || m.getEnseignant().getId().equals(u.getId()));
    }

    private boolean pvValide(Soutenance s) {
        return s.getId() != null && pvRepository.findBySoutenanceId(s.getId()).map(ProcesVerbal::isValide).orElse(false);
    }

    private static MembreJury membre(Jury jury, Enseignant e, RoleJury role) {
        MembreJury m = new MembreJury();
        m.setJury(jury);
        m.setEnseignant(e);
        m.setRole(role);
        return m;
    }

    private Enseignant enseignant(Long id) {
        return utilisateurRepository.findById(id).filter(u -> u instanceof Enseignant).map(u -> (Enseignant) u)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant " + id + " introuvable"));
    }

    private void verifierPfeSigne(Convention c) {
        if (c.getCandidature().getOffre().getType() != TypeOffre.PFE) {
            throw new BusinessException("Seuls les PFE donnent lieu à une soutenance (RG37)");
        }
        if (c.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("La convention du PFE doit être SIGNEE");
        }
    }

    private Soutenance trouver(Long id) {
        return soutenanceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Soutenance " + id + " introuvable"));
    }

    private Convention trouverConvention(Long id) {
        return conventionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Convention " + id + " introuvable"));
    }

    private boolean concerneFiliere(Coordinateur co, Convention c) {
        return co.getFiliere() == null || co.getFiliere().getId().equals(c.getCandidature().getEtudiant().getFiliere().getId());
    }

    private void verifierFiliere(Coordinateur co, Convention c) {
        if (!concerneFiliere(co, c)) throw new AccesRefuseException("Cette convention ne concerne pas votre filière (RG6)");
    }

    // RG6 : étudiant concerné, encadrant, membre du jury, coordinateur de la filière
    private void verifierVisible(Convention c) {
        Utilisateur u = utilisateurCourant.get();
        boolean ok = (u instanceof Etudiant && c.getCandidature().getEtudiant().getId().equals(u.getId()))
                || (u instanceof Enseignant && (affectationRepository.existsByConventionIdAndEnseignantId(c.getId(), u.getId())
                        || soutenanceRepository.estMembreDuJury(c.getId(), u.getId())))
                || (u instanceof Coordinateur co && concerneFiliere(co, c));
        if (!ok) throw new AccesRefuseException("Accès refusé à cette soutenance (RG6)");
    }
}
