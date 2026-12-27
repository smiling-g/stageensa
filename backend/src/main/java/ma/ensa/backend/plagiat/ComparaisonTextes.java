package ma.ensa.backend.plagiat;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ajout hors cahier des charges : comparaison de deux textes pour l'anti-plagiat (algorithme fait par nous, sans IA).
 *
 * 1. Chaque texte est découpé en mots « normalisés » (minuscules, sans accents ni ponctuation).
 * 2. On prend toutes les séquences de 6 mots qui se suivent (méthode des « n-grammes ») et on calcule leur empreinte.
 * 3. Une séquence présente dans les deux textes marque ses 6 mots comme « communs ».
 * 4. Les mots communs proches sont regroupés en passages (3 mots différents tolérés à l'intérieur : un mot changé
 *    ne cache pas une copie). Un passage compte s'il a au moins 15 mots communs : les expressions courantes
 *    (« dans le cadre de ce projet de fin d'études ») ne suffisent pas.
 * 5. Les séquences présentes dans beaucoup de rapports (page de garde, remerciements types) peuvent être ignorées.
 * Le taux de ressemblance est la part des mots du rapport qui se trouvent dans ces passages.
 */
public final class ComparaisonTextes {

    public static final int MOTS_PAR_SEQUENCE = 6;
    public static final int ECART_TOLERE = 3;
    public static final int MOTS_MIN_PASSAGE = 15;

    private static final Pattern MOT = Pattern.compile("[\\p{L}\\p{N}]+");
    // Titre de la bibliographie seul sur sa ligne : citer les mêmes sources n'est pas du plagiat
    private static final Pattern BIBLIOGRAPHIE = Pattern.compile(
            "(?im)^\\s*(?:\\d+[.)]?\\s*)?(bibliographie|webographie|r[ée]f[ée]rences(?: bibliographiques)?|references)\\s*:?\\s*$");

    private ComparaisonTextes() {
    }

    /** Un mot du texte : sa forme normalisée, sa page, et sa place exacte dans le texte d'origine (pour les extraits). */
    public record Mot(String forme, int page, int debut, int fin) {
    }

    /** Texte découpé en mots, avec l'empreinte de chaque séquence de 6 mots. */
    public record Texte(String brut, List<Mot> mots, long[] empreintes) {

        /** @param brut texte extrait du PDF, pages séparées par le caractère « saut de page » (\f) */
        public static Texte de(String brut) {
            String texte = brut == null ? "" : brut;
            int fin = finAvantBibliographie(texte);
            List<Mot> mots = new ArrayList<>();
            Matcher m = MOT.matcher(texte);
            int page = 1;
            int position = 0;
            while (m.find() && m.start() < fin) {
                for (int i = position; i < m.start(); i++) if (texte.charAt(i) == '\f') page++;
                position = m.start();
                String forme = normaliser(m.group());
                if (!forme.isEmpty()) mots.add(new Mot(forme, page, m.start(), m.end()));
            }
            return new Texte(texte, mots, ComparaisonTextes.empreintes(mots));
        }

        public int nombreMots() {
            return mots.size();
        }

        /** Extrait lisible d'un passage (du mot « de » au mot « a », inclus), raccourci au milieu s'il est long. */
        public String extrait(int de, int a, int longueurMax) {
            String s = brut.substring(mots.get(de).debut(), mots.get(a).fin()).replaceAll("\\s+", " ").trim();
            if (s.length() <= longueurMax) return s;
            int moitie = (longueurMax - 7) / 2;
            int coupeDebut = s.lastIndexOf(' ', moitie);
            int coupeFin = s.indexOf(' ', s.length() - moitie);
            return s.substring(0, coupeDebut > 0 ? coupeDebut : moitie) + " […] "
                    + s.substring(coupeFin > 0 ? coupeFin + 1 : s.length() - moitie);
        }
    }

    /** Passage commun : du mot « debut » au mot « fin » du nouveau rapport, et où il commence dans le rapport comparé. */
    public record Passage(int debut, int fin, int motsCommuns, int motSource) {
    }

    /** Résultat de la comparaison d'un rapport avec un autre. */
    public record Resultat(List<Passage> passages, int motsCommuns, boolean[] communs) {

        /** Marque, dans « marques », les mots du nouveau rapport qui font partie d'un passage commun. */
        public void marquer(boolean[] marques) {
            for (Passage p : passages) {
                for (int i = p.debut(); i <= p.fin(); i++) if (communs[i]) marques[i] = true;
            }
        }
    }

    /** Compare le nouveau rapport à un autre rapport. */
    public static Resultat comparer(Texte nouveau, Texte source) {
        return comparer(nouveau, source, Set.of());
    }

    /** Même comparaison, sans tenir compte des séquences « ignorees » (formules communes à beaucoup de rapports). */
    public static Resultat comparer(Texte nouveau, Texte source, Set<Long> ignorees) {
        int n = nouveau.nombreMots();
        // Mots couverts par une séquence de 6 mots qui existe aussi dans l'autre rapport, et sa place là-bas
        boolean[] communs = new boolean[n];
        int[] origine = new int[n];
        Arrays.fill(origine, -1);
        Map<Long, Integer> index = index(source);
        long[] e = nouveau.empreintes();
        for (int i = 0; i < e.length; i++) {
            Integer j = index.get(e[i]);
            if (j != null && !ignorees.contains(e[i])) {
                Arrays.fill(communs, i, i + MOTS_PAR_SEQUENCE, true);
                origine[i] = j;
            }
        }
        List<Passage> passages = new ArrayList<>();
        int total = 0;
        int i = 0;
        while (i < n) {
            if (!communs[i]) {
                i++;
                continue;
            }
            int debut = i;
            int fin = i;
            int nb = 0;
            int ecart = 0;
            for (int k = i; k < n; k++) {
                if (communs[k]) {
                    nb++;
                    fin = k;
                    ecart = 0;
                } else if (++ecart > ECART_TOLERE) {
                    break;
                }
            }
            if (nb >= MOTS_MIN_PASSAGE) {
                passages.add(new Passage(debut, fin, nb, origine[debut]));
                total += nb;
            }
            i = fin + 1;
        }
        return new Resultat(passages, total, communs);
    }

    /**
     * Séquences du nouveau rapport que l'on retrouve dans au moins « minimum » autres rapports : des formules
     * communes (page de garde, remerciements types), pas de la copie d'un rapport précis.
     */
    public static Set<Long> formulesCommunes(Texte nouveau, List<Texte> autres, int minimum) {
        Set<Long> siennes = new HashSet<>();
        for (long e : nouveau.empreintes()) siennes.add(e);
        Map<Long, Integer> frequence = new HashMap<>();
        for (Texte autre : autres) {
            Set<Long> vues = new HashSet<>();
            for (long e : autre.empreintes()) {
                if (siennes.contains(e) && vues.add(e)) frequence.merge(e, 1, Integer::sum);
            }
        }
        Set<Long> communes = new HashSet<>();
        frequence.forEach((e, f) -> {
            if (f >= minimum) communes.add(e);
        });
        return communes;
    }

    private static Map<Long, Integer> index(Texte source) {
        long[] e = source.empreintes();
        Map<Long, Integer> index = new HashMap<>(e.length * 2);
        for (int j = 0; j < e.length; j++) index.putIfAbsent(e[j], j);
        return index;
    }

    /** « Développement », « DEVELOPPEMENT » et « développement » donnent la même forme : « developpement ». */
    static String normaliser(String mot) {
        String s = Normalizer.normalize(mot, Normalizer.Form.NFKD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replace("œ", "oe").replace("æ", "ae");
        return s.replaceAll("[^a-z0-9]", "");
    }

    // Empreinte (FNV-1a sur 64 bits) de chaque séquence de 6 mots
    private static long[] empreintes(List<Mot> mots) {
        int n = mots.size() - MOTS_PAR_SEQUENCE + 1;
        if (n <= 0) return new long[0];
        long[] e = new long[n];
        for (int i = 0; i < n; i++) {
            long h = 0xcbf29ce484222325L;
            for (int k = 0; k < MOTS_PAR_SEQUENCE; k++) {
                String f = mots.get(i + k).forme();
                for (int c = 0; c < f.length(); c++) {
                    h ^= f.charAt(c);
                    h *= 0x100000001b3L;
                }
                h ^= ' ';
                h *= 0x100000001b3L;
            }
            e[i] = h;
        }
        return e;
    }

    // La bibliographie n'est pas comparée, si son titre est dans le dernier tiers du rapport
    private static int finAvantBibliographie(String texte) {
        Matcher m = BIBLIOGRAPHIE.matcher(texte);
        int fin = texte.length();
        while (m.find()) {
            if (m.start() > texte.length() * 0.6) {
                fin = m.start();
                break;
            }
        }
        return fin;
    }
}
