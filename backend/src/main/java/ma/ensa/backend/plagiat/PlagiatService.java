package ma.ensa.backend.plagiat;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionRepository;
import ma.ensa.backend.plagiat.ComparaisonTextes.Passage;
import ma.ensa.backend.plagiat.ComparaisonTextes.Resultat;
import ma.ensa.backend.plagiat.ComparaisonTextes.Texte;
import ma.ensa.backend.plagiat.dto.AnalyseResponse;
import ma.ensa.backend.plagiat.dto.TableauPlagiatResponse;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.RapportFinal;
import ma.ensa.backend.soutenance.RapportFinalRepository;
import ma.ensa.backend.soutenance.SoutenanceRepository;
import ma.ensa.backend.suivi.AffectationRepository;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * Ajout hors cahier des charges : anti-plagiat des rapports finals.
 * Au dépôt, le rapport est comparé à tous les rapports finals déjà déposés (toutes années et filières confondues).
 * Le résultat est réservé à l'encadrant, aux membres du jury et au coordinateur de la filière.
 */
@Service
public class PlagiatService {

    private static final Logger log = LoggerFactory.getLogger(PlagiatService.class);
    static final int MOTS_MIN_TEXTE = 80;
    static final int SOURCES_MAX = 10;
    static final int PASSAGES_MAX = 25;
    static final int EXTRAIT_MAX = 700;

    private final AnalysePlagiatRepository analyseRepository;
    private final RapportFinalRepository rapportRepository;
    private final ConventionRepository conventionRepository;
    private final AffectationRepository affectationRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final ParametreService parametreService;
    private final NotificationService notificationService;
    private final TransactionTemplate nouvelleTransaction;
    private final AnneeUniversitaireRepository anneeRepository;
    private final Object verrou = new Object();

    public PlagiatService(AnalysePlagiatRepository analyseRepository, RapportFinalRepository rapportRepository,
            ConventionRepository conventionRepository, AffectationRepository affectationRepository,
            SoutenanceRepository soutenanceRepository, UtilisateurCourant utilisateurCourant,
            ParametreService parametreService, NotificationService notificationService,
            PlatformTransactionManager transactionManager, AnneeUniversitaireRepository anneeRepository) {
        this.analyseRepository = analyseRepository;
        this.rapportRepository = rapportRepository;
        this.conventionRepository = conventionRepository;
        this.affectationRepository = affectationRepository;
        this.soutenanceRepository = soutenanceRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.parametreService = parametreService;
        this.notificationService = notificationService;
        this.anneeRepository = anneeRepository;
        this.nouvelleTransaction = new TransactionTemplate(transactionManager);
        this.nouvelleTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Après l'enregistrement du dépôt (et seulement s'il a réussi) : analyse du rapport.
     * Une erreur d'analyse n'annule jamais le dépôt de l'étudiant.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void apresDepot(RapportFinalDepose evenement) {
        try {
            executer(() -> {
                rapportRepository.findById(evenement.rapportId()).ifPresent(r -> analyser(r, true));
                return null;
            });
        } catch (RuntimeException e) {
            log.warn("Analyse anti-plagiat impossible pour le rapport {} : {}", evenement.rapportId(), e.getMessage());
        }
    }

    /**
     * Les analyses passent une par une, chacune dans sa propre transaction validée avant la suivante :
     * plusieurs résultats demandés en même temps (pastilles d'une liste) n'enregistrent jamais deux fois le même texte.
     */
    private <T> T executer(Supplier<T> travail) {
        synchronized (verrou) {
            try {
                return nouvelleTransaction.execute(s -> travail.get());
            } catch (DataIntegrityViolationException e) {
                // Analyse enregistrée au même moment par une autre instance du serveur : on relit simplement
                return nouvelleTransaction.execute(s -> travail.get());
            }
        }
    }

    /** Résultat de l'analyse (lancée maintenant si le rapport n'a pas encore été analysé, ou a été redéposé). */
    public AnalyseResponse consulter(Long conventionId) {
        return executer(() -> consulterDansTransaction(conventionId));
    }

    private AnalyseResponse consulterDansTransaction(Long conventionId) {
        Convention c = conventionAutorisee(conventionId);
        int seuil = seuil();
        RapportFinal r = rapportRepository.findByConventionId(c.getId()).orElse(null);
        if (r == null) return AnalyseResponse.aucunRapport(seuil);
        AnalysePlagiat a = analyseRepository.findByRapportId(r.getId()).orElse(null);
        if (a == null || a.getStatut() == StatutAnalyse.EN_ATTENTE || !aJour(a, r)) a = analyser(r, false);
        return AnalyseResponse.de(a, seuil);
    }

    /** Nouvelle analyse à la demande (par exemple après la suppression ou le redépôt d'un autre rapport). */
    public AnalyseResponse relancer(Long conventionId) {
        return executer(() -> {
            Convention c = conventionAutorisee(conventionId);
            RapportFinal r = rapportRepository.findByConventionId(c.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Le rapport final n'est pas encore déposé"));
            return AnalyseResponse.de(analyser(r, false), seuil());
        });
    }

    /**
     * Centre anti-plagiat : les rapports finals de l'année que l'utilisateur peut consulter
     * (coordinateur : sa filière, ou toutes ; enseignant : ses étudiants encadrés et ses jurys), du plus suspect au moins suspect.
     */
    public TableauPlagiatResponse tableau(Long anneeId) {
        return executer(() -> tableauDansTransaction(anneeId));
    }

    private TableauPlagiatResponse tableauDansTransaction(Long anneeId) {
        Utilisateur u = utilisateurCourant.get();
        if (!(u instanceof Enseignant) && !(u instanceof Coordinateur)) {
            throw new AccesRefuseException("Le centre anti-plagiat est réservé aux enseignants et aux coordinateurs");
        }
        AnneeUniversitaire annee = anneeId != null
                ? anneeRepository.findById(anneeId).orElseThrow(() -> new ResourceNotFoundException("Année " + anneeId + " introuvable"))
                : anneeRepository.findFirstByClotureeFalseOrderByDateDebutDesc().orElse(null);
        int seuil = seuil();
        List<RapportFinal> tous = rapportRepository.findAll();
        List<TableauPlagiatResponse.Ligne> lignes = new ArrayList<>();
        for (RapportFinal r : tous) {
            Convention c = r.getConvention();
            if (annee != null && !Objects.equals(c.getAnneeUniversitaire().getId(), annee.getId())) continue;
            var etudiant = c.getCandidature().getEtudiant();
            String role = null;
            if (u instanceof Coordinateur co) {
                if (co.getFiliere() != null && !Objects.equals(co.getFiliere().getId(), etudiant.getFiliere().getId())) continue;
            } else if (affectationRepository.existsByConventionIdAndEnseignantId(c.getId(), u.getId())) {
                role = "ENCADRANT";
            } else if (soutenanceRepository.estMembreDuJury(c.getId(), u.getId())) {
                role = "JURY";
            } else {
                continue;
            }
            AnalysePlagiat a = analyseRepository.findByRapportId(r.getId()).orElse(null);
            if (a == null || a.getStatut() == StatutAnalyse.EN_ATTENTE || !aJour(a, r)) a = analyser(r, false);
            AnalyseResponse res = AnalyseResponse.de(a, seuil);
            lignes.add(new TableauPlagiatResponse.Ligne(c.getId(), etudiant.getNomComplet(), etudiant.getFiliere().getNom(),
                    c.getSujet(), c.getCandidature().getOffre().getEntreprise().getRaisonSociale(), r.getDateDepot(), role,
                    res.statut(), res.taux(), res.niveau(), res.sources().size(),
                    res.sources().isEmpty() ? null : res.sources().getFirst().etudiant()));
        }
        lignes.sort(Comparator.comparing((TableauPlagiatResponse.Ligne l) -> l.taux() == null ? -1 : l.taux()).reversed()
                .thenComparing(TableauPlagiatResponse.Ligne::etudiant));
        var analyses = lignes.stream().filter(l -> l.taux() != null).toList();
        Double moyenne = analyses.isEmpty() ? null
                : Math.round(analyses.stream().mapToDouble(TableauPlagiatResponse.Ligne::taux).average().orElse(0) * 10) / 10.0;
        String perimetre = u instanceof Coordinateur co
                ? (co.getFiliere() == null ? "Toutes les filières" : co.getFiliere().getNom())
                : "Vos étudiants encadrés et vos jurys";
        return new TableauPlagiatResponse(annee == null ? null : annee.getLibelle(), perimetre, seuil, tous.size(), analyses.size(),
                (int) lignes.stream().filter(l -> "ELEVE".equals(l.niveau())).count(),
                (int) lignes.stream().filter(l -> "MOYEN".equals(l.niveau())).count(),
                (int) lignes.stream().filter(l -> "TEXTE_INSUFFISANT".equals(l.statut())).count(), moyenne, lignes);
    }

    // ===================== Analyse =====================

    AnalysePlagiat analyser(RapportFinal rapport, boolean alerter) {
        AnalysePlagiat a = texteDe(rapport);
        a.setDateAnalyse(LocalDateTime.now());
        a.getSources().clear();
        a.getPassages().clear();
        if (a.getStatut() == StatutAnalyse.TEXTE_INSUFFISANT) return a;

        Texte nouveau = Texte.de(a.getTexte());
        int n = nouveau.nombreMots();
        boolean[] copies = new boolean[n];
        List<SourceSimilaire> sources = new ArrayList<>();
        List<Classe> passages = new ArrayList<>();
        List<RapportFinal> autres = new ArrayList<>();
        List<Texte> textes = new ArrayList<>();
        for (RapportFinal autre : rapportRepository.findAll()) {
            // Comparaison avec les seuls rapports déposés AVANT celui-ci : l'auteur de l'original n'est jamais mis en cause
            if (!deposeAvant(autre, rapport)) continue;
            AnalysePlagiat texteAutre = texteDe(autre);
            if (texteAutre.getStatut() == StatutAnalyse.TEXTE_INSUFFISANT) continue;
            autres.add(autre);
            textes.add(Texte.de(texteAutre.getTexte()));
        }
        int compares = autres.size();
        // Formule présente dans au moins 3 autres rapports et 30 % d'entre eux : commune à tous, pas copiée
        Set<Long> formules = ComparaisonTextes.formulesCommunes(nouveau, textes, Math.max(3, (int) Math.ceil(compares * 0.3)));
        for (int i = 0; i < compares; i++) {
            RapportFinal autre = autres.get(i);
            Texte source = textes.get(i);
            Resultat res = ComparaisonTextes.comparer(nouveau, source, formules);
            if (res.passages().isEmpty()) continue;
            res.marquer(copies);
            Convention ca = autre.getConvention();
            var etudiant = ca.getCandidature().getEtudiant();
            String annee = ca.getAnneeUniversitaire().getLibelle();
            sources.add(new SourceSimilaire(autre.getId(), etudiant.getNomComplet(), etudiant.getFiliere().getNom(), annee,
                    raccourcir(ca.getSujet(), 480), pourcentage(res.motsCommuns(), n), res.motsCommuns()));
            for (Passage p : res.passages()) {
                int pageSource = p.motSource() >= 0 ? source.mots().get(p.motSource()).page() : 0;
                passages.add(new Classe(p.debut(), new PassageSimilaire(nouveau.extrait(p.debut(), p.fin(), EXTRAIT_MAX),
                        nouveau.mots().get(p.debut()).page(), etudiant.getNomComplet(), annee, pageSource, p.motsCommuns())));
            }
        }
        int nbCopies = 0;
        for (boolean b : copies) if (b) nbCopies++;
        a.setTaux(pourcentage(nbCopies, n));
        a.setRapportsCompares(compares);
        a.setStatut(StatutAnalyse.ANALYSE);
        sources.sort(Comparator.comparingDouble(SourceSimilaire::getTauxSource).reversed());
        a.getSources().addAll(sources.subList(0, Math.min(SOURCES_MAX, sources.size())));
        // Les plus longs passages, puis dans l'ordre de lecture du rapport
        passages.sort(Comparator.comparingInt((Classe c) -> c.passage().getMotsPassage()).reversed());
        List<Classe> retenus = new ArrayList<>(passages.subList(0, Math.min(PASSAGES_MAX, passages.size())));
        retenus.sort(Comparator.comparingInt(Classe::position));
        retenus.forEach(c -> a.getPassages().add(c.passage()));
        analyseRepository.save(a);

        int seuil = seuil();
        if (alerter && a.getTaux() >= seuil) alerter(rapport.getConvention(), a.getTaux());
        return a;
    }

    private record Classe(int position, PassageSimilaire passage) {
    }

    /** Texte du rapport : déjà extrait, ou lu dans le PDF (une seule fois par dépôt). */
    private AnalysePlagiat texteDe(RapportFinal r) {
        AnalysePlagiat a = analyseRepository.findByRapportId(r.getId()).orElseGet(() -> {
            AnalysePlagiat nouvelle = new AnalysePlagiat();
            nouvelle.setRapport(r);
            return nouvelle;
        });
        if (a.getId() != null && aJour(a, r) && (a.getTexte() != null || a.getStatut() == StatutAnalyse.TEXTE_INSUFFISANT)) {
            return a;
        }
        String texte = ExtractionPdf.texte(Fichiers.charger(r.getFichier()).getContenu());
        int mots = texte == null ? 0 : Texte.de(texte).nombreMots();
        a.setTexte(texte);
        a.setNombreMots(mots);
        a.setVersionRapport(r.getDateDepot());
        a.setStatut(mots < MOTS_MIN_TEXTE ? StatutAnalyse.TEXTE_INSUFFISANT : StatutAnalyse.EN_ATTENTE);
        if (a.getStatut() == StatutAnalyse.TEXTE_INSUFFISANT) a.setTaux(0);
        return analyseRepository.save(a);
    }

    /** Vrai si « autre » a été déposé avant « rapport » (à la même seconde : le premier enregistré). */
    static boolean deposeAvant(RapportFinal autre, RapportFinal rapport) {
        if (autre.getId().equals(rapport.getId())) return false;
        LocalDateTime a = autre.getDateDepot();
        LocalDateTime r = rapport.getDateDepot();
        if (a == null || r == null || a.truncatedTo(ChronoUnit.SECONDS).equals(r.truncatedTo(ChronoUnit.SECONDS))) {
            return autre.getId() < rapport.getId();
        }
        return a.isBefore(r);
    }

    private static boolean aJour(AnalysePlagiat a, RapportFinal r) {
        return a.getVersionRapport() != null && r.getDateDepot() != null
                && a.getVersionRapport().truncatedTo(ChronoUnit.SECONDS).equals(r.getDateDepot().truncatedTo(ChronoUnit.SECONDS));
    }

    private void alerter(Convention c, double taux) {
        var etudiant = c.getCandidature().getEtudiant();
        String nom = etudiant.getNomComplet();
        String de = nom != null && "aeiouyàâéèêëîïôöûüAEIOUYÀÂÉÈÊËÎÏÔÖÛÜ".indexOf(nom.charAt(0)) >= 0 ? "d'" : "de ";
        String message = "Anti-plagiat : le rapport final " + de + nom + " ressemble à "
                + String.valueOf(taux).replace('.', ',') + " % à d'autres rapports. Consultez le détail avant la soutenance.";
        affectationRepository.findByConventionId(c.getId())
                .ifPresent(af -> notificationService.notifier(af.getEnseignant(), "PLAGIAT_ALERTE", message));
        notificationService.notifierCoordinateurs(etudiant.getFiliere(), "PLAGIAT_ALERTE", message);
    }

    // ===================== Accès =====================

    // Encadrant, membre du jury, coordinateur de la filière (ou coordinateur général)
    private Convention conventionAutorisee(Long conventionId) {
        Convention c = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention " + conventionId + " introuvable"));
        Utilisateur u = utilisateurCourant.get();
        boolean ok = (u instanceof Enseignant && (affectationRepository.existsByConventionIdAndEnseignantId(c.getId(), u.getId())
                || soutenanceRepository.estMembreDuJury(c.getId(), u.getId())))
                || (u instanceof Coordinateur co && (co.getFiliere() == null
                        || Objects.equals(co.getFiliere().getId(), c.getCandidature().getEtudiant().getFiliere().getId())));
        if (!ok) throw new AccesRefuseException("L'analyse anti-plagiat est réservée à l'encadrant, au jury et au coordinateur de la filière");
        return c;
    }

    private int seuil() {
        return parametreService.entier(ParametreService.PLAGIAT_SEUIL_ALERTE);
    }

    static double pourcentage(int part, int total) {
        return total == 0 ? 0 : Math.round(part * 1000.0 / total) / 10.0;
    }

    private static String raccourcir(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
