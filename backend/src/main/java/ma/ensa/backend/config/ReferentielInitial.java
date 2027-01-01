package ma.ensa.backend.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.referentiel.CompetenceRepository;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.referentiel.FiliereRepository;

/**
 * Référentiel de l'ENSA Khouribga, créé au démarrage dans tous les environnements (local et en ligne).
 * Ajoute ce qui manque et met à jour le nom et le département ; ne supprime jamais rien.
 */
@Component
@Order(0)
public class ReferentielInitial implements CommandLineRunner {

    /** code, nom complet, département */
    static final String[][] FILIERES = {
            {"IID", "Informatique et Ingénierie des Données", "Mathématiques et Informatique"},
            {"GI", "Génie Informatique", "Mathématiques et Informatique"},
            {"MGSI", "Management et Gouvernance des Systèmes d'Information", "Mathématiques et Informatique"},
            {"GPEE", "Génie des Procédés, de l'Énergie et de l'Environnement", "Génie des Procédés"},
            {"GE", "Génie Électrique", "Génie Électrique"},
            {"IRIC", "Ingénierie des Réseaux Intelligents et Cybersécurité", "Cybersécurité, Réseaux et Télécoms"},
            {"GIND", "Génie Industriel", "Génie Industriel"}};

    static final String[] COMPETENCES = {"Java", "Spring Boot", "React", "SQL", "Python", "Docker", "Machine Learning",
            "Réseaux", "Cybersécurité", "Lean", "Gestion de projet", "Électronique", "Automatisme", "Énergies renouvelables"};

    private final FiliereRepository filiereRepository;
    private final CompetenceRepository competenceRepository;

    public ReferentielInitial(FiliereRepository filiereRepository, CompetenceRepository competenceRepository) {
        this.filiereRepository = filiereRepository;
        this.competenceRepository = competenceRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (String[] f : FILIERES) {
            // Cycle ingénieur de 5 ans (2 années préparatoires + 3 années de filière) : la troisième année du cycle ouvre le PFE (RG16)
            Filiere filiere = filiereRepository.findByCode(f[0]).orElseGet(() -> new Filiere(f[0], f[1], 5));
            filiere.setNom(f[1]);
            filiere.setDepartement(f[2]);
            filiereRepository.save(filiere);
        }
        for (String c : COMPETENCES) {
            if (competenceRepository.findByNomIgnoreCase(c).isEmpty()) {
                competenceRepository.save(new Competence(c));
            }
        }
    }
}
