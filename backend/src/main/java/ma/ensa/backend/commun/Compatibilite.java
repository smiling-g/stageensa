package ma.ensa.backend.commun;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import ma.ensa.backend.referentiel.Competence;

/**
 * Valeur ajoutée (hors cahier des charges) : taux de compatibilité entre un étudiant et une offre.
 * Taux = part des compétences demandées par l'offre que l'étudiant possède, de 0 à 100.
 * Indicatif seulement : il ne bloque ni ne trie automatiquement aucune candidature.
 */
public final class Compatibilite {

    private Compatibilite() {
    }

    /** @return le taux arrondi, ou null si l'offre ne demande aucune compétence (rien à comparer). */
    public static Integer taux(Collection<Competence> etudiant, Collection<Competence> offre) {
        Set<Long> demandees = ids(offre);
        if (demandees.isEmpty()) {
            return null;
        }
        Set<Long> possedees = ids(etudiant);
        long communes = demandees.stream().filter(possedees::contains).count();
        return (int) Math.round(100.0 * communes / demandees.size());
    }

    private static Set<Long> ids(Collection<Competence> competences) {
        return competences == null ? Set.of()
                : competences.stream().map(Competence::getId).filter(Objects::nonNull).collect(Collectors.toSet());
    }
}
