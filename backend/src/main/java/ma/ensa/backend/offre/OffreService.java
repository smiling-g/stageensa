package ma.ensa.backend.offre;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.candidature.CandidatureRepository;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.PageResponse;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.offre.dto.OffreRequest;
import ma.ensa.backend.offre.dto.OffreResponse;
import ma.ensa.backend.offre.dto.RecommandationResponse;
import ma.ensa.backend.commun.Compatibilite;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Role;
import java.util.Comparator;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.referentiel.CompetenceRepository;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.referentiel.FiliereRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.StatutCompteEntreprise;

/**
 * Module 2 : gestion des offres (F2.1 à F2.4).
 * Cycle de vie (RG9, diagramme D5) : BROUILLON -> EN_ATTENTE -> PUBLIEE -> CLOTUREE, et EN_ATTENTE -> REFUSEE -> BROUILLON.
 */
@Service
public class OffreService {

    /** La liste des offres s'agrandit par étapes : au plus 500 offres en une réponse. */
    private static final int TAILLE_MAX = 500;

    private final OffreRepository offreRepository;
    private final CandidatureRepository candidatureRepository;
    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final ParametreService parametreService;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;

    public OffreService(OffreRepository offreRepository, CandidatureRepository candidatureRepository,
            FiliereRepository filiereRepository, CompetenceRepository competenceRepository,
            AnneeUniversitaireRepository anneeRepository, UtilisateurCourant utilisateurCourant,
            ParametreService parametreService, HistoriqueService historiqueService,
            NotificationService notificationService) {
        this.offreRepository = offreRepository;
        this.candidatureRepository = candidatureRepository;
        this.filiereRepository = filiereRepository;
        this.competenceRepository = competenceRepository;
        this.anneeRepository = anneeRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.parametreService = parametreService;
        this.historiqueService = historiqueService;
        this.notificationService = notificationService;
    }

    // ===================== Lecture =====================

    /** F2.4 : entreprises qui ont au moins une offre visible (liste du filtre « entreprise » du catalogue). */
    @Transactional(readOnly = true)
    public List<OffreResponse.EntrepriseResume> entreprisesDuCatalogue() {
        Specification<Offre> spec = Specification.allOf(OffreSpecifications.visibles(),
                OffreSpecifications.pourFiliere(filiereDeLEtudiant()), OffreSpecifications.parmiTypes(typesDeLEtudiant()));
        return offreRepository.findAll(spec).stream()
                .map(o -> o.getEntreprise())
                .distinct()
                .sorted(java.util.Comparator.comparing(e -> e.getRaisonSociale().toLowerCase()))
                .map(e -> new OffreResponse.EntrepriseResume(e.getId(), e.getRaisonSociale(), e.getSecteur(), e.getVille()))
                .toList();
    }

    /**
     * F2.4 : catalogue paginé avec filtres. RG11 : seulement les offres visibles. Un étudiant ne voit que les offres
     * de sa filière, validées par son coordinateur, pour son année d'étude et les suivantes (RG16 renforcée).
     */
    @Transactional(readOnly = true)
    public PageResponse<OffreResponse> catalogue(TypeOffre type, String ville, Long entrepriseId, Long competenceId,
            Long filiereId, String motCle, int page, int taille) {
        return catalogue(type, ville, entrepriseId, competenceId, filiereId, null, motCle, page, taille);
    }

    /** Tri « Plus compatibles » : toutes les pages sont classées ensemble, pas seulement les offres affichées. */
    @Transactional(readOnly = true)
    public PageResponse<OffreResponse> catalogue(TypeOffre type, String ville, Long entrepriseId, Long competenceId,
            Long filiereId, Integer dureeMois, String motCle, boolean parCompatibilite, int page, int taille) {
        if (!parCompatibilite || utilisateurCourant.get().getRole() != Role.ETUDIANT) {
            return catalogue(type, ville, entrepriseId, competenceId, filiereId, dureeMois, motCle, page, taille);
        }
        var competences = utilisateurCourant.etudiant().getCompetences();
        var classees = offreRepository.findAll(criteres(type, ville, entrepriseId, competenceId, filiereDeLEtudiant(), dureeMois, motCle),
                Sort.by("dateLimite").ascending()).stream()
                .map(o -> new Score(o, Compatibilite.taux(competences, o.getCompetences())))
                .sorted(Comparator.comparing(s -> s.taux() == null ? 0 : -s.taux()))
                .map(s -> OffreResponse.de(s.offre())).toList();
        int t = Math.min(Math.max(taille, 1), TAILLE_MAX);
        int p = Math.max(page, 0);
        int debut = Math.min(p * t, classees.size());
        return new PageResponse<>(classees.subList(debut, Math.min(debut + t, classees.size())), p, t, classees.size(),
                (classees.size() + t - 1) / t);
    }

    @Transactional(readOnly = true)
    public PageResponse<OffreResponse> catalogue(TypeOffre type, String ville, Long entrepriseId, Long competenceId,
            Long filiereId, Integer dureeMois, String motCle, int page, int taille) {
        Long filiereEtudiant = filiereDeLEtudiant();
        if (filiereEtudiant != null) filiereId = filiereEtudiant;
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(taille, 1), TAILLE_MAX),
                Sort.by("dateLimite").ascending());
        return PageResponse.de(offreRepository.findAll(
                criteres(type, ville, entrepriseId, competenceId, filiereId, dureeMois, motCle), pageable).map(OffreResponse::de));
    }

    private Specification<Offre> criteres(TypeOffre type, String ville, Long entrepriseId, Long competenceId,
            Long filiereId, Integer dureeMois, String motCle) {
        return Specification.allOf(
                OffreSpecifications.visibles(),
                OffreSpecifications.parmiTypes(typesDeLEtudiant()),
                OffreSpecifications.deType(type),
                OffreSpecifications.aVille(ville),
                OffreSpecifications.deEntreprise(entrepriseId),
                OffreSpecifications.exigeCompetence(competenceId),
                OffreSpecifications.pourFiliere(filiereId),
                OffreSpecifications.deDuree(dureeMois),
                OffreSpecifications.contient(motCle));
    }

    /**
     * Valeur ajoutée « Recommandé pour vous » : les offres visibles (RG11) de la filière de l'étudiant, du type
     * de stage de son année (RG16), auxquelles il n'a pas encore postulé (RG15), classées par taux de compatibilité avec ses
     * compétences puis par date limite la plus proche. Seules les offres compatibles à au moins 1 % sont proposées.
     */
    @Transactional(readOnly = true)
    public List<RecommandationResponse> recommandees(int nombre) {
        Etudiant etudiant = utilisateurCourant.etudiant();
        if (etudiant.getCompetences().isEmpty()) return List.of();
        Specification<Offre> spec = Specification.allOf(
                OffreSpecifications.visibles(),
                OffreSpecifications.pourFiliere(etudiant.getFiliere().getId()));
        return offreRepository.findAll(spec).stream()
                .filter(o -> o.getType() == etudiant.typeDeStage())
                .filter(o -> !candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), o.getId()))
                .map(o -> new Score(o, Compatibilite.taux(etudiant.getCompetences(), o.getCompetences())))
                .filter(s -> s.taux() != null && s.taux() > 0)
                .sorted(Comparator.comparing(Score::taux).reversed()
                        .thenComparing(s -> s.offre().getDateLimite()))
                .limit(Math.max(1, Math.min(nombre, 6)))
                .map(s -> new RecommandationResponse(OffreResponse.de(s.offre()), s.taux()))
                .toList();
    }

    /** Une offre et son taux de compatibilité avec l'étudiant (null si l'offre ne demande aucune compétence). */
    private record Score(Offre offre, Integer taux) {
    }

    /** Détail d'une offre. RG6 / RG11 : un étudiant ne voit que les offres visibles. */
    @Transactional(readOnly = true)
    public OffreResponse detail(Long id) {
        Offre offre = trouver(id);
        var u = utilisateurCourant.get();
        boolean proprietaire = u instanceof Entreprise e && e.getId().equals(offre.getEntreprise().getId());
        boolean coordinateur = u instanceof Coordinateur;
        if (u instanceof Etudiant etudiant && !offre.estVisiblePour(etudiant)) {
            throw new ResourceNotFoundException("Offre introuvable ou non publiée pour votre filière et votre année (RG11)");
        }
        if (!proprietaire && !coordinateur && !offre.estVisible()) {
            throw new ResourceNotFoundException("Offre introuvable ou non publiée (RG11)");
        }
        return OffreResponse.de(offre);
    }

    /** Les offres de l'entreprise connectée (RG6). */
    @Transactional(readOnly = true)
    public List<OffreResponse> mesOffres() {
        Entreprise entreprise = utilisateurCourant.entreprise();
        return offreRepository.findByEntrepriseIdOrderByDateCreationDesc(entreprise.getId())
                .stream().map(OffreResponse::de).toList();
    }

    /**
     * F2.3 : offres qui attendent une décision. Un coordinateur de filière voit celles où sa filière est encore en
     * attente (même si une autre filière l'a déjà publiée) ; le coordinateur général les consulte toutes.
     */
    @Transactional(readOnly = true)
    public List<OffreResponse> enAttente() {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        return java.util.stream.Stream.of(StatutOffre.EN_ATTENTE, StatutOffre.PUBLIEE)
                .flatMap(s -> offreRepository.findByStatutOrderByDateCreationAsc(s).stream())
                .filter(o -> o.getValidations().stream().anyMatch(v -> v.getStatut() == StatutValidationFiliere.EN_ATTENTE
                        && (coordinateur.getFiliere() == null || v.getFiliere().getId().equals(coordinateur.getFiliere().getId()))))
                .sorted(Comparator.comparing(Offre::getDateCreation))
                .map(OffreResponse::de).toList();
    }

    /** Toutes les offres déposées que le coordinateur suit : celles de sa filière, ou toutes (RG6). Un brouillon reste à l'entreprise. */
    @Transactional(readOnly = true)
    public List<OffreResponse> suivi() {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        return offreRepository.deposees(coordinateur.getFiliere() == null ? -1L : coordinateur.getFiliere().getId())
                .stream().map(OffreResponse::de).toList();
    }

    // ===================== Entreprise =====================

    /** F2.1, F2.2 : création en brouillon. */
    @Transactional
    public OffreResponse creer(OffreRequest req) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Offre offre = new Offre();
        offre.setEntreprise(entreprise);
        offre.setAnneeUniversitaire(anneeCourante());
        remplir(offre, req);
        return OffreResponse.de(offreRepository.save(offre));
    }

    /**
     * F2.2 : modification. En BROUILLON tout est modifiable.
     * RG12 : une offre PUBLIEE ne change plus que sa description et sa date limite.
     */
    @Transactional
    public OffreResponse modifier(Long id, OffreRequest req) {
        Offre offre = offreDeLEntreprise(id);
        verifierAnneeOuverte(offre);
        switch (offre.getStatut()) {
            case BROUILLON -> remplir(offre, req);
            case PUBLIEE -> {
                boolean essentielModifie = offre.getType() != req.type()
                        || offre.getDureeMois() != req.dureeMois()
                        || !offre.getDateDebut().equals(req.dateDebut())
                        || !offre.getDateFin().equals(req.dateFin())
                        || offre.getNombrePlaces() != req.nombrePlaces()
                        || !offre.getTitre().equals(req.titre())
                        || !Objects.equals(offre.getLieu(), req.lieu());
                if (essentielModifie) {
                    throw new BusinessException("Une offre publiée ne peut plus changer de type, durée, dates, places, titre ni lieu : "
                            + "seules la description et la date limite peuvent évoluer (RG12)");
                }
                verifierDateLimite(req.dateLimite(), offre.getDateDebut());
                offre.setDescription(req.description());
                offre.setDateLimite(req.dateLimite());
            }
            default -> throw new BusinessException("Une offre " + offre.getStatut()
                    + " ne peut pas être modifiée (RG9). Seul un brouillon est modifiable.");
        }
        return OffreResponse.de(offre);
    }

    /** F2.2, RG9 : BROUILLON -> EN_ATTENTE, avec contrôle des règles RG3, RG7, RG8, RG10. */
    @Transactional
    public OffreResponse soumettre(Long id) {
        Offre offre = offreDeLEntreprise(id);
        verifierStatut(offre, StatutOffre.BROUILLON, "soumise");
        verifierAnneeOuverte(offre);
        // RG3 : l'entreprise doit être validée par le coordinateur pour publier
        if (offre.getEntreprise().getStatutCompte() != StatutCompteEntreprise.VALIDE) {
            throw new BusinessException("Votre compte entreprise n'est pas encore validé par le coordinateur (RG3)");
        }
        // RG7 : au moins une filière
        if (offre.getFilieres().isEmpty()) {
            throw new BusinessException("Une offre doit s'adresser à au moins une filière (RG7)");
        }
        // RG8 : durée selon le type
        int min = parametreService.entier("offre.duree_min." + offre.getType());
        int max = parametreService.entier("offre.duree_max." + offre.getType());
        if (offre.getDureeMois() < min || offre.getDureeMois() > max) {
            throw new BusinessException("Durée de " + offre.getDureeMois() + " mois refusée : un "
                    + offre.getType() + " dure de " + min + " à " + max + " mois (RG8)");
        }
        if (!offre.getDateFin().isAfter(offre.getDateDebut())) {
            throw new BusinessException("La date de fin doit être après la date de début");
        }
        // RG10 : date limite après aujourd'hui et avant le début du stage
        verifierDateLimite(offre.getDateLimite(), offre.getDateDebut());
        offre.setStatut(StatutOffre.EN_ATTENTE);
        offre.setMotifRefus(null);
        // F2.3 : une décision à prendre par filière concernée
        offre.getValidations().clear();
        offreRepository.flush();
        offre.getFilieres().forEach(f -> offre.getValidations().add(new ValidationFiliere(offre, f, StatutValidationFiliere.EN_ATTENTE)));
        historiqueService.tracer(offre.getEntreprise(), "Soumission d'offre", "Offre n° " + offre.getId() + " « " + offre.getTitre() + " »");
        return OffreResponse.de(offre);
    }

    /** RG9 : après un refus, l'entreprise corrige son offre (REFUSEE -> BROUILLON). */
    @Transactional
    public OffreResponse corriger(Long id) {
        Offre offre = offreDeLEntreprise(id);
        verifierStatut(offre, StatutOffre.REFUSEE, "corrigée");
        offre.setStatut(StatutOffre.BROUILLON);
        return OffreResponse.de(offre);
    }

    /** Clôture manuelle par l'entreprise : PUBLIEE -> CLOTUREE. */
    @Transactional
    public OffreResponse cloturer(Long id) {
        Offre offre = offreDeLEntreprise(id);
        verifierStatut(offre, StatutOffre.PUBLIEE, "clôturée");
        offre.setStatut(StatutOffre.CLOTUREE);
        historiqueService.tracer(offre.getEntreprise(), "Clôture d'offre", "Offre n° " + offre.getId() + " « " + offre.getTitre() + " »");
        return OffreResponse.de(offre);
    }

    /**
     * Suppression. Un brouillon (ou une offre refusée) est supprimé.
     * RG14 : une offre publiée n'est jamais supprimée, elle est clôturée.
     * Retourne null si l'offre a été supprimée, sinon l'offre clôturée.
     */
    @Transactional
    public OffreResponse supprimer(Long id) {
        Offre offre = offreDeLEntreprise(id);
        switch (offre.getStatut()) {
            case BROUILLON, REFUSEE -> {
                if (candidatureRepository.existsByOffreId(id)) {
                    throw new BusinessException("Une offre ayant reçu une candidature ne peut pas être supprimée (RG14)");
                }
                offreRepository.delete(offre);
                return null;
            }
            case PUBLIEE -> {
                offre.setStatut(StatutOffre.CLOTUREE);
                return OffreResponse.de(offre);
            }
            default -> throw new BusinessException("Une offre " + offre.getStatut() + " ne peut pas être supprimée");
        }
    }

    // ===================== Coordinateur =====================

    /**
     * F2.3, RG9 : le coordinateur valide l'offre pour SA filière. Dès qu'une filière l'a validée, l'offre est PUBLIEE,
     * mais seuls les étudiants des filières qui l'ont validée la voient. RG44 : notification. RG45 : historique.
     */
    @Transactional
    public OffreResponse valider(Long id) {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        Offre offre = trouver(id);
        ValidationFiliere ligne = ligneADecider(offre, coordinateur, "validée");
        ligne.decider(coordinateur, StatutValidationFiliere.VALIDEE, null);
        offre.setStatut(StatutOffre.PUBLIEE);
        offre.setMotifRefus(null);
        String filiere = ligne.getFiliere().getCode();
        historiqueService.enregistrer(coordinateur, "OFFRE", offre.getId(), Decision.VALIDE, "Filière " + filiere);
        notificationService.notifier(offre.getEntreprise(), "OFFRE_VALIDEE",
                "Votre offre « " + offre.getTitre() + " » est publiée pour les étudiants de la filière " + filiere + ".");
        return OffreResponse.de(offre);
    }

    /**
     * F2.3, RG9 : refus pour SA filière, motif obligatoire. L'offre reste visible pour les filières qui l'ont validée ;
     * elle n'est REFUSEE que lorsque toutes ses filières l'ont refusée.
     */
    @Transactional
    public OffreResponse refuser(Long id, String motif) {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        Offre offre = trouver(id);
        ValidationFiliere ligne = ligneADecider(offre, coordinateur, "refusée");
        if (motif == null || motif.isBlank()) {
            throw new BusinessException("Le motif du refus est obligatoire (RG9)");
        }
        ligne.decider(coordinateur, StatutValidationFiliere.REFUSEE, motif.trim());
        String filiere = ligne.getFiliere().getCode();
        boolean toutesRefusees = offre.getValidations().stream().allMatch(v -> v.getStatut() == StatutValidationFiliere.REFUSEE);
        if (toutesRefusees) {
            offre.setStatut(StatutOffre.REFUSEE);
            offre.setMotifRefus(offre.getValidations().stream()
                    .map(v -> v.getFiliere().getCode() + " : " + v.getMotif()).collect(java.util.stream.Collectors.joining(" ; ")));
        }
        historiqueService.enregistrer(coordinateur, "OFFRE", offre.getId(), Decision.REFUSE, "Filière " + filiere + " : " + motif.trim());
        notificationService.notifier(offre.getEntreprise(), "OFFRE_REFUSEE",
                "Votre offre « " + offre.getTitre() + " » est refusée pour la filière " + filiere + " : " + motif.trim());
        return OffreResponse.de(offre);
    }

    /**
     * La ligne de la filière du coordinateur, encore en attente. Le coordinateur général ne valide pas les offres :
     * chaque coordinateur de filière décide pour sa filière (RG6).
     */
    private ValidationFiliere ligneADecider(Offre offre, Coordinateur coordinateur, String action) {
        if (coordinateur.getFiliere() == null) {
            throw new AccesRefuseException("Le coordinateur général consulte les offres sans les valider : "
                    + "chaque coordinateur de filière décide pour sa filière");
        }
        ValidationFiliere ligne = offre.validationPour(coordinateur.getFiliere());
        if (ligne == null) {
            throw new AccesRefuseException("Cette offre ne concerne pas votre filière (RG6)");
        }
        if (offre.getStatut() != StatutOffre.EN_ATTENTE && offre.getStatut() != StatutOffre.PUBLIEE) {
            throw new BusinessException("Une offre " + offre.getStatut() + " ne peut pas être " + action + " (RG9)");
        }
        if (ligne.getStatut() != StatutValidationFiliere.EN_ATTENTE) {
            throw new BusinessException("Vous avez déjà " + (ligne.getStatut() == StatutValidationFiliere.VALIDEE ? "validé" : "refusé")
                    + " cette offre pour la filière " + coordinateur.getFiliere().getCode());
        }
        return ligne;
    }

    // Filière de l'utilisateur connecté s'il est étudiant, sinon null (pas de restriction)
    private Long filiereDeLEtudiant() {
        return utilisateurCourant.estConnecte() && utilisateurCourant.get() instanceof Etudiant e && e.getFiliere() != null ? e.getFiliere().getId() : null;
    }

    private List<TypeOffre> typesDeLEtudiant() {
        return utilisateurCourant.estConnecte() && utilisateurCourant.get() instanceof Etudiant e ? e.typesVisibles() : null;
    }

    // ===================== Système (appelé par le scheduler) =====================

    /** RG13 : clôture des offres publiées dont la date limite est dépassée. Retourne le nombre clôturé. */
    @Transactional
    public int cloturerOffresEchues() {
        List<Offre> echues = offreRepository.findByStatutOrderByDateCreationAsc(StatutOffre.PUBLIEE).stream()
                .filter(o -> o.getDateLimite().isBefore(LocalDate.now())).toList();
        echues.forEach(o -> o.setStatut(StatutOffre.CLOTUREE));
        return echues.size();
    }

    // ===================== Outils internes =====================

    public Offre trouver(Long id) {
        return offreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Offre " + id + " introuvable"));
    }

    // RG6 : une entreprise n'agit que sur ses propres offres
    private Offre offreDeLEntreprise(Long id) {
        Entreprise entreprise = utilisateurCourant.entreprise();
        Offre offre = trouver(id);
        if (!offre.getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Cette offre ne vous appartient pas (RG6)");
        }
        return offre;
    }

    private void remplir(Offre offre, OffreRequest req) {
        offre.setTitre(req.titre().trim());
        offre.setDescription(req.description());
        offre.setType(req.type());
        offre.setDureeMois(req.dureeMois());
        offre.setDateDebut(req.dateDebut());
        offre.setDateFin(req.dateFin());
        offre.setLieu(req.lieu().trim());
        offre.setNombrePlaces(req.nombrePlaces());
        offre.setDateLimite(req.dateLimite());
        offre.setFilieres(chargerFilieres(req.filiereIds()));
        offre.setCompetences(chargerCompetences(req.competenceIds()));
    }

    private Set<Filiere> chargerFilieres(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        List<Filiere> trouvees = filiereRepository.findAllById(ids);
        if (trouvees.size() != ids.size()) throw new ResourceNotFoundException("Filière introuvable");
        return new HashSet<>(trouvees);
    }

    private Set<Competence> chargerCompetences(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return new HashSet<>();
        List<Competence> trouvees = competenceRepository.findAllById(ids);
        if (trouvees.size() != ids.size()) throw new ResourceNotFoundException("Compétence introuvable");
        return new HashSet<>(trouvees);
    }

    private void verifierDateLimite(LocalDate dateLimite, LocalDate dateDebut) {
        if (!dateLimite.isAfter(LocalDate.now()) || !dateLimite.isBefore(dateDebut)) {
            throw new BusinessException("La date limite doit être après aujourd'hui et avant la date de début du stage (RG10)");
        }
    }

    private void verifierStatut(Offre offre, StatutOffre attendu, String action) {
        if (offre.getStatut() != attendu) {
            throw new BusinessException("Une offre " + offre.getStatut() + " ne peut pas être " + action
                    + " : elle doit être " + attendu + " (RG9)");
        }
    }

    // RG48 : les données d'une année clôturée sont en lecture seule
    private void verifierAnneeOuverte(Offre offre) {
        if (offre.getAnneeUniversitaire().isCloturee()) {
            throw new BusinessException("L'année " + offre.getAnneeUniversitaire().getLibelle()
                    + " est clôturée : ses données sont en lecture seule (RG48)");
        }
    }

    private AnneeUniversitaire anneeCourante() {
        return anneeRepository.enCours()
                .orElseThrow(() -> new BusinessException("Aucune année universitaire ouverte"));
    }
}
