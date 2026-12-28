package ma.ensa.backend.assistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import ma.ensa.backend.utilisateur.Role;

/**
 * Ajout hors cahier des charges (assistant Nis) : étape « recherche » du RAG.
 * Retrouve les fiches de la base de connaissances les plus proches d'une question, par TF-IDF et similarité cosinus :
 * - chaque texte devient une liste de racines de mots (minuscules, sans accents, sans mots vides, 6 premières lettres) ;
 * - un mot pèse d'autant plus qu'il est fréquent dans la fiche (TF) et rare dans les autres fiches (IDF) ;
 * - le score d'une fiche est le cosinus entre son vecteur et celui de la question, plus la moitié du même calcul fait
 *   sur son titre seul (le titre résume le sujet).
 * Aucun appel extérieur : tout est calculé sur le serveur.
 */
@Component
public class RechercheFiches {

    /** En dessous de ce score, la fiche n'a presque aucun mot en commun avec la question. */
    static final double SCORE_MIN = 0.08;

    /** Part du titre dans le score, réglée sur une soixantaine de questions courantes (voir AssistantTest). */
    static final double POIDS_TITRE = 0.5;

    private static final Set<String> MOTS_VIDES = Set.of(
            "le", "la", "les", "un", "une", "des", "de", "du", "au", "aux", "et", "ou", "en", "a", "est", "sont",
            "ce", "cet", "cette", "ces", "ca", "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses", "notre", "nos",
            "votre", "vos", "leur", "leurs", "je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "me", "te",
            "se", "moi", "toi", "qui", "que", "qu", "quoi", "quel", "quelle", "quels", "quelles", "dont", "ne", "pas", "plus",
            "pour", "par", "sur", "dans", "avec", "sans", "sous", "entre", "comme", "mais", "donc", "car", "si", "y",
            "faire", "fait", "peux", "peut", "puis", "dois", "doit", "comment", "combien", "quand", "pourquoi", "avoir",
            "ai", "as", "etre", "suis", "es", "bonjour", "merci", "nis", "stp", "svp", "faut", "reste", "veux", "voudrais");

    private final List<FicheConnaissance> fiches;
    private final List<Map<String, Double>> vecteurs = new ArrayList<>();
    private final List<Map<String, Double>> vecteursTitres = new ArrayList<>();
    private final Map<String, Double> idf = new HashMap<>();

    @Autowired
    public RechercheFiches(BaseConnaissances base) {
        this(base.fiches());
    }

    RechercheFiches(List<FicheConnaissance> fiches) {
        this.fiches = fiches;
        List<Map<String, Integer>> frequences = new ArrayList<>();
        Map<String, Integer> documents = new HashMap<>(); // nombre de fiches qui contiennent chaque racine
        for (FicheConnaissance f : fiches) {
            // Le titre compte double : il résume le sujet de la fiche
            Map<String, Integer> tf = compter(mots(f.titre() + " " + f.titre() + " " + f.texte()));
            frequences.add(tf);
            tf.keySet().forEach(m -> documents.merge(m, 1, Integer::sum));
        }
        int n = fiches.size();
        documents.forEach((m, df) -> idf.put(m, Math.log((n + 1.0) / (df + 1.0)) + 1.0));
        frequences.forEach(tf -> vecteurs.add(vecteur(tf)));
        fiches.forEach(f -> vecteursTitres.add(vecteur(compter(mots(f.titre())))));
    }

    /** Les « nombre » fiches les plus proches de la question, parmi celles qui concernent ce rôle. */
    public List<FicheConnaissance> chercher(String question, Role role, int nombre) {
        Map<String, Double> q = vecteur(compter(mots(question)));
        if (q.isEmpty()) return List.of();
        record Resultat(FicheConnaissance fiche, double score) {
        }
        List<Resultat> resultats = new ArrayList<>();
        for (int i = 0; i < fiches.size(); i++) {
            if (!fiches.get(i).concerne(role)) continue;
            double score = cosinus(q, vecteurs.get(i)) + POIDS_TITRE * cosinus(q, vecteursTitres.get(i));
            if (score >= SCORE_MIN) resultats.add(new Resultat(fiches.get(i), score));
        }
        return resultats.stream()
                .sorted(Comparator.comparingDouble(Resultat::score).reversed())
                .limit(nombre)
                .map(Resultat::fiche)
                .toList();
    }

    /** Racines des mots utiles d'un texte. */
    static List<String> mots(String texte) {
        String simple = Normalizer.normalize(texte.toLowerCase(Locale.FRENCH), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        List<String> liste = new ArrayList<>();
        for (String mot : simple.split("[^a-z0-9]+")) {
            if (mot.length() < 2 || MOTS_VIDES.contains(mot)) continue;
            liste.add(racine(mot));
        }
        return liste;
    }

    /** Racine simple : sans le s ou le x du pluriel, puis les 6 premières lettres (candidature, candidats -> candid). */
    static String racine(String mot) {
        String m = mot;
        if (m.length() > 3 && (m.endsWith("s") || m.endsWith("x"))) m = m.substring(0, m.length() - 1);
        return m.length() > 6 ? m.substring(0, 6) : m;
    }

    private static Map<String, Integer> compter(List<String> mots) {
        Map<String, Integer> tf = new HashMap<>();
        mots.forEach(m -> tf.merge(m, 1, Integer::sum));
        return tf;
    }

    /** Poids TF-IDF normalisés (longueur 1). Les mots absents de la base sont ignorés. */
    private Map<String, Double> vecteur(Map<String, Integer> tf) {
        Map<String, Double> v = new HashMap<>();
        tf.forEach((m, n) -> {
            Double poids = idf.get(m);
            if (poids != null) v.put(m, (1 + Math.log(n)) * poids);
        });
        double norme = Math.sqrt(v.values().stream().mapToDouble(x -> x * x).sum());
        if (norme > 0) v.replaceAll((m, x) -> x / norme);
        return v;
    }

    private static double cosinus(Map<String, Double> a, Map<String, Double> b) {
        double somme = 0;
        for (var e : a.entrySet()) somme += e.getValue() * b.getOrDefault(e.getKey(), 0.0);
        return somme;
    }
}
