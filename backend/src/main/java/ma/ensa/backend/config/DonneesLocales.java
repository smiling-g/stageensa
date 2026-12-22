package ma.ensa.backend.config;

import java.time.LocalDate;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.referentiel.AnneeUniversitaire;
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
 * Petit jeu de données pour le profil "local" uniquement (base H2 en mémoire).
 * Le vrai jeu de démonstration (30 étudiants, 10 entreprises...) arrive au Jour 5.
 */
@Component
@Profile("local")
public class DonneesLocales implements CommandLineRunner {

    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final UtilisateurRepository utilisateurRepository;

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
        if (filiereRepository.count() > 0) return;
        AnneeUniversitaire annee = anneeRepository.save(
                new AnneeUniversitaire("2026-2027", LocalDate.of(2026, 9, 1), LocalDate.of(2027, 7, 31)));
        Filiere iid = filiereRepository.save(new Filiere("IID", "Ingénierie Informatique et Données", 5));
        filiereRepository.save(new Filiere("GINF", "Génie Informatique", 5));
        for (String c : new String[] {"Java", "Spring Boot", "React", "SQL", "Python"}) {
            competenceRepository.save(new Competence(c));
        }
        // id 1
        utilisateurRepository.save(new Coordinateur("coordinateur@ensa.ma", "Gherabi", "Coordinateur"));
        // id 2
        Entreprise ocp = new Entreprise("rh@ocp-demo.ma", "OCP Demo", "Mines & Phosphates", "Khouribga", "M. Responsable");
        ocp.setStatutCompte(StatutCompteEntreprise.VALIDE);
        utilisateurRepository.save(ocp);
        // id 3 : entreprise pas encore validée (RG3)
        utilisateurRepository.save(new Entreprise("contact@attente-demo.ma", "Attente Demo", "Conseil & Services", "Rabat", "Mme Attente"));
        // id 4
        utilisateurRepository.save(new Enseignant("enseignant@ensa.ma", "Alami", "Karim"));
        // id 5, 6
        Etudiant e1 = new Etudiant("sara.alaoui@usms.ac.ma", "2201234", "Alaoui", "Sara", 5, iid);
        e1.setAnneeUniversitaire(annee);
        utilisateurRepository.save(e1);
        Etudiant e2 = new Etudiant("yassine.elidrissi@usms.ac.ma", "2301101", "El Idrissi", "Yassine", 4, iid);
        e2.setAnneeUniversitaire(annee);
        utilisateurRepository.save(e2);
    }
}
