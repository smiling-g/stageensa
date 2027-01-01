package ma.ensa.backend.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ma.ensa.backend.attestation.Attestation;
import ma.ensa.backend.attestation.AttestationPdfService;
import ma.ensa.backend.attestation.AttestationRepository;
import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.authenticite.DocumentOfficielRepository;
import ma.ensa.backend.authenticite.TypeDocument;
import ma.ensa.backend.candidature.*;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.commun.PdfMiseEnPage.Verification;
import ma.ensa.backend.compte.EtudiantReference;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionPdfService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.*;
import ma.ensa.backend.referentiel.*;
import ma.ensa.backend.soutenance.*;
import ma.ensa.backend.suivi.*;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueValidation;
import ma.ensa.backend.transversal.JournalAction;
import ma.ensa.backend.utilisateur.*;

/**
 * Complète l'année 2025-2026 clôturée de la démonstration : autres filières et types de stage, compétences demandées,
 * conventions en PDF, rapports, soutenances, procès-verbaux, attestations et journal.
 * Crée aussi le PDF des conventions signées qui n'en avaient pas : sans lui, l'étudiant n'a rien à télécharger ;
 * et remet dans l'ordre les dates des premières données (offre, candidature, acceptation, affectation, début du stage).
 * Ajoute seulement : rien n'est effacé et un second lancement ne fait rien (l'année a déjà des soutenances).
 * Peut donc aussi compléter une base déjà remplie (profil demo).
 */
@Component
@Profile({"local", "demo"})
@Order(3)
public class AnneeClotureeDemo implements CommandLineRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AnneeClotureeDemo.class);
    private static final String ANNEE = "2025-2026";
    private static final LocalDate VALIDATION = LocalDate.of(2025, 12, 23);

    /** Compétences demandées par les trois offres qui existaient déjà. */
    private static final Map<String, String> COMPETENCES_OFFRES = Map.of(
            "PFE Portail de suivi des commandes", "Java,Spring Boot,React,SQL",
            "PFE Prévision des ventes", "Python,SQL,Machine Learning",
            "PFE Tableau de bord de production", "SQL,Python,React");

    private static final Map<String, String> COMPETENCES_FILIERES = Map.of(
            "IID", "Python,SQL,Machine Learning,Java", "GI", "Java,Spring Boot,SQL,React", "IRIC", "Réseaux,Cybersécurité,Python",
            "GIND", "Lean,Gestion de projet,Automatisme", "GPEE", "Énergies renouvelables,Gestion de projet,Python",
            "GE", "Électronique,Automatisme,Énergies renouvelables", "MGSI", "Gestion de projet,SQL");

    private static final String REFUS_PROFIL = "Votre profil ne correspond pas assez aux compétences demandées.";

    private record DefOffre(String entreprise, String titre, TypeOffre type, LocalDate debut, int mois, String lieu, int places,
            String filieres, String competences, String description) {
    }

    /** offre : rang dans OFFRES ; encadrant : rang dans la liste des enseignants, -1 si la candidature est refusée. */
    private record DefEtudiant(String prenom, String nom, String filiere, int anneeEtude, int offre, int encadrant) {
    }

    private static final DefOffre[] OFFRES = {
            new DefOffre("TelcoNet Maroc", "PFE Supervision d'un réseau d'entreprise", TypeOffre.PFE, d(2, 2), 4, "Rabat", 1, "IRIC",
                    "Réseaux,Cybersécurité,Python", "Choisir et déployer un outil qui détecte les pannes des agences et alerte l'équipe réseau."),
            new DefOffre("Jorf Industries", "PFE Réduction des temps d'arrêt d'une ligne", TypeOffre.PFE, d(2, 2), 4, "Jorf Lasfar", 1, "GIND",
                    "Lean,Gestion de projet", "Mesurer les arrêts de la ligne de conditionnement, trouver leurs causes et mettre en place des solutions."),
            new DefOffre("Sahara Énergie", "PFE Performance d'une centrale solaire", TypeOffre.PFE, d(2, 2), 4, "Ouarzazate", 2, "GPEE,GE",
                    "Énergies renouvelables,Python,Électronique", "Suivre la production de la centrale, améliorer son rendement et son raccordement électrique."),
            new DefOffre("Rabat Conseil", "PFE Organisation du service client", TypeOffre.PFE, d(2, 2), 4, "Rabat", 1, "MGSI",
                    "Gestion de projet,SQL", "Décrire le parcours des demandes des clients et proposer une organisation avec des indicateurs."),
            new DefOffre("Maghreb Data Solutions", "Stage d'été Nettoyage et analyse de données", TypeOffre.STAGE_ETE, d(5, 25), 2, "Rabat", 2, "IID,GI",
                    "Python,SQL", "Préparer des données de vente, corriger les erreurs et présenter les premiers résultats."),
            new DefOffre("TelcoNet Maroc", "Stage d'été Sécurité d'un réseau local", TypeOffre.STAGE_ETE, d(5, 25), 2, "Rabat", 1, "IRIC",
                    "Réseaux,Cybersécurité", "Relever la configuration du réseau local, repérer ses faiblesses et proposer des corrections."),
            new DefOffre("Khouribga Tech", "Stage d'initiation Découverte du développement web", TypeOffre.STAGE_INITIATION, d(6, 15), 1, "Khouribga", 2, "IID,GI",
                    "React", "Découvrir la vie d'une équipe de développement et réaliser une petite page web."),
            new DefOffre("Jorf Industries", "Stage d'initiation Découverte d'un atelier", TypeOffre.STAGE_INITIATION, d(6, 15), 1, "Jorf Lasfar", 2, "GIND,GPEE",
                    "", "Observer l'organisation d'un atelier de production et décrire un poste de travail.")};

    private static final DefEtudiant[] ETUDIANTS = {
            new DefEtudiant("Ismail", "Serghini", "IRIC", 5, 0, 5), new DefEtudiant("Mouad", "Lamine", "GIND", 5, 1, 6),
            new DefEtudiant("Soukaina", "Jabri", "GPEE", 5, 2, 0), new DefEtudiant("Younes", "Hamdaoui", "GE", 5, 2, 1),
            new DefEtudiant("Amine", "Bakkali", "MGSI", 5, 3, 2), new DefEtudiant("Salim", "Chafik", "IID", 4, 4, 3),
            new DefEtudiant("Hajar", "Touil", "IRIC", 4, 5, 4), new DefEtudiant("Aya", "Ouazzani", "GI", 3, 6, 5),
            new DefEtudiant("Zineb", "Raji", "GIND", 3, 7, 6), new DefEtudiant("Nada", "Slimani", "IRIC", 5, 0, -1)};

    /** Notes du jury (président, encadrant, examinateur), puis note du tuteur : la note finale est calculée (60 % et 40 %). */
    private static final Map<String, double[]> NOTES = Map.ofEntries(
            Map.entry("Benslimane", new double[] {15.5, 15, 15.5}), Map.entry("Mouline", new double[] {14, 13.5, 13.5}),
            Map.entry("Tounsi", new double[] {16.5, 17, 16.5}), Map.entry("Lazrak", new double[] {12, 11.5, 12}),
            Map.entry("Bennani", new double[] {14, 14.5, 14}), Map.entry("Serghini", new double[] {16, 16.5, 15.5, 16}),
            Map.entry("Lamine", new double[] {14.5, 15, 14, 15}), Map.entry("Jabri", new double[] {17, 17.5, 17, 18}),
            Map.entry("Hamdaoui", new double[] {13, 13.5, 12.5, 14}), Map.entry("Bakkali", new double[] {9, 9.5, 8.5, 10}),
            Map.entry("Chafik", new double[] {0, 0, 0, 15}), Map.entry("Touil", new double[] {0, 0, 0, 13}),
            Map.entry("Ouazzani", new double[] {0, 0, 0, 16}), Map.entry("Raji", new double[] {0, 0, 0, 14}));

    @PersistenceContext
    private EntityManager em;

    private final AnneeUniversitaireRepository anneeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;
    private final AttestationRepository attestationRepository;
    private final DocumentOfficielRepository documentRepository;
    private final AuthenticiteService authenticiteService;
    private final SignatureService signatureService;
    private final NoteFinaleService noteFinaleService;
    private final ConventionPdfService conventionPdf;
    private final ProcesVerbalPdfService pvPdf;
    private final AttestationPdfService attestationPdf;
    private final AdressesDemo adresses;
    private final CachetsDemo cachets;

    private final Map<String, Filiere> filieres = new HashMap<>();
    private final Map<String, Competence> competences = new HashMap<>();
    private List<Enseignant> enseignants;
    private int numeroAttestation;
    private int nombreAcceptees;

    public AnneeClotureeDemo(AnneeUniversitaireRepository anneeRepository, UtilisateurRepository utilisateurRepository,
            FiliereRepository filiereRepository, CompetenceRepository competenceRepository, AttestationRepository attestationRepository,
            DocumentOfficielRepository documentRepository, AuthenticiteService authenticiteService, SignatureService signatureService,
            NoteFinaleService noteFinaleService, ConventionPdfService conventionPdf, ProcesVerbalPdfService pvPdf,
            AttestationPdfService attestationPdf, AdressesDemo adresses, CachetsDemo cachets) {
        this.anneeRepository = anneeRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.filiereRepository = filiereRepository;
        this.competenceRepository = competenceRepository;
        this.attestationRepository = attestationRepository;
        this.documentRepository = documentRepository;
        this.authenticiteService = authenticiteService;
        this.signatureService = signatureService;
        this.noteFinaleService = noteFinaleService;
        this.conventionPdf = conventionPdf;
        this.pvPdf = pvPdf;
        this.attestationPdf = attestationPdf;
        this.adresses = adresses;
        this.cachets = cachets;
    }

    @Override
    @Transactional
    public void run(String... args) {
        dates();
        conventionsValideesTropTard();
        conventionsSansPdf();
        stagesSansRapport();
        AnneeUniversitaire annee = anneeRepository.findAll().stream().filter(a -> a.getLibelle().equals(ANNEE) && a.isCloturee())
                .findFirst().orElse(null);
        if (annee == null) return;
        List<Convention> anciennes = conventions(annee);
        long soutenances = em.createQuery("select count(s) from Soutenance s where s.convention.anneeUniversitaire = :a", Long.class)
                .setParameter("a", annee).getSingleResult();
        if (soutenances > 0 || anciennes.isEmpty()) {
            LOG.info("Année {} : déjà complétée, rien à ajouter", ANNEE);
            return;
        }
        filiereRepository.findAll().forEach(f -> filieres.put(f.getCode(), f));
        competenceRepository.findAll().forEach(c -> competences.put(c.getNom(), c));
        enseignants = em.createQuery("select e from Enseignant e where e.actif = true order by e.id", Enseignant.class).setMaxResults(7).getResultList();
        numeroAttestation = attestationRepository.findFirstByNumeroStartingWithOrderByNumeroDesc("ATT-2026-")
                .map(a -> Integer.parseInt(a.getNumero().substring(9))).orElse(0);

        completerAnciennes(annee);
        List<Offre> offres = offres(annee);
        // Les nouveaux comptes reçoivent le même mot de passe (haché) que ceux de la même année
        String motDePasse = anciennes.getFirst().getCandidature().getEtudiant().getMotDePasse();
        int numero = anciennes.stream().mapToInt(c -> Integer.parseInt(c.getNumero().substring(10))).max().orElse(0);
        for (DefEtudiant x : ETUDIANTS) {
            Etudiant e = etudiant(x, annee, motDePasse);
            Candidature c = candidature(e, offres.get(x.offre()), x.encadrant() >= 0);
            if (x.encadrant() >= 0) convention(c, annee, String.format("CONV-2025-%04d", ++numero), enseignants.get(x.encadrant() % enseignants.size()));
        }
        em.flush();

        List<Salle> salles = em.createQuery("select s from Salle s order by s.id", Salle.class).getResultList();
        int rang = 0;
        for (Convention c : conventions(annee)) {
            Enseignant encadrant = em.createQuery("select a.enseignant from Affectation a where a.convention = :c", Enseignant.class)
                    .setParameter("c", c).getSingleResult();
            boolean pfe = c.getCandidature().getOffre().getType() == TypeOffre.PFE;
            pdfConvention(c, encadrant, VALIDATION);
            rapportsAvancement(c, encadrant, pfe ? 3 : 1);
            EvaluationTuteur evaluation = evaluation(c);
            if (pfe) soutenance(c, encadrant, evaluation, salles, rang++);
            else noteFinaleService.calculer(c, evaluation, null);
            attestation(c, encadrant);
        }
        Coordinateur general = signatureService.representantEcole();
        journal(general, "Ouverture d'année", ANNEE, d(2025, 9, 1, 9));
        journal(general, "Clôture d'année", ANNEE + " archivée en lecture seule", d(2026, 7, 31, 16));
        LOG.info("Année {} complétée : {} offres, {} étudiants et {} soutenances ajoutés", ANNEE, OFFRES.length, ETUDIANTS.length, rang);
    }

    /** Premières données : elles portaient la date du chargement, donc après l'acceptation ou le début du stage. */
    private void dates() {
        for (Candidature c : em.createQuery("select c from Candidature c where c.dateAcceptation < c.dateCandidature", Candidature.class).getResultList()) {
            c.setDateCandidature(c.getDateAcceptation().toLocalDate().minusDays(12).atTime(14, 0));
        }
        em.flush();
        for (Object[] l : em.createQuery("select o, min(c.dateCandidature) from Candidature c join c.offre o where c.dateCandidature < o.dateCreation group by o",
                Object[].class).getResultList()) {
            ((Offre) l[0]).setDateCreation(((LocalDateTime) l[1]).toLocalDate().minusDays(20).atTime(10, 0));
        }
        for (Affectation a : em.createQuery("select a from Affectation a where a.dateAffectation > a.convention.dateDebut", Affectation.class).getResultList()) {
            a.setDateAffectation(a.getConvention().getDateDebut().minusDays(10));
        }
    }

    /**
     * Stages déjà commencés, mais convention datée du jour du chargement : nouvelle date, nouveau numéro et nouveau PDF.
     * Seulement les conventions créées avec les données de démonstration (validées le jour où le compte a été créé).
     */
    private void conventionsValideesTropTard() {
        for (Object[] l : em.createQuery("""
                select c, a.enseignant from Affectation a join a.convention c
                where c.dateValidation > c.dateDebut and c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE
                and cast(c.candidature.etudiant.dateCreation as LocalDate) = c.dateValidation
                and c.anneeUniversitaire.cloturee = false and c.avenants is empty order by c.numero""", Object[].class).getResultList()) {
            Convention c = (Convention) l[0];
            LocalDate jour = c.getDateDebut().minusDays(12);
            String prefixe = "CONV-" + jour.getYear() + "-";
            int rang = em.createQuery("select c.numero from Convention c where c.numero like :p", String.class).setParameter("p", prefixe + "%")
                    .getResultStream().mapToInt(n -> Integer.parseInt(n.substring(prefixe.length()))).max().orElse(0);
            c.setNumero(prefixe + String.format("%04d", rang + 1));
            documentRepository.findByConventionIdAndTypeAndRemplaceFalse(c.getId(), TypeDocument.CONVENTION).forEach(d -> {
                d.setRemplace(true);
                d.setDateRemplacement(LocalDateTime.now());
            });
            c.setPdf(null);
            c.setVersionSignee(null);
            pdfConvention(c, (Enseignant) l[1], jour);
        }
    }

    /** Conventions signées de l'année en cours sans PDF (premières données de démonstration) : validées 15 jours avant le stage. */
    private void conventionsSansPdf() {
        List<Object[]> lignes = em.createQuery("""
                select c, a.enseignant from Affectation a join a.convention c
                where c.statut = :s and c.pdf is null and c.anneeUniversitaire.cloturee = false order by c.numero""", Object[].class)
                .setParameter("s", StatutConvention.SIGNEE).getResultList();
        for (Object[] l : lignes) pdfConvention((Convention) l[0], (Enseignant) l[1], ((Convention) l[0]).getDateDebut().minusDays(15));
        if (!lignes.isEmpty()) LOG.info("Conventions signées sans PDF : {} PDF créés", lignes.size());
    }

    private List<Convention> conventions(AnneeUniversitaire annee) {
        return em.createQuery("select c from Convention c where c.anneeUniversitaire = :a and c.statut = :s order by c.numero", Convention.class)
                .setParameter("a", annee).setParameter("s", StatutConvention.SIGNEE).getResultList();
    }

    /** Ce qui manquait aux données déjà présentes : compétences et dates de l'époque. */
    private void completerAnciennes(AnneeUniversitaire annee) {
        for (Offre o : em.createQuery("select o from Offre o where o.anneeUniversitaire = :a", Offre.class).setParameter("a", annee).getResultList()) {
            String noms = COMPETENCES_OFFRES.get(o.getTitre());
            if (noms != null && o.getCompetences().isEmpty()) o.getCompetences().addAll(competences(noms));
            o.setDateCreation(d(2025, 10, 20, 10));
            deposee(o);
        }
        for (Etudiant e : em.createQuery("select e from Etudiant e where e.anneeUniversitaire = :a", Etudiant.class).setParameter("a", annee).getResultList()) {
            e.setDateCreation(d(2025, 9, 15, 9));
            if (e.getCompetences().isEmpty()) profil(e);
        }
        // L'encadrant est choisi à la validation de la convention
        em.createQuery("select a from Affectation a where a.convention.anneeUniversitaire = :a", Affectation.class).setParameter("a", annee)
                .getResultList().forEach(a -> a.setDateAffectation(VALIDATION));
        em.createQuery("select c from Candidature c where c.offre.anneeUniversitaire = :a and c.motifRefus = 'Places déjà attribuées.'", Candidature.class)
                .setParameter("a", annee).getResultList().forEach(c -> c.setMotifRefus(REFUS_PROFIL)); // l'offre avait encore une place
    }

    private List<Offre> offres(AnneeUniversitaire annee) {
        List<Offre> res = new ArrayList<>();
        for (DefOffre x : OFFRES) {
            Offre o = new Offre();
            o.setTitre(x.titre());
            o.setDescription(x.description());
            o.setType(x.type());
            o.setDureeMois(x.mois());
            o.setDateDebut(x.debut());
            o.setDateFin(x.debut().plusMonths(x.mois()));
            o.setLieu(x.lieu());
            o.setNombrePlaces(x.places());
            o.setDateLimite(LocalDate.of(2026, 1, 10));
            o.setStatut(StatutOffre.CLOTUREE);
            o.setEntreprise(em.createQuery("select e from Entreprise e where e.raisonSociale = :n order by e.id", Entreprise.class)
                    .setParameter("n", x.entreprise()).setMaxResults(1).getSingleResult());
            o.setAnneeUniversitaire(annee);
            o.setDateCreation(d(2025, 10, 20, 10));
            for (String f : x.filieres().split(",")) o.getFilieres().add(filieres.get(f));
            o.getCompetences().addAll(competences(x.competences()));
            em.persist(o);
            deposee(o);
            res.add(o);
        }
        return res;
    }

    /** F2.3 : dépôt de l'offre, puis validation par le coordinateur de chaque filière. */
    private void deposee(Offre o) {
        journal(o.getEntreprise(), "Soumission d'offre", "Offre n° " + o.getId() + " « " + o.getTitre() + " »", o.getDateCreation());
        if (!o.getValidations().isEmpty()) return;
        for (Filiere f : o.getFilieres()) {
            Coordinateur coord = signatureService.coordinateurFiliere(null, f);
            ValidationFiliere v = new ValidationFiliere(o, f, StatutValidationFiliere.VALIDEE);
            v.setCoordinateur(coord);
            v.setDateDecision(o.getDateCreation().plusDays(2));
            o.getValidations().add(v);
            valider(coord, "OFFRE", o.getId(), "Offre n° " + o.getId() + " : « Filière " + f.getCode() + " »", o.getDateCreation().plusDays(2));
        }
    }

    private Etudiant etudiant(DefEtudiant x, AnneeUniversitaire annee, String motDePasse) {
        // Numéros d'une promotion plus ancienne que ceux de l'année en cours
        String numero;
        int n = 2300101;
        do numero = String.valueOf(n++);
        while (em.createQuery("select count(r) from EtudiantReference r where r.numeroEtudiant = :n", Long.class).setParameter("n", numero).getSingleResult() > 0);
        String email = adresses.de((x.prenom() + "." + x.nom()).toLowerCase() + "@usms.ac.ma");
        Etudiant e = new Etudiant(email, numero, x.nom(), x.prenom(), x.anneeEtude(), filieres.get(x.filiere()));
        e.setAnneeUniversitaire(annee);
        e.setMotDePasse(motDePasse);
        e.setDateCreation(d(2025, 9, 15, 9));
        profil(e);
        utilisateurRepository.save(e);
        EtudiantReference r = new EtudiantReference(); // F1.1 : liste de l'école
        r.setNumeroEtudiant(numero);
        r.setNom(x.nom());
        r.setPrenom(x.prenom());
        r.setEmail(email);
        r.setFiliere(e.getFiliere());
        r.setAnneeEtude(x.anneeEtude());
        r.setAnneeUniversitaire(annee);
        em.persist(r);
        return e;
    }

    private void profil(Etudiant e) {
        e.getCompetences().addAll(competences(COMPETENCES_FILIERES.get(e.getFiliere().getCode())));
        e.setCv(pdf("cv-" + e.getNumeroEtudiant() + ".pdf", DocumentsDemo.cv(e), d(2025, 10, 22, 18)));
    }

    private Candidature candidature(Etudiant e, Offre o, boolean acceptee) {
        // Candidatures étalées d'octobre à décembre ; la candidature refusée arrive avant que la place soit prise
        LocalDate jour = acceptee ? LocalDate.of(2025, 10, 28).plusDays(4L * nombreAcceptees++) : LocalDate.of(2025, 10, 30);
        Candidature c = new Candidature();
        c.setEtudiant(e);
        c.setOffre(o);
        c.setDateCandidature(jour.atTime(14, 0));
        c.setMessage("Bonjour, votre offre « " + o.getTitre() + " » correspond à ma formation. Je reste disponible pour un entretien.");
        c.setStatut(acceptee ? StatutCandidature.ACCEPTEE : StatutCandidature.REFUSEE);
        if (acceptee) {
            c.setDateAcceptation(jour.plusDays(14).atTime(10, 0));
            c.setDateConfirmation(jour.plusDays(15).atTime(10, 0));
        } else {
            c.setMotifRefus("Un autre candidat a été retenu après entretien.");
        }
        em.persist(c);
        piece(c, TypePiece.CV, e.getCv());
        piece(c, TypePiece.LETTRE_MOTIVATION, pdf("lettre-motivation.pdf", DocumentsDemo.lettre(e, o, jour), jour.atTime(14, 0)));
        Entretien en = new Entretien();
        en.setCandidature(c);
        en.setDateHeure(jour.plusDays(9).atTime(10, 0));
        en.setLieu(o.getEntreprise().getRaisonSociale() + ", " + o.getLieu());
        em.persist(en);
        journal(e, "Candidature", "Candidature n° " + c.getId() + " à l'offre « " + o.getTitre() + " »", c.getDateCandidature());
        return c;
    }

    private static void piece(Candidature c, TypePiece type, Fichier f) {
        PieceJointe p = new PieceJointe();
        p.setCandidature(c);
        p.setType(type);
        p.setNomFichier(f.getNom());
        p.setFichier(f);
        c.getPieces().add(p);
    }

    private void convention(Candidature cand, AnneeUniversitaire annee, String numero, Enseignant encadrant) {
        Offre o = cand.getOffre();
        Convention c = new Convention();
        c.setCandidature(cand);
        c.setAnneeUniversitaire(annee);
        c.setNumero(numero);
        c.setStatut(StatutConvention.SIGNEE);
        c.setDateDebut(o.getDateDebut());
        c.setDateFin(o.getDateFin());
        c.setSujet(o.getTitre().replaceFirst("^(PFE|Stage d'été|Stage d'initiation) ", ""));
        c.setMissions(o.getDescription());
        c.setTuteur(em.createQuery("select t from TuteurEntreprise t where t.entreprise = :e order by t.id", TuteurEntreprise.class)
                .setParameter("e", o.getEntreprise()).setMaxResults(1).getSingleResult());
        if (o.getType() == TypeOffre.PFE) c.setGratificationMensuelle(new BigDecimal("3000"));
        em.persist(c);
        Affectation a = new Affectation();
        a.setConvention(c);
        a.setEnseignant(encadrant);
        a.setDateAffectation(VALIDATION);
        em.persist(a);
    }

    private void pdfConvention(Convention c, Enseignant encadrant, LocalDate jour) {
        if (c.getPdf() != null) return;
        Entreprise entreprise = c.getCandidature().getOffre().getEntreprise();
        Coordinateur coord = coordinateur(c);
        c.setValidateur(coord);
        c.setDateValidation(jour);
        String representant = ConventionPdfService.representant(signatureService.representantEcole());
        Verification v = authenticiteService.nouvelleVerification();
        // L'étudiant a signé en ligne deux jours plus tard : même document, avec la signature de son profil
        Etudiant etudiant = c.getCandidature().getEtudiant();
        cachets.ajouter(etudiant);
        byte[] signee = conventionPdf.generer(c, encadrant, representant, v, jour, signatureService.etudiant("Le stagiaire", etudiant, jour.plusDays(2)),
                signatureService.entreprise("Pour l'entreprise", entreprise, jour), signatureService.filiere(coord, jour),
                signatureService.ecole("Pour l'école", jour));
        byte[] vierge = conventionPdf.generer(c, encadrant, representant, v, jour, null, null, signatureService.filiereALaMain(coord), null);
        LocalDateTime quand = jour.atTime(11, 0);
        c.setPdf(pdf(c.getNumero() + ".pdf", signee, quand.plusDays(2)));
        c.setPdfVierge(Fichiers.vierge(c.getNumero(), vierge));
        if (c.getVersionSignee() == null) c.setVersionSignee(c.getPdf());
        enregistrer(v, TypeDocument.CONVENTION, c, signee, vierge, quand.plusDays(2));
        valider(coord, "CONVENTION", c.getId(), "Convention n° " + c.getId(), quand);
        journal(coord, "Affectation d'encadrant", encadrant.getNomComplet() + " encadre " + nom(c), quand);
    }

    /** RG33 : un stage terminé a forcément des rapports d'avancement, lus par l'encadrant. */
    private void stagesSansRapport() {
        em.createQuery("""
                select c, a.enseignant from Affectation a join a.convention c
                where c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE and c.anneeUniversitaire.cloturee = false
                and c.dateFin < :jour and not exists (select 1 from RapportAvancement r where r.convention = c)""", Object[].class)
                .setParameter("jour", LocalDate.now()).getResultList()
                .forEach(l -> rapportsAvancement((Convention) l[0], (Enseignant) l[1], 3));
    }

    private void rapportsAvancement(Convention c, Enseignant encadrant, int nombre) {
        for (int n = 1; n <= nombre; n++) {
            LocalDateTime quand = c.getDateDebut().plusDays(n * (nombre == 1 ? 14L : 30L)).atTime(17, 0);
            RapportAvancement r = new RapportAvancement();
            r.setConvention(c);
            r.setTitre("Rapport d'avancement n° " + n);
            r.setFichier(pdf("rapport-avancement.pdf", DocumentsDemo.avancement(c.getCandidature().getEtudiant(), c.getSujet(), n, quand.toLocalDate()), quand));
            r.setDateDepot(quand);
            em.persist(r);
            Commentaire co = new Commentaire();
            co.setRapport(r);
            co.setAuteur(encadrant);
            co.setContenu(n == nombre ? "Travail complet. Vous pouvez rédiger le rapport final." : "Bon avancement. Précisez les résultats obtenus dans le prochain rapport.");
            co.setDateHeure(quand.plusDays(2));
            em.persist(co);
        }
    }

    private EvaluationTuteur evaluation(Convention c) {
        EvaluationTuteur ev = em.createQuery("select e from EvaluationTuteur e where e.convention = :c", EvaluationTuteur.class)
                .setParameter("c", c).getResultStream().findFirst().orElse(null);
        if (ev == null) {
            int note = (int) NOTES.get(c.getCandidature().getEtudiant().getNom())[3];
            ev = new EvaluationTuteur();
            ev.setConvention(c);
            ev.setDateEvaluation(c.getDateFin().plusDays(2));
            ev.setAppreciation(note >= 12 ? "Stage sérieux, objectifs atteints." : "Objectifs atteints en partie : il manque de la régularité.");
            for (CritereEvaluation critere : em.createQuery("select k from CritereEvaluation k", CritereEvaluation.class).getResultList()) {
                NoteCritere n = new NoteCritere();
                n.setEvaluation(ev);
                n.setCritere(critere);
                n.setNote(note);
                ev.getNotes().add(n);
            }
            em.persist(ev);
        }
        journal(c.getCandidature().getOffre().getEntreprise(), "Évaluation du tuteur", "Stage de " + nom(c), ev.getDateEvaluation().atTime(15, 0));
        return ev;
    }

    /** Rapport final, soutenance (deux par jour, du 22 au 26 juin 2026), notes du jury et procès-verbal. */
    private void soutenance(Convention c, Enseignant encadrant, EvaluationTuteur evaluation, List<Salle> salles, int rang) {
        Etudiant e = c.getCandidature().getEtudiant();
        LocalDateTime depot = d(2026, 6, 10, 8 + rang);
        RapportFinal r = new RapportFinal();
        r.setConvention(c);
        r.setFichier(pdf("rapport-final.pdf", RapportsAnneeCloturee.pdf(e.getNom(), e.getNomComplet(), e.getFiliere().getCode(), ANNEE), depot));
        r.setTailleOctets(r.getFichier().getTaille());
        r.setDateDepot(depot);
        em.persist(r);

        double[] notes = NOTES.get(e.getNom());
        int n = enseignants.size(), moi = enseignants.indexOf(encadrant);
        if (moi < 0) moi = 0;
        Enseignant[] membres = {enseignants.get((moi + 2) % n), encadrant, enseignants.get((moi + 4) % n)};
        RoleJury[] roles = {RoleJury.PRESIDENT, RoleJury.ENCADRANT, RoleJury.EXAMINATEUR};
        Jury jury = new Jury();
        for (int i = 0; i < 3; i++) {
            MembreJury m = new MembreJury();
            m.setJury(jury);
            m.setEnseignant(membres[i]);
            m.setRole(roles[i]);
            m.setNote(notes[i]);
            jury.getMembres().add(m);
            cachets.ajouter(membres[i]); // il signe le procès-verbal
        }
        Soutenance s = new Soutenance();
        s.setConvention(c);
        s.setDateHeure(d(2026, 6, 22 + rang / 2, rang % 2 == 0 ? 9 : 11));
        s.setDureeMinutes(45);
        s.setSalle(salles.get(rang % salles.size()));
        s.setJury(jury);
        em.persist(s);
        noteFinaleService.calculer(c, evaluation, s);

        Coordinateur coord = coordinateur(c);
        LocalDateTime quand = s.getDateHeure().toLocalDate().atTime(17, 0);
        LocalDate jour = quand.toLocalDate();
        Double moyenne = noteFinaleService.moyenneJury(s);
        Verification v = authenticiteService.nouvelleVerification();
        byte[] signe = pvPdf.generer(s, moyenne, evaluation, v, jour, signatureService.filiere(coord, jour), signatureService.ecole("Pour l'école", jour));
        byte[] vierge = pvPdf.generer(s, moyenne, evaluation, v, jour, signatureService.filiereALaMain(coord), null);
        ProcesVerbal pv = new ProcesVerbal();
        pv.setSoutenance(s);
        pv.setValide(true);
        pv.setDateValidation(quand);
        pv.setPdf(pdf("PV-" + c.getNumero() + ".pdf", signe, quand));
        pv.setPdfVierge(Fichiers.vierge("PV-" + c.getNumero(), vierge));
        em.persist(pv);
        enregistrer(v, TypeDocument.PROCES_VERBAL, c, signe, vierge, quand);
        journal(coord, "Soutenance planifiée", nom(c) + ", " + s.getSalle().getNom(), d(2026, 6, 12, 10));
        valider(coord, "PROCES_VERBAL", pv.getId(), "Procès-verbal n° " + pv.getId(), quand);
    }

    /** Même contenu que AttestationService.delivrer, à une date de l'année clôturée. */
    private void attestation(Convention c, Enseignant encadrant) {
        Entreprise entreprise = c.getCandidature().getOffre().getEntreprise();
        LocalDate jour = c.getDateFin().plusDays(4);
        Attestation a = new Attestation();
        a.setConvention(c);
        a.setNumero(String.format("ATT-2026-%04d", ++numeroAttestation));
        Verification v = authenticiteService.nouvelleVerification();
        a.setCode(v.code());
        Signataire signature = signatureService.entreprise("Pour l'entreprise", entreprise, jour);
        byte[] signee = attestationPdf.generer(c, a.getNumero(), encadrant, v, jour, signature);
        byte[] vierge = attestationPdf.generer(c, a.getNumero(), encadrant, v, jour, Signataire.aLaMain(signature.titre(), signature.nom(), true));
        a.setEmpreinte(AuthenticiteService.empreinte(signee));
        a.setEmpreinteVierge(AuthenticiteService.empreinte(vierge));
        a.setPdf(pdf(a.getNumero() + ".pdf", signee, jour.atTime(10, 0)));
        a.setPdfVierge(Fichiers.vierge(a.getNumero(), vierge));
        a.setDateEmission(jour.atTime(10, 0));
        em.persist(a);
        journal(entreprise, "Attestation de fin de stage", a.getNumero() + " · " + nom(c), a.getDateEmission());
    }

    // ------------------------------------------------------------------ outils

    private Coordinateur coordinateur(Convention c) {
        return signatureService.coordinateurFiliere(null, c.getCandidature().getEtudiant().getFiliere());
    }

    private void enregistrer(Verification v, TypeDocument type, Convention c, byte[] signe, byte[] vierge, LocalDateTime quand) {
        authenticiteService.enregistrer(v, type, c, signe, vierge, false);
        documentRepository.findByCode(v.code()).orElseThrow().setDateEmission(quand);
    }

    private void valider(Coordinateur coord, String entite, Long id, String details, LocalDateTime quand) {
        HistoriqueValidation h = new HistoriqueValidation();
        h.setAuteur(coord);
        h.setTypeEntite(entite);
        h.setIdEntite(id);
        h.setDecision(Decision.VALIDE);
        h.setDateHeure(quand);
        em.persist(h);
        journal(coord, "Validation", details, quand);
    }

    private void journal(Utilisateur auteur, String action, String details, LocalDateTime quand) {
        JournalAction j = new JournalAction();
        j.setAuteur(auteur == null ? "Système" : auteur.getNomComplet());
        j.setRoleAuteur(auteur == null ? null : auteur.getRole().name());
        j.setAction(action);
        j.setDetails(details);
        j.setDateHeure(quand);
        em.persist(j);
    }

    private List<Competence> competences(String noms) {
        return noms.isEmpty() ? List.of() : java.util.Arrays.stream(noms.split(",")).map(competences::get).toList();
    }

    private static Fichier pdf(String nom, byte[] contenu, LocalDateTime quand) {
        Fichier f = new Fichier(nom, "application/pdf", contenu);
        f.setDateDepot(quand);
        return f;
    }

    private static String nom(Convention c) {
        return c.getCandidature().getEtudiant().getNomComplet();
    }

    private static LocalDate d(int mois, int jour) {
        return LocalDate.of(2026, mois, jour);
    }

    private static LocalDateTime d(int an, int mois, int jour, int heure) {
        return LocalDateTime.of(an, mois, jour, heure, 0);
    }
}
