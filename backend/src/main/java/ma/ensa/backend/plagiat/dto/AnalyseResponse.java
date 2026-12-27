package ma.ensa.backend.plagiat.dto;

import java.time.LocalDateTime;
import java.util.List;

import ma.ensa.backend.plagiat.AnalysePlagiat;
import ma.ensa.backend.plagiat.StatutAnalyse;

/**
 * Résultat anti-plagiat d'un rapport final, pour l'encadrant, le jury et le coordinateur.
 *
 * @param statut AUCUN_RAPPORT, ANALYSE ou TEXTE_INSUFFISANT
 * @param niveau FAIBLE, MOYEN ou ELEVE (ELEVE : taux au moins égal au seuil d'alerte des paramètres)
 */
public record AnalyseResponse(
        String statut,
        String message,
        Double taux,
        String niveau,
        int seuilAlerte,
        int nombreMots,
        int rapportsCompares,
        LocalDateTime dateAnalyse,
        List<Source> sources,
        List<Passage> passages) {

    public record Source(String etudiant, String filiere, String annee, String sujet, double taux, int mots) {
    }

    public record Passage(String extrait, int page, String etudiantSource, String anneeSource, int pageSource, int mots) {
    }

    public static AnalyseResponse aucunRapport(int seuil) {
        return new AnalyseResponse("AUCUN_RAPPORT", "Le rapport final n'est pas encore déposé.", null, null, seuil, 0, 0,
                null, List.of(), List.of());
    }

    public static AnalyseResponse de(AnalysePlagiat a, int seuil) {
        if (a.getStatut() == StatutAnalyse.TEXTE_INSUFFISANT) {
            return new AnalyseResponse("TEXTE_INSUFFISANT",
                    "Le texte du PDF ne peut pas être lu (document scanné, protégé par un mot de passe ou presque vide) : "
                            + "la comparaison est impossible. Demandez à l'étudiant un PDF exporté depuis son traitement de texte.",
                    null, null, seuil, a.getNombreMots(), 0, a.getDateAnalyse(), List.of(), List.of());
        }
        double t = a.getTaux();
        String niveau = t >= seuil ? "ELEVE" : t >= seuil / 2.0 ? "MOYEN" : "FAIBLE";
        String message = switch (niveau) {
            case "ELEVE" -> "Ressemblance élevée : lisez les passages ci-dessous avant la soutenance.";
            case "MOYEN" -> "Ressemblance modérée : quelques passages sont à vérifier.";
            default -> a.getRapportsCompares() == 0 ? "Aucun rapport final n'a été déposé avant celui-ci : rien à comparer pour l'instant."
                    : "Ressemblance faible : aucun passage important n'est repris d'un autre rapport.";
        };
        return new AnalyseResponse("ANALYSE", message, t, niveau, seuil, a.getNombreMots(), a.getRapportsCompares(),
                a.getDateAnalyse(),
                a.getSources().stream().map(s -> new Source(s.getEtudiantSource(), s.getFiliereSource(), s.getAnneeSource(),
                        s.getSujetSource(), s.getTauxSource(), s.getMotsCommuns())).toList(),
                a.getPassages().stream().map(p -> new Passage(p.getExtrait(), p.getPageRapport(), p.getEtudiantSource(),
                        p.getAnneeSource(), p.getPageSource(), p.getMotsPassage())).toList());
    }
}
