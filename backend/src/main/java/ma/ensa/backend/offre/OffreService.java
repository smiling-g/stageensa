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
        return offreRepository.findAll(OffreSpecifications.visibles()).stream()
                .map(o -> o.getEntreprise())
                .distinct()
                .sorted(java.util.Comparator.comparing(e -> e.getRaisonSociale().toLowerCase()))
                .map(e -> new OffreResponse.EntrepriseResume(e.getId(), e.getRaisonSociale(), e.getSecteur(), e.getVille()))
                .toList();
    }

    /** F2.4 : catalogue paginé avec filtres. RG11 : seulement les offres visibles. */
    @Transactional(readOnly = true)
    public PageResponse<OffreResponse> catalogue(TypeOffre type, String ville, Long entrepriseId, Long competenceId,
            Long filiereId, String motCle, int page, int taille) {
        Specification<Offre> spec = Specification.allOf(
                OffreSpecifications.visibles(),
                OffreSpecifications.deType(type),
                OffreSpecifications.aVille(ville),
                OffreSpecifications.deEntreprise(entrepriseId),
                OffreSpecifications.exigeCompetence(competenceId),
                OffreSpecifications.pourFiliere(filiereId),
                OffreSpecifications.contient(motCle));
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(taille, 1), 50),
                Sort.by("dateLimite").ascending());
        return PageResponse.de(offreRepository.findAll(spec, pageable).map(OffreResponse::de));
    }

    /**
     * Valeur ajoutée « Recommandé pour vous » : les offres visibles (RG11) de la filière de l'étudiant, PFE seulement en
     * dernière année (RG16), auxquelles il n'a pas encore postulé (RG15), classées par taux de compatibilité avec ses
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
                .filter(o -> o.getType() != TypeOffre.PFE || etudiant.estEnDerniereAnnee())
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

    /** F2.3 : offres à valider par le coordinateur. */
    @Transactional(readOnly = true)
    public List<OffreResponse> enAttente() {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        return offreRepository.findByStatutOrderByDateCreationAsc(StatutOffre.EN_ATTENTE).stream()
                .filter(o -> concerneFiliere(coordinateur, o))
                .map(OffreResponse::de).toList();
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

    /** F2.3, RG9 : EN_ATTENTE -> PUBLIEE. RG44 : notification. RG45 : historique. */
    @Transactional
    public OffreResponse valider(Long id) {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        Offre offre = offreDuCoordinateur(id, coordinateur);
        verifierStatut(offre, StatutOffre.EN_ATTENTE, "validée");
        offre.setStatut(StatutOffre.PUBLIEE);
        historiqueService.enregistrer(coordinateur, "OFFRE", offre.getId(), Decision.VALIDE, null);
        notificationService.notifier(offre.getEntreprise(), "OFFRE_VALIDEE",
                "Votre offre « " + offre.getTitre() + " » est publiée.");
        return OffreResponse.de(offre);
    }

    /** F2.3, RG9 : EN_ATTENTE -> REFUSEE, motif obligatoire. */
    @Transactional
    public OffreResponse refuser(Long id, String motif) {
        Coordinateur coordinateur = utilisateurCourant.coordinateur();
        Offre offre = offreDuCoordinateur(id, coordinateur);
        verifierStatut(offre, StatutOffre.EN_ATTENTE, "refusée");
        if (motif == null || motif.isBlank()) {
            throw new BusinessException("Le motif du refus est obligatoire (RG9)");
        }
        offre.setStatut(StatutOffre.REFUSEE);
        offre.setMotifRefus(motif.trim());
        historiqueService.enregistrer(coordinateur, "OFFRE", offre.getId(), Decision.REFUSE, motif.trim());
        notificationService.notifier(offre.getEntreprise(), "OFFRE_REFUSEE",
                "Votre offre « " + offre.getTitre() + " » est refusée : " + motif.trim());
        return OffreResponse.de(offre);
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

    // RG6 : le coordinateur agit sur les offres de sa filière (aucune filière = toutes)
    private Offre offreDuCoordinateur(Long id, Coordinateur coordinateur) {
        Offre offre = trouver(id);
        if (!concerneFiliere(coordinateur, offre)) {
            throw new AccesRefuseException("Cette offre ne concerne pas votre filière (RG6)");
        }
        return offre;
    }

    private boolean concerneFiliere(Coordinateur c, Offre o) {
        return c.getFiliere() == null
                || o.getFilieres().stream().anyMatch(f -> f.getId().equals(c.getFiliere().getId()));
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
        return anneeRepository.findFirstByClotureeFalseOrderByDateDebutDesc()
                .orElseThrow(() -> new BusinessException("Aucune année universitaire ouverte"));
    }
}
