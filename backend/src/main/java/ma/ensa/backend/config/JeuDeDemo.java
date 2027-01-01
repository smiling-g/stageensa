package ma.ensa.backend.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.candidature.Entretien;
import ma.ensa.backend.candidature.PieceJointe;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.candidature.TypePiece;
import ma.ensa.backend.commun.Dates;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.compte.EtudiantReference;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.authenticite.DocumentOfficielRepository;
import ma.ensa.backend.authenticite.TypeDocument;
import ma.ensa.backend.convention.ConventionPdfService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.StatutValidationFiliere;
import ma.ensa.backend.offre.ValidationFiliere;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.referentiel.*;
import ma.ensa.backend.soutenance.Mention;
import ma.ensa.backend.suivi.Affectation;
import ma.ensa.backend.suivi.CritereEvaluation;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.suivi.NoteCritere;
import ma.ensa.backend.suivi.Commentaire;
import ma.ensa.backend.suivi.RapportAvancement;
import ma.ensa.backend.transversal.JournalAction;
import ma.ensa.backend.transversal.Notification;
import ma.ensa.backend.utilisateur.*;

/**
 * Jeu de démonstration (profils local et demo) : 33 étudiants de l'année en cours, 11 entreprises, 25 offres
 * et 60 candidatures de plus, ainsi qu'une année 2025-2026 clôturée (RG48).
 * Toutes les données respectent les règles de gestion (durées RG8, filières RG16, 5 candidatures actives
 * RG17, places RG20, un stage par type RG23, encadrant avant signature RG31, numéros RG30…).
 * S'exécute juste après DonneesLocales, sur une base vide uniquement.
 */
@Component
@Profile({"local", "demo"})
@org.springframework.core.annotation.Order(2)
public class JeuDeDemo implements CommandLineRunner {

    private static final LocalDate AUJOURDHUI = LocalDate.now();

    @PersistenceContext
    private EntityManager em;

    private final UtilisateurRepository utilisateurRepository;
    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConventionPdfService pdfService;
    private final AuthenticiteService authenticiteService;
    private final SignatureService signatureService;
    private final String motDePasseDemo;
    private final AdressesDemo adresses;
    private final CachetsDemo cachets;
    private final DocumentOfficielRepository documentRepository;

    private final Map<String, Filiere> filieres = new HashMap<>();
    private final Map<String, Competence> competences = new HashMap<>();
    private final Map<String, TuteurEntreprise> tuteurs = new HashMap<>();
    private final List<Enseignant> enseignants = new ArrayList<>();
    private final Map<String, Coordinateur> coordinateurs = new HashMap<>();
    private final Map<Integer, Integer> numerosConvention = new HashMap<>(); // dernier numéro donné pour chaque année
    private int numeroEtudiant = 2400100;

    public JeuDeDemo(UtilisateurRepository utilisateurRepository, FiliereRepository filiereRepository,
            CompetenceRepository competenceRepository, AnneeUniversitaireRepository anneeRepository,
            PasswordEncoder passwordEncoder, ConventionPdfService pdfService, AuthenticiteService authenticiteService, AdressesDemo adresses,
            SignatureService signatureService, CachetsDemo cachets, DocumentOfficielRepository documentRepository,
            @Value("${stageensa.demo.mot-de-passe:}") String motDePasseDemo) {
        this.utilisateurRepository = utilisateurRepository;
        this.filiereRepository = filiereRepository;
        this.competenceRepository = competenceRepository;
        this.anneeRepository = anneeRepository;
        this.passwordEncoder = passwordEncoder;
        this.pdfService = pdfService;
        this.authenticiteService = authenticiteService;
        this.signatureService = signatureService;
        this.motDePasseDemo = motDePasseDemo;
        this.adresses = adresses;
        this.cachets = cachets;
        this.documentRepository = documentRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Seulement juste après DonneesLocales (base vide au départ), jamais deux fois
        if (utilisateurRepository.findByEmailIgnoreCase(adresses.de("rh@atlasdigital-demo.ma")).isPresent()
                || utilisateurRepository.findByEmailIgnoreCase(adresses.de("coordinateur@ensa.ma")).isEmpty()) {
            return;
        }
        AnneeUniversitaire annee = anneeRepository.enCours().orElseThrow();
        for (String n : em.createQuery("select c.numero from Convention c where c.numero is not null", String.class).getResultList()) {
            numerosConvention.merge(Integer.valueOf(n.substring(5, 9)), Integer.valueOf(n.substring(10)), Math::max);
        }
        referentiels();
        comptes();
        Map<String, Entreprise> ent = entreprises();
        List<Etudiant> etudiants = etudiants(annee);
        List<Offre> offres = offres(annee, ent);
        candidatures(annee, etudiants, offres);
        anneeArchivee(ent);
        dossiers();
        validationPartielle(offres);
        notificationsEtJournal();
        String hash = passwordEncoder.encode(motDePasseDemo);
        utilisateurRepository.findAll().stream().filter(u -> u.getMotDePasse() == null).forEach(u -> u.setMotDePasse(hash));
    }

    /**
     * F2.3 : exemple de validation filière par filière. L'offre IID + GI « Assistant conversationnel » est validée
     * par le coordinateur GI : elle est publiée pour les étudiants GI seulement, et attend la décision du
     * coordinateur IID. Les autres offres reçoivent leurs lignes dans ValidationsOffresInitiales.
     */
    private void validationPartielle(List<Offre> offres) {
        offres.stream().filter(o -> o.getTitre().startsWith("PFE Assistant conversationnel")).findFirst().ifPresent(o -> {
            for (Filiere f : o.getFilieres()) {
                ValidationFiliere v = new ValidationFiliere(o, f, StatutValidationFiliere.EN_ATTENTE);
                if (f.getCode().equals("GI")) v.decider(coordinateurs.get("GI"), StatutValidationFiliere.VALIDEE, null);
                o.getValidations().add(v);
            }
            o.setStatut(StatutOffre.PUBLIEE);
        });
    }

    // ------------------------------------------------------------------ référentiels et comptes

    private void referentiels() {
        filiereRepository.findAll().forEach(f -> filieres.put(f.getCode(), f));
        // Filières réelles et compétences : créées par ReferentielInitial
        competenceRepository.findAll().forEach(c -> competences.put(c.getNom(), c));
    }

    private void comptes() {
        for (String email : new String[] {"enseignant@ensa.ma", "nadia.bennani@ensa.ma", "youssef.tazi@ensa.ma"}) {
            enseignants.add((Enseignant) utilisateurRepository.findByEmailIgnoreCase(adresses.de(email)).orElseThrow());
        }
        String[][] nouveaux = {{"amina.elfassi@ensa.ma", "El Fassi", "Amina"}, {"mounir.chraibi@ensa.ma", "Chraibi", "Mounir"},
                {"leila.lahlou@ensa.ma", "Lahlou", "Leila"}, {"hassan.mansouri@ensa.ma", "Mansouri", "Hassan"}};
        for (String[] n : nouveaux) {
            String[] p = adresses.identite(n[0], n[1], n[2]);
            enseignants.add(utilisateurRepository.save(new Enseignant(adresses.de(n[0]), p[0], p[1])));
        }
        adresses.enseignantsEnPlus().forEach((adresse, p) ->
                utilisateurRepository.save(new Enseignant(adresses.de(adresse), p[0], p[1])));
        // RG6 : un coordinateur de filière ne voit que sa filière (le coordinateur id 1 est général)
        Coordinateur ginf = coordinateur("coord.gi@ensa.ma", "Berrada", "Samir");
        ginf.setFiliere(filieres.get("GI"));
        cachets.ajouter(ginf);
        coordinateurs.put("GI", utilisateurRepository.save(ginf));
        // F2.3 : chaque filière a son coordinateur, qui valide les offres pour sa filière
        String[][] autres = {{"IID", "Alami", "Hind"}, {"MGSI", "Bennis", "Omar"}, {"GPEE", "Cherkaoui", "Rim"},
                {"GE", "Ziani", "Anas"}, {"IRIC", "Fikri", "Imane"}, {"GIND", "Naciri", "Walid"}};
        for (String[] c : autres) {
            if (filieres.get(c[0]) == null) continue;
            Coordinateur coord = coordinateur("coord." + c[0].toLowerCase() + "@ensa.ma", c[1], c[2]);
            coord.setFiliere(filieres.get(c[0]));
            cachets.ajouter(coord);
            coordinateurs.put(c[0], utilisateurRepository.save(coord));
        }
    }

    private Coordinateur coordinateur(String fictive, String nom, String prenom) {
        String[] p = adresses.identite(fictive, nom, prenom);
        return new Coordinateur(adresses.de(fictive), p[0], p[1]);
    }

    private Map<String, Entreprise> entreprises() {
        Map<String, Entreprise> m = new LinkedHashMap<>();
        m.put("ocp", (Entreprise) utilisateurRepository.findByEmailIgnoreCase(adresses.de("rh@ocp-demo.ma")).orElseThrow());
        tuteurs.put("ocp", em.createQuery("select t from TuteurEntreprise t where t.entreprise = :e", TuteurEntreprise.class)
                .setParameter("e", m.get("ocp")).getResultList().get(0));
        String[][] liste = {
                {"atlas", "rh@atlasdigital-demo.ma", "Atlas Digital", "Informatique & Digital", "Casablanca", "Mme Benjelloun", "Karima", "Benjelloun", "Lead développeuse"},
                {"mds", "stages@maghrebdata-demo.ma", "Maghreb Data Solutions", "Informatique & Digital", "Rabat", "M. Kettani", "Adil", "Kettani", "Data scientist senior"},
                {"sahara", "rh@saharaenergie-demo.ma", "Sahara Énergie", "Énergie", "Ouarzazate", "M. Ait Lahcen", "Brahim", "Ait Lahcen", "Ingénieur exploitation"},
                {"amal", "talents@banquealamal-demo.ma", "Banque Al Amal", "Banque & Finance", "Casablanca", "Mme Squalli", "Nadia", "Squalli", "Responsable risques"},
                {"jorf", "rh@jorfindustries-demo.ma", "Jorf Industries", "Industrie", "Jorf Lasfar", "M. Bouzid", "Omar", "Bouzid", "Chef de production"},
                {"telco", "stages@telconet-demo.ma", "TelcoNet Maroc", "Télécommunications", "Rabat", "Mme Hilali", "Sanae", "Hilali", "Architecte réseau"},
                {"agro", "rh@agrosouss-demo.ma", "Agro Souss", "Agroalimentaire", "Agadir", "M. Amrani", "Khalid", "Amrani", "Responsable qualité"},
                {"conseil", "contact@rabatconseil-demo.ma", "Rabat Conseil", "Conseil & Services", "Rabat", "Mme Naciri", "Houda", "Naciri", "Consultante senior"},
                {"khouribga", "stages@khouribgatech-demo.ma", "Khouribga Tech", "Informatique & Digital", "Khouribga", "M. Saidi", "Youssef", "Saidi", "CTO"}};
        for (String[] l : liste) {
            Entreprise e = new Entreprise(adresses.de(l[1]), l[2], l[3], l[4], l[5]);
            e.setStatutCompte(StatutCompteEntreprise.VALIDE);
            cachets.ajouter(e);
            utilisateurRepository.save(e);
            TuteurEntreprise t = new TuteurEntreprise();
            t.setPrenom(l[6]);
            t.setNom(l[7]);
            t.setEmail(adresses.de(l[6].toLowerCase() + "." + l[7].toLowerCase().replace(" ", "") + "@" + l[1].split("@")[1]));
            t.setFonction(l[8]);
            t.setEntreprise(e);
            em.persist(t);
            m.put(l[0], e);
            tuteurs.put(l[0], t);
        }
        // Deuxième entreprise en attente de validation (RG3), en plus de « Attente Demo »
        Entreprise nova = new Entreprise(adresses.de("hello@novastartup-demo.ma"), "Nova Startup", "Informatique & Digital", "Marrakech", "M. Idrissi");
        cachets.ajouter(nova);
        utilisateurRepository.save(nova);
        return m;
    }

    private List<Etudiant> etudiants(AnneeUniversitaire annee) {
        // prénom, nom, filière, année d'étude (5 = dernière année : seule à pouvoir postuler aux PFE, RG16)
        String[][] liste = {
                {"Rania", "Bouzidi", "IID", "5"}, {"Mehdi", "Kabbaj", "IID", "5"}, {"Ilyas", "Ziani", "IID", "5"},
                {"Kenza", "Filali", "IID", "5"}, {"Anas", "Belhaj", "IID", "4"}, {"Hiba", "Sbai", "IID", "3"},
                {"Ayoub", "Lamrani", "GI", "5"}, {"Salma", "Berrada", "GI", "5"}, {"Zakaria", "Ouali", "GI", "5"},
                {"Nour", "Essaidi", "GI", "5"}, {"Hamza", "Tahiri", "GI", "4"}, {"Lina", "Cherkaoui", "GI", "4"},
                {"Adam", "Guessous", "GI", "3"}, {"Youssef", "Amine", "IRIC", "5"}, {"Meryem", "Hakimi", "IRIC", "5"},
                {"Taha", "Benkirane", "IRIC", "5"}, {"Fatima", "Zahra", "IRIC", "4"}, {"Reda", "Alaoui", "IRIC", "3"},
                {"Imad", "Naji", "GIND", "5"}, {"Sofia", "Lahrichi", "GIND", "5"}, {"Karim", "Daoudi", "GIND", "4"},
                {"Nisrine", "Moussaoui", "GIND", "4"}, {"Bilal", "Rachidi", "GIND", "3"}, {"Oumaima", "Saadi", "GPEE", "5"},
                {"Walid", "Bennouna", "GPEE", "5"}, {"Asmae", "Kadiri", "GPEE", "4"}, {"Othmane", "Fassi", "GPEE", "4"},
                {"Yasmine", "Haddad", "GPEE", "3"}};
        List<Etudiant> res = new ArrayList<>();
        // Compétences du profil (valeur ajoutée : taux de compatibilité avec les offres)
        Map<String, String[]> parFiliere = Map.of(
                "IID", new String[] {"Python", "SQL", "Machine Learning", "Docker", "Java"},
                "GI", new String[] {"Java", "Spring Boot", "React", "SQL", "Docker"},
                "IRIC", new String[] {"Réseaux", "Cybersécurité", "Python", "Docker"},
                "GIND", new String[] {"Lean", "Gestion de projet", "Automatisme", "SQL"},
                "GPEE", new String[] {"Énergies renouvelables", "Gestion de projet", "Lean", "Python"});
        int i = 0;
        for (String[] l : liste) {
            Etudiant e = etudiant(l[0], l[1], l[2], Integer.parseInt(l[3]), annee);
            String[] choix = parFiliere.get(l[2]);
            // 2 à 4 compétences selon l'étudiant, pour varier les taux
            for (int k = 0; k < 2 + (i++ % 3); k++) e.getCompetences().add(competences.get(choix[(k + i) % choix.length]));
            res.add(e);
        }
        // Sara (compte de démonstration principal) : profil data
        utilisateurRepository.findByEmailIgnoreCase(adresses.de("sara.alaoui@usms.ac.ma")).map(u -> (Etudiant) u).ifPresent(sara -> {
            for (String c : new String[] {"Python", "SQL", "Machine Learning", "React"}) sara.getCompetences().add(competences.get(c));
        });
        return res;
    }

    private Etudiant etudiant(String prenom, String nom, String filiere, int anneeEtude, AnneeUniversitaire annee) {
        String email = adresses.de((prenom + "." + nom).toLowerCase().replace(" ", "") + "@usms.ac.ma");
        Etudiant e = new Etudiant(email, String.valueOf(numeroEtudiant++), nom, prenom, anneeEtude, filieres.get(filiere));
        e.setAnneeUniversitaire(annee);
        utilisateurRepository.save(e);
        // F1.1 : chaque étudiant inscrit figure dans la liste de l'école
        EtudiantReference r = new EtudiantReference();
        r.setNumeroEtudiant(e.getNumeroEtudiant());
        r.setNom(nom);
        r.setPrenom(prenom);
        r.setEmail(email);
        r.setFiliere(e.getFiliere());
        r.setAnneeEtude(anneeEtude);
        r.setAnneeUniversitaire(annee);
        em.persist(r);
        return e;
    }

    // ------------------------------------------------------------------ offres

    private record DefOffre(String ent, String titre, TypeOffre type, LocalDate debut, int mois, String lieu, int places,
            LocalDate limite, StatutOffre statut, String filieres, String competences) {
    }

    private static LocalDate d(int an, int mois, int jour) {
        return LocalDate.of(an, mois, jour);
    }

    private List<Offre> offres(AnneeUniversitaire annee, Map<String, Entreprise> ent) {
        TypeOffre pfe = TypeOffre.PFE, ete = TypeOffre.STAGE_ETE, ini = TypeOffre.STAGE_INITIATION;
        StatutOffre pub = StatutOffre.PUBLIEE;
        // Dates relatives à aujourd'hui pour les stages en cours, fixes (année 2027) pour les autres
        LocalDate debutEnCours = AUJOURDHUI.minusDays(50);
        LocalDate debutInit = AUJOURDHUI.plusDays(6);
        DefOffre[] defs = {
                new DefOffre("atlas", "PFE Plateforme de données temps réel", pfe, debutEnCours, 4, "Casablanca", 4, debutEnCours.minusDays(20), StatutOffre.CLOTUREE, "IID,GI", "Java,Spring Boot,SQL"),
                new DefOffre("conseil", "Stage d'initiation support informatique", ini, debutInit, 1, "Rabat", 3, debutInit.minusDays(3), pub, "IID,GI,IRIC", ""),
                new DefOffre("atlas", "PFE Application web de gestion RH", pfe, d(2027, 2, 1), 5, "Casablanca", 3, d(2027, 1, 15), pub, "IID,GI", "Java,React"),
                new DefOffre("mds", "PFE Détection de fraude par Machine Learning", pfe, d(2027, 2, 1), 6, "Rabat", 2, d(2027, 1, 15), pub, "IID", "Python,Machine Learning"),
                new DefOffre("amal", "PFE Tableau de bord du risque de crédit", pfe, d(2027, 2, 15), 5, "Casablanca", 2, d(2027, 1, 20), pub, "IID,GI", "SQL,Python"),
                new DefOffre("telco", "PFE Supervision d'un réseau 5G", pfe, d(2027, 2, 1), 5, "Rabat", 2, d(2027, 1, 10), pub, "IRIC", "Réseaux,Python"),
                new DefOffre("jorf", "PFE Optimisation de la chaîne logistique", pfe, d(2027, 2, 1), 4, "Jorf Lasfar", 2, d(2027, 1, 15), pub, "GIND", "Lean,Gestion de projet"),
                new DefOffre("ocp", "PFE Traitement des eaux industrielles", pfe, d(2027, 2, 1), 5, "Khouribga", 2, d(2027, 1, 15), pub, "GPEE", "Gestion de projet"),
                new DefOffre("sahara", "PFE Supervision d'une centrale solaire", pfe, d(2027, 2, 15), 5, "Ouarzazate", 2, d(2027, 1, 25), pub, "GI,IRIC,GPEE", "Python,Réseaux"),
                new DefOffre("mds", "Stage d'été Data Engineering", ete, d(2027, 7, 1), 2, "Rabat", 3, d(2027, 5, 15), pub, "IID,GI", "Python,SQL,Docker"),
                new DefOffre("atlas", "Stage d'été Développement mobile", ete, d(2027, 7, 1), 2, "Casablanca", 2, d(2027, 5, 31), pub, "IID,GI", "React"),
                new DefOffre("telco", "Stage d'été Administration réseaux", ete, d(2027, 7, 1), 2, "Rabat", 3, d(2027, 5, 31), pub, "IRIC", "Réseaux"),
                new DefOffre("jorf", "Stage d'été Maintenance industrielle", ete, d(2027, 7, 1), 3, "Jorf Lasfar", 3, d(2027, 5, 31), pub, "GIND,GPEE", "Lean"),
                new DefOffre("agro", "Stage d'été Qualité et procédés", ete, d(2027, 7, 5), 2, "Agadir", 2, d(2027, 6, 1), pub, "GPEE,GIND", "Gestion de projet"),
                new DefOffre("amal", "Stage d'été Analyse financière automatisée", ete, d(2027, 7, 1), 2, "Casablanca", 2, d(2027, 5, 15), pub, "IID", "Python,SQL"),
                new DefOffre("ocp", "Stage d'initiation découverte du site minier", ini, d(2027, 7, 1), 1, "Khouribga", 5, d(2027, 5, 31), pub, "GIND,GPEE,IID", ""),
                new DefOffre("agro", "Stage d'initiation industrie agroalimentaire", ini, d(2027, 7, 15), 1, "Agadir", 4, d(2027, 6, 15), pub, "GPEE", ""),
                new DefOffre("sahara", "Stage d'initiation énergies renouvelables", ini, d(2027, 7, 1), 2, "Ouarzazate", 3, d(2027, 6, 1), pub, "IRIC,GPEE,GIND", ""),
                new DefOffre("conseil", "PFE Transformation digitale d'un cabinet", pfe, d(2027, 2, 15), 4, "Rabat", 1, d(2027, 1, 31), pub, "GI,GIND", "Gestion de projet,Java"),
                new DefOffre("mds", "PFE Assistant conversationnel pour le service client", pfe, d(2027, 3, 1), 5, "Rabat", 2, d(2027, 2, 10), StatutOffre.EN_ATTENTE, "IID,GI", "Python,Machine Learning"),
                new DefOffre("telco", "Stage d'été Cybersécurité", ete, d(2027, 7, 1), 2, "Rabat", 2, d(2027, 6, 1), StatutOffre.EN_ATTENTE, "IRIC,GI", "Réseaux"),
                new DefOffre("jorf", "PFE Jumeau numérique d'une ligne de production", pfe, d(2027, 3, 1), 6, "Jorf Lasfar", 1, d(2027, 2, 1), StatutOffre.EN_ATTENTE, "GIND,GI", "Python"),
                new DefOffre("agro", "Stage d'été Supply chain", ete, d(2027, 7, 1), 2, "Agadir", 2, d(2027, 5, 15), StatutOffre.BROUILLON, "GIND", "Lean"),
                new DefOffre("amal", "PFE Application bancaire mobile", pfe, d(2027, 3, 1), 4, "Casablanca", 2, d(2027, 2, 1), StatutOffre.REFUSEE, "GI", "React"),
                new DefOffre("sahara", "Stage d'été Analyse de données énergétiques", ete, d(2027, 6, 15), 2, "Ouarzazate", 2, d(2027, 4, 30), StatutOffre.BROUILLON, "IID", "Python"),
                new DefOffre("ocp", "PFE Automatisation d'un atelier de production", pfe, d(2027, 2, 15), 5, "Khouribga", 3, d(2027, 1, 25), pub, "GIND,GPEE,IRIC,GE", "Automatisme,Gestion de projet"),
                new DefOffre("khouribga", "Stage d'été Développement d'un intranet", ete, d(2027, 7, 1), 2, "Khouribga", 3, d(2027, 5, 31), pub, "IID,GI,MGSI,IRIC", "Java,React"),
                new DefOffre("jorf", "Stage d'initiation bureau d'études", ini, d(2027, 7, 1), 1, "Jorf Lasfar", 4, d(2027, 6, 1), pub, "GIND,GPEE,GE", ""),
                new DefOffre("khouribga", "PFE Prévision de la demande par apprentissage automatique", pfe, d(2027, 2, 15), 5, "Khouribga", 2, d(2027, 1, 31), pub, "IID,GI", "Python,Machine Learning,SQL")};
        List<Offre> res = new ArrayList<>();
        for (DefOffre x : defs) {
            Offre o = new Offre();
            o.setTitre(x.titre());
            o.setDescription("Au sein de l'équipe, le stagiaire participera au projet « " + x.titre().replaceFirst("^(PFE|Stage d'été|Stage d'initiation) ", "")
                    + " » : analyse du besoin, réalisation, tests et présentation des résultats.");
            o.setType(x.type());
            o.setDureeMois(x.mois());
            o.setDateDebut(x.debut());
            o.setDateFin(x.debut().plusMonths(x.mois()));
            o.setLieu(x.lieu());
            o.setNombrePlaces(x.places());
            o.setDateLimite(x.limite());
            o.setStatut(x.statut());
            if (x.statut() == StatutOffre.REFUSEE) {
                o.setMotifRefus("Missions trop vagues : précisez les livrables attendus et l'encadrement prévu.");
            }
            o.setEntreprise(ent.get(x.ent()));
            o.setAnneeUniversitaire(annee);
            o.setDateCreation(AUJOURDHUI.minusDays(60 - res.size()).atTime(10, 0));
            for (String f : x.filieres().split(",")) o.getFilieres().add(filieres.get(f));
            if (!x.competences().isEmpty()) {
                for (String c : x.competences().split(",")) o.getCompetences().add(competences.get(c));
            }
            em.persist(o);
            res.add(o);
        }
        return res;
    }

    // ------------------------------------------------------------------ candidatures et conventions

    private boolean eligible(Etudiant e, Offre o) {
        // RG16 : filière de l'offre, et type de stage de l'année (3e : initiation, 4e : été, 5e : PFE)
        return o.getFilieres().stream().anyMatch(f -> f.getId().equals(e.getFiliere().getId()))
                && o.getType() == e.typeDeStage();
    }

    private void candidatures(AnneeUniversitaire annee, List<Etudiant> etudiants, List<Offre> offres) {
        Map<String, Etudiant> parNom = new HashMap<>();
        etudiants.forEach(e -> parNom.put(e.getPrenom() + " " + e.getNom(), e));
        Set<String> dejaCandidat = new HashSet<>();
        Map<Long, Integer> actives = new HashMap<>();
        Set<Long> stageConfirme = new HashSet<>();

        // 1) 16 stages confirmés (RG22) et leur convention, à différents stades de son cycle (RG26)
        Object[][] confirmes = {
                // étudiant, offre, statut de la convention, encadrant (index) ou -1
                {"Rania Bouzidi", 0, StatutConvention.SIGNEE, 3}, {"Mehdi Kabbaj", 0, StatutConvention.SIGNEE, 3},
                {"Ayoub Lamrani", 0, StatutConvention.SIGNEE, 4}, {"Salma Berrada", 0, StatutConvention.SIGNEE, 4},
                {"Hiba Sbai", 1, StatutConvention.VALIDEE, 2}, {"Adam Guessous", 1, StatutConvention.A_VALIDER, -1},
                {"Ilyas Ziani", 2, StatutConvention.SIGNEE, 1}, {"Zakaria Ouali", 2, StatutConvention.SIGNEE, 5},
                {"Kenza Filali", 3, StatutConvention.SIGNEE, 1}, {"Nour Essaidi", 4, StatutConvention.VALIDEE, 5},
                {"Youssef Amine", 5, StatutConvention.VALIDEE, 6}, {"Imad Naji", 6, StatutConvention.A_VALIDER, -1},
                {"Oumaima Saadi", 7, StatutConvention.A_VALIDER, -1}, {"Meryem Hakimi", 8, StatutConvention.BROUILLON, -1},
                {"Hamza Tahiri", 9, StatutConvention.BROUILLON, -1}, {"Fatima Zahra", 11, StatutConvention.A_VALIDER, -1}};
        for (Object[] c : confirmes) {
            Etudiant e = parNom.get((String) c[0]);
            Offre o = offres.get((Integer) c[1]);
            if (!eligible(e, o)) throw new IllegalStateException("Jeu de démo incohérent : " + c[0]);
            // Dates passées et cohérentes : candidature, acceptation, puis confirmation sous 7 jours (RG22)
            LocalDate base = o.getDateLimite().isBefore(AUJOURDHUI) ? o.getDateLimite() : AUJOURDHUI.minusDays(18);
            Candidature cand = candidature(e, o, StatutCandidature.ACCEPTEE, base.minusDays(30));
            cand.setDateAcceptation(base.minusDays(10).atTime(9, 0));
            cand.setDateConfirmation(base.minusDays(7).atTime(18, 0));
            dejaCandidat.add(e.getId() + "-" + o.getId());
            stageConfirme.add(e.getId());
            convention(cand, annee, (StatutConvention) c[2], (Integer) c[3]);
        }

        // 2) Sara et Yassine : comptes de démonstration du tableau de bord étudiant (F7.2)
        Etudiant sara = (Etudiant) utilisateurRepository.findByEmailIgnoreCase(adresses.de("sara.alaoui@usms.ac.ma")).orElseThrow();
        Etudiant yassine = (Etudiant) utilisateurRepository.findByEmailIgnoreCase(adresses.de("yassine.elidrissi@usms.ac.ma")).orElseThrow();
        Candidature s1 = candidature(sara, offres.get(2), StatutCandidature.ENTRETIEN, AUJOURDHUI.minusDays(12));
        entretien(s1, AUJOURDHUI.plusDays(3).atTime(10, 30));
        candidature(sara, offres.get(3), StatutCandidature.SOUMISE, AUJOURDHUI.minusDays(4));
        Candidature s3 = candidature(sara, offres.get(4), StatutCandidature.ACCEPTEE, AUJOURDHUI.minusDays(20));
        s3.setDateAcceptation(AUJOURDHUI.minusDays(2).atTime(11, 0));
        candidature(yassine, offres.get(9), StatutCandidature.EN_EXAMEN, AUJOURDHUI.minusDays(6));
        candidature(yassine, offres.get(14), StatutCandidature.SOUMISE, AUJOURDHUI.minusDays(1));
        Candidature y3 = candidature(yassine, offres.get(10), StatutCandidature.REFUSEE, AUJOURDHUI.minusDays(15));
        y3.setMotifRefus("Nous cherchons un profil qui connaît déjà le développement mobile.");
        for (Candidature c : List.of(s1, s3)) dejaCandidat.add(c.getEtudiant().getId() + "-" + c.getOffre().getId());
        dejaCandidat.addAll(List.of(sara.getId() + "-" + offres.get(3).getId(), yassine.getId() + "-" + offres.get(9).getId(),
                yassine.getId() + "-" + offres.get(14).getId(), yassine.getId() + "-" + offres.get(10).getId()));
        actives.put(sara.getId(), 2);
        actives.put(yassine.getId(), 2);

        // 3) 38 autres candidatures réparties automatiquement en respectant RG15, RG16, RG17 et RG22
        List<StatutCandidature> statuts = new ArrayList<>();
        Object[][] repartition = {{StatutCandidature.SOUMISE, 12}, {StatutCandidature.EN_EXAMEN, 7}, {StatutCandidature.ENTRETIEN, 5},
                {StatutCandidature.REFUSEE, 7}, {StatutCandidature.RETIREE, 3}, {StatutCandidature.ANNULEE, 4}};
        for (Object[] r : repartition) for (int i = 0; i < (Integer) r[1]; i++) statuts.add((StatutCandidature) r[0]);
        List<Offre> ouvertes = offres.stream().filter(o -> o.getStatut() == StatutOffre.PUBLIEE).toList();
        int curseur = 0;
        String[] motifs = {"Profil ne correspondant pas aux compétences demandées.", "Nombre de places atteint pour ce profil.",
                "Disponibilité incompatible avec les dates du stage.", "Un autre candidat a été retenu après entretien."};
        for (StatutCandidature st : statuts) {
            boolean place = false;
            for (int essai = 0; essai < etudiants.size() * ouvertes.size() && !place; essai++, curseur++) {
                Etudiant e = etudiants.get(curseur % etudiants.size());
                Offre o = ouvertes.get((curseur + curseur / etudiants.size()) % ouvertes.size());
                String cle = e.getId() + "-" + o.getId();
                if (dejaCandidat.contains(cle) || !eligible(e, o)) continue;
                boolean confirme = stageConfirme.contains(e.getId());
                boolean active = st == StatutCandidature.SOUMISE || st == StatutCandidature.EN_EXAMEN || st == StatutCandidature.ENTRETIEN;
                // RG22 : un stage confirmé annule les autres candidatures ; refusées ou retirées avant, elles le restent
                if (st == StatutCandidature.ANNULEE && !confirme || active && confirme) continue;
                if (active && actives.getOrDefault(e.getId(), 0) >= 5) continue; // RG17
                Candidature c = candidature(e, o, st, AUJOURDHUI.minusDays(2 + (curseur * 7L) % 95));
                if (st == StatutCandidature.ENTRETIEN) entretien(c, AUJOURDHUI.plusDays(2 + curseur % 9).atTime(9 + curseur % 7, 0));
                if (st == StatutCandidature.REFUSEE) c.setMotifRefus(motifs[curseur % motifs.length]);
                if (active) actives.merge(e.getId(), 1, Integer::sum);
                dejaCandidat.add(cle);
                place = true;
            }
            if (!place) throw new IllegalStateException("Jeu de démo : impossible de placer une candidature " + st);
        }
    }

    /** F3.1 : chaque étudiant a son CV, et chaque candidature son CV et sa lettre de motivation. */
    private void dossiers() {
        for (Etudiant e : em.createQuery("select e from Etudiant e", Etudiant.class).getResultList()) {
            byte[] pdf = DocumentsDemo.cv(e);
            e.setCv(new Fichier("cv-" + e.getNumeroEtudiant() + ".pdf", "application/pdf", pdf));
        }
        for (Candidature c : em.createQuery("select c from Candidature c", Candidature.class).getResultList()) {
            byte[] lettre = DocumentsDemo.lettre(c.getEtudiant(), c.getOffre(), c.getDateCandidature().toLocalDate());
            piece(c, TypePiece.CV, c.getEtudiant().getCv());
            piece(c, TypePiece.LETTRE_MOTIVATION, new Fichier("lettre-motivation.pdf", "application/pdf", lettre));
        }
    }

    private void piece(Candidature c, TypePiece type, Fichier fichier) {
        PieceJointe p = new PieceJointe();
        p.setCandidature(c);
        p.setType(type);
        p.setNomFichier(fichier.getNom());
        p.setFichier(fichier);
        c.getPieces().add(p);
    }

    private Candidature candidature(Etudiant e, Offre o, StatutCandidature statut, LocalDate date) {
        Candidature c = new Candidature();
        c.setEtudiant(e);
        c.setOffre(o);
        c.setStatut(statut);
        c.setDateCandidature(date.atTime(14, 0));
        c.setMessage("Bonjour, je suis très intéressé(e) par votre offre « " + o.getTitre() + " » et je reste disponible pour un entretien.");
        em.persist(c);
        return c;
    }

    private void entretien(Candidature c, LocalDateTime quand) {
        Entretien en = new Entretien();
        en.setCandidature(c);
        en.setDateHeure(quand);
        en.setLieu(c.getOffre().getEntreprise().getRaisonSociale() + ", " + c.getOffre().getLieu());
        em.persist(en);
    }

    private void convention(Candidature cand, AnneeUniversitaire annee, StatutConvention statut, int encadrant) {
        Offre o = cand.getOffre();
        Convention c = new Convention();
        c.setCandidature(cand);
        c.setAnneeUniversitaire(annee);
        c.setStatut(statut);
        c.setDateDebut(o.getDateDebut());
        c.setDateFin(o.getDateFin());
        if (statut != StatutConvention.BROUILLON) {
            String sujet = o.getTitre().replaceFirst("^(PFE|Stage d'été|Stage d'initiation) ", "");
            c.setSujet(sujet.substring(0, 1).toUpperCase() + sujet.substring(1));
            c.setMissions(o.getDescription());
            c.setTuteur(tuteurs.get(cleEntreprise(o.getEntreprise())));
            if (o.getType() == TypeOffre.PFE) c.setGratificationMensuelle(new BigDecimal("3500")); // RG25
        }
        em.persist(c);
        if (statut == StatutConvention.VALIDEE || statut == StatutConvention.SIGNEE) {
            // Validée avant le début du stage, même quand il est déjà commencé
            LocalDate jour = c.getDateDebut().isBefore(AUJOURDHUI) ? c.getDateDebut().minusDays(12) : AUJOURDHUI;
            c.setNumero(String.format("CONV-%d-%04d", jour.getYear(), numerosConvention.merge(jour.getYear(), 1, Integer::sum))); // RG30
            var verification = authenticiteService.nouvelleVerification();
            Enseignant choisi = encadrant < 0 ? null : enseignants.get(encadrant);
            Coordinateur coord = coordinateurs.get(cand.getEtudiant().getFiliere().getCode());
            c.setValidateur(coord);
            c.setDateValidation(jour);
            // Signée en ligne par l'étudiant, deux jours après la validation quand le stage est déjà commencé
            Etudiant etudiant = cand.getEtudiant();
            boolean signee = statut == StatutConvention.SIGNEE;
            LocalDate jourSignature = signee && jour.isBefore(AUJOURDHUI) ? jour.plusDays(2) : jour;
            if (signee) cachets.ajouter(etudiant);
            Function<Signataire, byte[]> generer = s -> pdfService.generer(c, choisi, ConventionPdfService.representant(signatureService.representantEcole()),
                    verification, jour, s, signatureService.entreprise("Pour l'entreprise", o.getEntreprise(), jour),
                    signatureService.filiere(coord, jour), signatureService.ecole("Pour l'école", jour));
            byte[] pdf = generer.apply(signee ? signatureService.etudiant("Le stagiaire", etudiant, jourSignature) : null);
            byte[] vierge = pdfService.generer(c, choisi, ConventionPdfService.representant(signatureService.representantEcole()), verification, jour, null, null,
                    signatureService.filiereALaMain(coord), null);
            c.setPdfVierge(Fichiers.vierge(c.getNumero(), vierge));
            c.setPdf(new Fichier(c.getNumero() + ".pdf", "application/pdf", pdf));
            authenticiteService.enregistrer(verification, TypeDocument.CONVENTION, c, pdf, vierge, false);
            if (jourSignature.isBefore(AUJOURDHUI)) {
                c.getPdf().setDateDepot(jourSignature.atTime(11, 0));
                documentRepository.findByCode(verification.code()).orElseThrow().setDateEmission(jourSignature.atTime(11, 0));
            }
            if (signee) c.setVersionSignee(c.getPdf()); // le même document, comme après « Signer en ligne »
            // Youssef Amine a signé à la main et déposé son fichier : le coordinateur doit le vérifier
            if (etudiant.getNom().equals("Amine")) {
                c.setVersionSignee(new Fichier(c.getNumero() + "-signee.pdf", "application/pdf",
                        generer.apply(new Signataire("Le stagiaire", etudiant.getNomComplet(), false, cachets.manuscrite(etudiant), null, null))));
            }
        }
        if (encadrant >= 0) {
            Affectation a = new Affectation();
            a.setConvention(c);
            a.setEnseignant(enseignants.get(encadrant));
            a.setDateAffectation(c.getDateDebut().isBefore(AUJOURDHUI) ? c.getDateDebut().minusDays(10) : AUJOURDHUI.minusDays(5));
            em.persist(a);
            if (c.getDateDebut().isBefore(AUJOURDHUI)) rapports(c, a.getEnseignant());
        }
    }

    private String cleEntreprise(Entreprise e) {
        return tuteurs.entrySet().stream().filter(t -> t.getValue().getEntreprise().getId().equals(e.getId()))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
    }

    /** RG33, RG35 : stage en cours. Un des quatre étudiants n'a rien déposé depuis plus de 15 jours (alerte). */
    private void rapports(Convention c, Enseignant encadrant) {
        boolean enRetard = c.getCandidature().getEtudiant().getNom().equals("Berrada");
        int[] joursDepuis = enRetard ? new int[] {36} : new int[] {36, 21, 6};
        int n = 1;
        for (int j : joursDepuis) {
            RapportAvancement r = new RapportAvancement();
            r.setConvention(c);
            r.setTitre("Rapport d'avancement n° " + n);
            byte[] pdf = DocumentsDemo.avancement(c.getCandidature().getEtudiant(), c.getSujet(), n++, AUJOURDHUI.minusDays(j));
            r.setFichier(new Fichier("rapport-avancement.pdf", "application/pdf", pdf));
            r.setDateDepot(AUJOURDHUI.minusDays(j).atTime(17, 0));
            em.persist(r);
            if (j > 10) {
                Commentaire co = new Commentaire();
                co.setRapport(r);
                co.setAuteur(encadrant);
                co.setContenu("Bon avancement. Pensez à détailler les tests réalisés dans le prochain rapport.");
                co.setDateHeure(r.getDateDepot().plusDays(2));
                em.persist(co);
            }
        }
    }

    // ------------------------------------------------------------------ année 2025-2026 clôturée (RG48)

    private void anneeArchivee(Map<String, Entreprise> ent) {
        AnneeUniversitaire ancienne = new AnneeUniversitaire("2025-2026", d(2025, 9, 1), d(2026, 7, 31));
        ancienne.setCloturee(true);
        em.persist(ancienne);
        String[][] anciens = {{"Ghita", "Benslimane", "IID"}, {"Achraf", "Mouline", "IID"}, {"Sanaa", "Tounsi", "IID"},
                {"Driss", "Lazrak", "GI"}, {"Houda", "Bennani", "GI"}, {"Marouane", "Sefrioui", "GI"}};
        String[][] defs = {{"atlas", "PFE Portail de suivi des commandes", "Casablanca"}, {"mds", "PFE Prévision des ventes", "Rabat"},
                {"ocp", "PFE Tableau de bord de production", "Khouribga"}};
        List<Offre> offres = new ArrayList<>();
        for (String[] x : defs) {
            Offre o = new Offre();
            o.setTitre(x[1]);
            o.setDescription("Projet de fin d'études de l'année 2025-2026.");
            o.setType(TypeOffre.PFE);
            o.setDureeMois(4);
            o.setDateDebut(d(2026, 2, 2));
            o.setDateFin(d(2026, 6, 2));
            o.setLieu(x[2]);
            o.setNombrePlaces(2);
            o.setDateLimite(d(2026, 1, 10));
            o.setStatut(StatutOffre.CLOTUREE);
            o.setEntreprise(ent.get(x[0]));
            o.setAnneeUniversitaire(ancienne);
            o.getFilieres().add(filieres.get("IID"));
            o.getFilieres().add(filieres.get("GI"));
            em.persist(o);
            offres.add(o);
        }
        double[] notes = {15.2, 13.4, 16.8, 11.9, 14.5};
        Mention[] mentions = {Mention.BIEN, Mention.ASSEZ_BIEN, Mention.TRES_BIEN, Mention.PASSABLE, Mention.BIEN};
        for (int i = 0; i < anciens.length; i++) {
            Etudiant e = etudiant(anciens[i][0], anciens[i][1], anciens[i][2], 5, ancienne);
            Offre o = offres.get(i / 2);
            if (i == 5) { // une candidature refusée
                Candidature c = candidature(e, o, StatutCandidature.REFUSEE, d(2025, 12, 15));
                c.setMotifRefus("Places déjà attribuées.");
                continue;
            }
            Candidature cand = candidature(e, o, StatutCandidature.ACCEPTEE, d(2025, 12, 1));
            cand.setDateAcceptation(d(2025, 12, 20).atTime(10, 0));
            cand.setDateConfirmation(d(2025, 12, 22).atTime(10, 0));
            Convention c = new Convention();
            c.setCandidature(cand);
            c.setAnneeUniversitaire(ancienne);
            c.setStatut(StatutConvention.SIGNEE);
            c.setNumero(String.format("CONV-2025-%04d", i + 1));
            c.setDateDebut(o.getDateDebut());
            c.setDateFin(o.getDateFin());
            c.setSujet(o.getTitre().substring(4));
            c.setMissions(o.getDescription());
            c.setTuteur(tuteurs.get(cleEntreprise(o.getEntreprise())));
            c.setNoteFinale(notes[i]);
            c.setAdmis(true);
            c.setMention(mentions[i]);
            em.persist(c);
            Affectation a = new Affectation();
            a.setConvention(c);
            a.setEnseignant(enseignants.get(i % enseignants.size()));
            a.setDateAffectation(d(2026, 1, 20));
            em.persist(a);
            EvaluationTuteur ev = new EvaluationTuteur(); // la note finale en dépend (RG41)
            ev.setConvention(c);
            ev.setDateEvaluation(c.getDateFin().plusDays(3));
            ev.setAppreciation("Stage sérieux, objectifs atteints.");
            for (CritereEvaluation critere : em.createQuery("select k from CritereEvaluation k", CritereEvaluation.class).getResultList()) {
                NoteCritere note = new NoteCritere();
                note.setEvaluation(ev);
                note.setCritere(critere);
                note.setNote((int) Math.round(notes[i]));
                ev.getNotes().add(note);
            }
            em.persist(ev);
        }
    }

    // ------------------------------------------------------------------ notifications (F7.1) et journal (F7.5)

    private void notificationsEtJournal() {
        Utilisateur sara = utilisateurRepository.findByEmailIgnoreCase(adresses.de("sara.alaoui@usms.ac.ma")).orElseThrow();
        Utilisateur coord = utilisateurRepository.findByEmailIgnoreCase(adresses.de("coordinateur@ensa.ma")).orElseThrow();
        notification(sara, "ENTRETIEN_PLANIFIE", "Entretien planifié pour « PFE Application web de gestion RH » le "
                + Dates.jour(AUJOURDHUI.plusDays(3)) + " à 10:30.", 1, false);
        notification(sara, "CANDIDATURE_ACCEPTEE", "Votre candidature à « PFE Tableau de bord du risque de crédit » est acceptée : "
                + "confirmez-la dans les 7 jours.", 2, false);
        notification(sara, "CANDIDATURE_EXAMEN", "Banque Al Amal examine votre candidature.", 9, true);
        notification(coordinateurs.get("GIND"), "CONVENTION_A_VALIDER", "Nouvelle convention à valider : Imad Naji chez Jorf Industries.", 1, false);
        notification(coord, "ENTREPRISE_A_VALIDER", "Nouvelle entreprise à valider : Nova Startup (Marrakech).", 3, false);
        Object[][] journal = {
                {coordinateurs.get("GI").getNomComplet(), "COORDINATEUR", "Validation", "Offre n° 12 « Stage d'été Data Engineering »", 9},
                {coord.getNomComplet(), "COORDINATEUR", "Validation", "Compte entreprise Atlas Digital", 20},
                {"Système", null, "Tâches planifiées", "Clôture des offres échues, rappels de rapports", 1},
                {"Karima Benjelloun", "ENTREPRISE", "Soumission d'offre", "« PFE Assistant conversationnel pour le service client »", 2}};
        for (Object[] j : journal) {
            JournalAction a = new JournalAction();
            a.setAuteur((String) j[0]);
            a.setRoleAuteur((String) j[1]);
            a.setAction((String) j[2]);
            a.setDetails((String) j[3]);
            a.setDateHeure(LocalDateTime.of(AUJOURDHUI.minusDays((Integer) j[4]), LocalTime.of(9, 30)));
            em.persist(a);
        }
    }

    private void notification(Utilisateur u, String type, String message, int joursAvant, boolean lue) {
        Notification n = new Notification();
        n.setDestinataire(u);
        n.setType(type);
        n.setMessage(message);
        n.setLue(lue);
        n.setDateCreation(AUJOURDHUI.minusDays(joursAvant).atTime(8, 15));
        em.persist(n);
    }
}
