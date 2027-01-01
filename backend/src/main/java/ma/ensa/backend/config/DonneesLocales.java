package ma.ensa.backend.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.compte.EtudiantReference;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.Salle;
import ma.ensa.backend.soutenance.Jury;
import ma.ensa.backend.soutenance.MembreJury;
import ma.ensa.backend.soutenance.RapportFinal;
import ma.ensa.backend.soutenance.RoleJury;
import ma.ensa.backend.soutenance.Soutenance;
import ma.ensa.backend.suivi.Affectation;
import ma.ensa.backend.utilisateur.TuteurEntreprise;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.referentiel.CompetenceRepository;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.referentiel.FiliereRepository;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.StatutCompteEntreprise;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Premiers comptes de démonstration, complétés par JeuDeDemo. Profils "local" (base H2 en mémoire)
 * et "demo" (chargement volontaire d'une base vide, voir application-demo.properties).
 */
@Component
@org.springframework.core.annotation.Order(1)
@Profile({"local", "demo"})
public class DonneesLocales implements CommandLineRunner {

    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final UtilisateurRepository utilisateurRepository;

    @PersistenceContext
    private EntityManager em;

    @org.springframework.beans.factory.annotation.Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${stageensa.demo.mot-de-passe}")
    private String motDePasseDemo;

    @org.springframework.beans.factory.annotation.Autowired
    private AdressesDemo adresses;

    @org.springframework.beans.factory.annotation.Autowired
    private CachetsDemo cachets;

    public DonneesLocales(FiliereRepository filiereRepository, CompetenceRepository competenceRepository,
            AnneeUniversitaireRepository anneeRepository, UtilisateurRepository utilisateurRepository) {
        this.filiereRepository = filiereRepository;
        this.competenceRepository = competenceRepository;
        this.anneeRepository = anneeRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        // Les filières et compétences viennent de ReferentielInitial (tous profils) : on teste un compte de démo
        // Jamais sur une base qui contient déjà un compte
        if (utilisateurRepository.count() > 0) return;
        if (motDePasseDemo == null || motDePasseDemo.length() < 8) {
            throw new IllegalStateException("Mot de passe des comptes de démonstration absent ou trop court (8 caractères minimum)");
        }
        AnneeUniversitaire annee = anneeRepository.save(
                new AnneeUniversitaire("2026-2027", LocalDate.of(2026, 9, 1), LocalDate.of(2027, 7, 31)));
        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        // id 1
        String[] general = adresses.identite("coordinateur@ensa.ma", "ENSAKH", "Coordinateur");
        Coordinateur principal = new Coordinateur(adresses.de("coordinateur@ensa.ma"), general[0], general[1]);
        cachets.ajouter(principal);
        utilisateurRepository.save(principal);
        // id 2
        Entreprise ocp = new Entreprise(adresses.de("rh@ocp-demo.ma"), "OCP Demo", "Mines & Phosphates", "Khouribga", "M. Responsable");
        ocp.setStatutCompte(StatutCompteEntreprise.VALIDE);
        cachets.ajouter(ocp);
        utilisateurRepository.save(ocp);
        // id 3 : entreprise pas encore validée (RG3)
        Entreprise attente = new Entreprise(adresses.de("contact@attente-demo.ma"), "Attente Demo", "Conseil & Services", "Rabat", "Mme Attente");
        cachets.ajouter(attente);
        utilisateurRepository.save(attente);
        // id 4
        utilisateurRepository.save(enseignant("enseignant@ensa.ma", "Alami", "Karim"));
        // id 5, 6
        Etudiant e1 = new Etudiant(adresses.de("sara.alaoui@usms.ac.ma"), "2201234", "Alaoui", "Sara", 5, iid);
        e1.setAnneeUniversitaire(annee);
        utilisateurRepository.save(e1);
        Etudiant e2 = new Etudiant(adresses.de("yassine.elidrissi@usms.ac.ma"), "2301101", "El Idrissi", "Yassine", 4, iid);
        e2.setAnneeUniversitaire(annee);
        utilisateurRepository.save(e2);
        stagesTermines(annee, iid, ocp);
        listeEcole(annee, iid, filiereRepository.findAll().stream().filter(f -> f.getCode().equals("GI")).findFirst().orElseThrow());
        // Jour 4 : tous les comptes fictifs partagent le mot de passe de démo (RG1 : stocké haché)
        String hash = passwordEncoder.encode(motDePasseDemo);
        utilisateurRepository.findAll().forEach(u -> u.setMotDePasse(hash));
    }

    private Enseignant enseignant(String fictive, String nom, String prenom) {
        String[] p = adresses.identite(fictive, nom, prenom);
        return new Enseignant(adresses.de(fictive), p[0], p[1]);
    }

    /** F1.1 : liste de l'école. Les 5 étudiants qui ont un compte, plus 2 qui peuvent encore s'inscrire. */
    private void listeEcole(AnneeUniversitaire annee, Filiere iid, Filiere ginf) {
        utilisateurRepository.findAll().stream().filter(u -> u instanceof Etudiant).map(u -> (Etudiant) u).forEach(e ->
                em.persist(reference(e.getNumeroEtudiant(), e.getNom(), e.getPrenom(), e.getEmail(), e.getFiliere(), e.getAnneeEtude(), annee)));
        em.persist(reference("2201235", "Benali", "Omar", adresses.de("omar.benali@usms.ac.ma"), iid, 5, annee));
        em.persist(reference("2301102", "Tazi", "Salma", adresses.de("salma.tazi@usms.ac.ma"), ginf, 4, annee));
    }

    private static EtudiantReference reference(String numero, String nom, String prenom, String email, Filiere f, int annee,
            AnneeUniversitaire au) {
        EtudiantReference r = new EtudiantReference();
        r.setNumeroEtudiant(numero);
        r.setNom(nom);
        r.setPrenom(prenom);
        r.setEmail(email);
        r.setFiliere(f);
        r.setAnneeEtude(annee);
        r.setAnneeUniversitaire(au);
        return r;
    }

    /**
     * Jour 3 : deux PFE déjà terminés (impossible à créer par l'API, les règles l'empêchent) pour tester le suivi et les soutenances.
     * id 7, 8 : deux autres enseignants (jury) ; id 9 Omar (soutenance à planifier) ; id 10 Imane (soutenue hier, notes à saisir) ;
     * id 11 Hamza (rapport final déposé, encadré par Tazi : sert à tester les conflits RG40).
     */
    private void stagesTermines(AnneeUniversitaire annee, Filiere iid, Entreprise ocp) {
        Enseignant alami = (Enseignant) utilisateurRepository.findByEmailIgnoreCase(adresses.de("enseignant@ensa.ma")).orElseThrow();
        Enseignant bennani = utilisateurRepository.save(enseignant("nadia.bennani@ensa.ma", "Bennani", "Nadia"));
        Enseignant tazi = utilisateurRepository.save(enseignant("youssef.tazi@ensa.ma", "Tazi", "Youssef"));
        Etudiant omar = new Etudiant(adresses.de("omar.bennis@usms.ac.ma"), "2201300", "Bennis", "Omar", 5, iid);
        omar.setAnneeUniversitaire(annee);
        utilisateurRepository.save(omar);
        Etudiant imane = new Etudiant(adresses.de("imane.chraibi@usms.ac.ma"), "2201301", "Chraibi", "Imane", 5, iid);
        imane.setAnneeUniversitaire(annee);
        utilisateurRepository.save(imane);
        Etudiant hamza = new Etudiant(adresses.de("hamza.rami@usms.ac.ma"), "2201302", "Rami", "Hamza", 5, iid);
        hamza.setAnneeUniversitaire(annee);
        utilisateurRepository.save(hamza);
        Salle a1 = new Salle("Salle A1", 30);
        em.persist(a1);
        em.persist(new Salle("Amphi 1", 120));

        TuteurEntreprise tuteur = new TuteurEntreprise();
        tuteur.setNom("Ouazzani");
        tuteur.setPrenom("Rachid");
        tuteur.setEmail(adresses.de("rachid.ouazzani@ocp-demo.ma"));
        tuteur.setFonction("Responsable data");
        tuteur.setEntreprise(ocp);
        em.persist(tuteur);

        LocalDate fin = LocalDate.now().minusDays(10);
        LocalDate debut = fin.minusMonths(4);
        Offre offre = new Offre();
        offre.setTitre("PFE Maintenance prédictive");
        offre.setDescription("Prédire les pannes des convoyeurs à partir des capteurs.");
        offre.setType(TypeOffre.PFE);
        offre.setDureeMois(4);
        offre.setDateDebut(debut);
        offre.setDateFin(fin);
        offre.setLieu("Khouribga");
        offre.setNombrePlaces(3);
        offre.setDateLimite(debut.minusMonths(1));
        offre.setStatut(StatutOffre.CLOTUREE);
        offre.setEntreprise(ocp);
        offre.getFilieres().add(iid);
        offre.setAnneeUniversitaire(annee);
        em.persist(offre);

        int rang = 1;
        for (Etudiant e : new Etudiant[] {omar, imane, hamza}) {
            Candidature cand = new Candidature();
            cand.setEtudiant(e);
            cand.setOffre(offre);
            cand.setMessage("Candidature PFE");
            cand.setStatut(StatutCandidature.ACCEPTEE);
            cand.setDateAcceptation(debut.minusMonths(1).atStartOfDay());
            cand.setDateConfirmation(debut.minusMonths(1).plusDays(2).atStartOfDay());
            em.persist(cand);
            Convention c = new Convention();
            c.setCandidature(cand);
            c.setAnneeUniversitaire(annee);
            c.setNumero(String.format("CONV-%d-%04d", debut.getYear(), rang++)); // RG30
            c.setStatut(StatutConvention.SIGNEE);
            c.setDateDebut(debut);
            c.setDateFin(fin);
            c.setSujet(offre.getTitre());
            c.setMissions(offre.getDescription());
            c.setGratificationMensuelle(new BigDecimal("3000"));
            c.setTuteur(tuteur);
            em.persist(c);
            Affectation a = new Affectation();
            a.setConvention(c);
            a.setEnseignant(e == hamza ? tazi : alami);
            em.persist(a);
            if (e == imane) soutenanceHier(c, a1, alami, bennani, tazi);
            if (e == hamza) em.persist(rapportFinal(c, RapportsDemo.copiePartielle(e.getNomComplet(), iid.getNom(), annee.getLibelle()), 2));
        }
    }

    private void soutenanceHier(Convention c, Salle salle, Enseignant encadrant, Enseignant president, Enseignant examinateur) {
        var e = c.getCandidature().getEtudiant();
        em.persist(rapportFinal(c, RapportsDemo.original(e.getNomComplet(), e.getFiliere().getNom(), c.getAnneeUniversitaire().getLibelle()), 10));
        Soutenance s = new Soutenance();
        s.setConvention(c);
        s.setDateHeure(LocalDateTime.of(LocalDate.now().minusDays(1), LocalTime.of(10, 0)));
        s.setDureeMinutes(45);
        s.setSalle(salle);
        Jury jury = new Jury();
        Object[][] membres = {{president, RoleJury.PRESIDENT}, {encadrant, RoleJury.ENCADRANT}, {examinateur, RoleJury.EXAMINATEUR}};
        for (Object[] m : membres) {
            MembreJury mj = new MembreJury();
            mj.setJury(jury);
            mj.setEnseignant((Enseignant) m[0]);
            mj.setRole((RoleJury) m[1]);
            jury.getMembres().add(mj);
        }
        s.setJury(jury);
        em.persist(s);
    }

    // Vrais rapports (texte lisible) pour montrer l'anti-plagiat : celui de Hamza, déposé après, recopie une partie de celui d'Imane
    private static RapportFinal rapportFinal(Convention c, byte[] pdf, int deposeIlYaJours) {
        RapportFinal r = new RapportFinal();
        r.setDateDepot(LocalDateTime.now().minusDays(deposeIlYaJours));
        r.setConvention(c);
        r.setFichier(new Fichier("rapport-final.pdf", "application/pdf", pdf));
        r.setTailleOctets(pdf.length);
        return r;
    }
}
