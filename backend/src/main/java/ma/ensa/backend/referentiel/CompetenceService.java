package ma.ensa.backend.referentiel;

import java.text.Normalizer;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.config.ReferentielInitial;

/** Compétences d'une offre ou d'un étudiant : celles de la liste, et celles ajoutées avec « Autre » (ajout hors cahier des charges). */
@Service
public class CompetenceService {

    static final int AJOUTS_MAX = 10;
    static final int LONGUEUR_MAX = 40;
    /** Lettres et chiffres, plus les signes des noms techniques : C++, C#, .NET, Node.js, CI/CD, R&D. */
    private static final Pattern NOM = Pattern.compile("\\.?[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} .+#/&'’()-]*");

    private final CompetenceRepository competenceRepository;

    public CompetenceService(CompetenceRepository competenceRepository) {
        this.competenceRepository = competenceRepository;
    }

    /** Liste proposée à tous : celle de départ, et les compétences d'offres publiées (donc relues par un coordinateur). */
    @Transactional(readOnly = true)
    public List<Competence> proposees() {
        return competenceRepository.proposees(List.of(ReferentielInitial.COMPETENCES));
    }

    /** Compétences cochées et ajoutées. Un nom déjà connu (casse, accents, espaces et tirets ignorés) est repris, jamais créé deux fois. */
    @Transactional
    public Set<Competence> choisies(Collection<Long> ids, Collection<String> ajouts) {
        Set<Competence> resultat = new HashSet<>();
        if (ids != null && !ids.isEmpty()) {
            Set<Long> distincts = new HashSet<>(ids);
            resultat.addAll(competenceRepository.findAllById(distincts));
            if (resultat.size() != distincts.size()) throw new ResourceNotFoundException("Compétence introuvable");
        }
        if (ajouts == null || ajouts.isEmpty()) return resultat;
        if (ajouts.size() > AJOUTS_MAX) throw new BusinessException("Ajoutez au maximum " + AJOUTS_MAX + " compétences à la fois");
        Map<String, Competence> connues = new HashMap<>();
        competenceRepository.findAll().forEach(c -> connues.putIfAbsent(cle(c.getNom()), c));
        for (String ajout : ajouts) {
            String nom = nettoyer(ajout);
            resultat.add(connues.computeIfAbsent(cle(nom), k -> competenceRepository.save(new Competence(nom))));
        }
        return resultat;
    }

    private static String nettoyer(String saisie) {
        String nom = saisie == null ? "" : Normalizer.normalize(saisie, Normalizer.Form.NFC).trim().replaceAll("\\s+", " ");
        if (nom.isEmpty()) throw new BusinessException("Écrivez le nom de la compétence à ajouter");
        if (nom.length() > LONGUEUR_MAX) throw new BusinessException("Le nom d'une compétence ne dépasse pas " + LONGUEUR_MAX + " caractères");
        if (!NOM.matcher(nom).matches() || nom.chars().noneMatch(Character::isLetter)) {
            throw new BusinessException("« " + nom + " » n'est pas un nom de compétence valide");
        }
        return nom.substring(0, 1).toUpperCase() + nom.substring(1);
    }

    private static String cle(String nom) {
        return Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().replaceAll("[\\s-]+", "");
    }
}
