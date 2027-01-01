package ma.ensa.backend.config;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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

    public static final String[] COMPETENCES = {"Java", "Spring Boot", "React", "SQL", "Python", "Docker", "Machine Learning",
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
        // Une seule lecture par table : au réveil du serveur, une requête par ligne coûterait plusieurs secondes
        Map<String, Filiere> filieres = filiereRepository.findAll().stream().collect(Collectors.toMap(Filiere::getCode, f -> f));
        for (String[] f : FILIERES) {
            // Cycle ingénieur de 5 ans (2 années préparatoires + 3 années de filière) : la troisième année du cycle ouvre le PFE (RG16)
            Filiere filiere = filieres.getOrDefault(f[0], new Filiere(f[0], f[1], 5));
            if (filiere.getId() != null && f[1].equals(filiere.getNom()) && f[2].equals(filiere.getDepartement())) continue;
            filiere.setNom(f[1]);
            filiere.setDepartement(f[2]);
            filiereRepository.save(filiere);
        }
        Set<String> connues = competenceRepository.findAll().stream().map(c -> c.getNom().toLowerCase()).collect(Collectors.toSet());
        for (String c : COMPETENCES) {
            if (!connues.contains(c.toLowerCase())) {
                competenceRepository.save(new Competence(c));
            }
        }
    }
}
