package ma.ensa.backend.assistant;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ajout hors cahier des charges (assistant Nis) : réponse de secours quand le modèle de langage ne répond pas
 * (pas de clé, limite gratuite atteinte, panne). Nis montre directement les lignes du dossier qui parlent du sujet
 * de la question, puis la règle la plus proche. Rien n'est envoyé à l'extérieur.
 */
final class ReponseSansIa {

    private static final int LIGNES_MAX = 6;

    private ReponseSansIa() {
    }

    static String rediger(String question, FicheConnaissance fiche, String texteFiche, String donnees, boolean tutoyer) {
        StringBuilder s = new StringBuilder();
        List<String> lignes = lignesUtiles(question, donnees);
        if (!lignes.isEmpty()) {
            s.append(tutoyer ? "Dans ton dossier :\n" : "Dans votre dossier :\n").append(String.join("\n", lignes));
        }
        if (fiche != null) {
            if (!s.isEmpty()) s.append("\n\n");
            s.append(fiche.titre()).append(" :\n").append(texteFiche);
        }
        if (s.isEmpty()) {
            return tutoyer
                    ? "Je n'ai pas trouvé de règle sur ce sujet. Essaie avec d'autres mots, ou contacte le coordinateur de ta filière."
                    : "Je n'ai pas trouvé de règle sur ce sujet. Essayez avec d'autres mots, ou contactez le coordinateur de la filière.";
        }
        return s.toString();
    }

    /** Lignes du dossier qui ont un mot en commun avec la question ; un titre de liste retenu garde ses éléments. */
    static List<String> lignesUtiles(String question, String donnees) {
        Set<String> cherches = new HashSet<>(RechercheFiches.mots(question));
        List<String> gardees = new ArrayList<>();
        boolean listeRetenue = false;
        for (String ligne : donnees.split("\\R")) {
            if (ligne.isBlank() || ligne.startsWith("Profil :")) continue;
            boolean element = ligne.startsWith("- ");
            boolean commun = RechercheFiches.mots(element ? ligne : ligne.split(" : ", 2)[0]).stream().anyMatch(cherches::contains);
            if (!element) listeRetenue = commun && ligne.endsWith(":");
            if (element ? listeRetenue : commun) gardees.add(ligne);
            if (gardees.size() == LIGNES_MAX) break;
        }
        return gardees;
    }
}
