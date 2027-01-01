package ma.ensa.backend.transversal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.ResourceNotFoundException;

/**
 * RG46 : lit les valeurs chiffrées des règles dans la table "parametre".
 * Au démarrage, ajoute les paramètres manquants avec leur valeur par défaut
 * (sans jamais écraser une valeur modifiée par le coordinateur).
 */
@Service
public class ParametreService implements ApplicationRunner {

    // Clés utilisées dans le code
    public static final String CANDIDATURES_MAX_ACTIVES = "candidature.max_actives";
    public static final String DELAI_CONFIRMATION_JOURS = "candidature.delai_confirmation_jours";
    public static final String ALERTE_CONVENTION_JOURS = "convention.alerte_jours";
    public static final String MAX_ETUDIANTS_ENCADRANT = "encadrement.max_etudiants";
    public static final String FREQUENCE_RAPPORT_JOURS = "suivi.frequence_rapport_jours";
    public static final String DELAI_RAPPORT_APRES_FIN_JOURS = "suivi.delai_apres_fin_jours";
    public static final String TAILLE_MAX_RAPPORT_MO = "soutenance.taille_max_rapport_mo";
    public static final String DUREE_SOUTENANCE_MINUTES = "soutenance.duree_minutes";
    public static final String PONDERATION_JURY = "note.ponderation_jury";
    public static final String PONDERATION_TUTEUR = "note.ponderation_tuteur";
    public static final String NOTE_ADMISSION = "note.admission";
    public static final String MENTION_ASSEZ_BIEN = "note.mention_assez_bien";
    public static final String MENTION_BIEN = "note.mention_bien";
    public static final String MENTION_TRES_BIEN = "note.mention_tres_bien";
    public static final String PLAGIAT_SEUIL_ALERTE = "plagiat.seuil_alerte";
    public static final String ASSISTANT_QUESTIONS_JOUR = "assistant.questions_par_jour";

    private static final Map<String, String[]> DEFAUTS = new LinkedHashMap<>();
    static {
        DEFAUTS.put("offre.duree_min.STAGE_INITIATION", new String[] {"1", "Durée minimale d'un stage d'initiation en mois (RG8)"});
        DEFAUTS.put("offre.duree_max.STAGE_INITIATION", new String[] {"2", "Durée maximale d'un stage d'initiation en mois (RG8)"});
        DEFAUTS.put("offre.duree_min.STAGE_ETE", new String[] {"2", "Durée minimale d'un stage d'été en mois (RG8)"});
        DEFAUTS.put("offre.duree_max.STAGE_ETE", new String[] {"3", "Durée maximale d'un stage d'été en mois (RG8)"});
        DEFAUTS.put("offre.duree_min.PFE", new String[] {"4", "Durée minimale d'un PFE en mois (RG8)"});
        DEFAUTS.put("offre.duree_max.PFE", new String[] {"6", "Durée maximale d'un PFE en mois (RG8)"});
        DEFAUTS.put(CANDIDATURES_MAX_ACTIVES, new String[] {"5", "Candidatures actives maximum par étudiant (RG17)"});
        DEFAUTS.put(DELAI_CONFIRMATION_JOURS, new String[] {"7", "Délai de confirmation d'une acceptation en jours (RG22)"});
        DEFAUTS.put(ALERTE_CONVENTION_JOURS, new String[] {"7", "Alerte si convention non signée N jours avant le début (RG28)"});
        DEFAUTS.put(MAX_ETUDIANTS_ENCADRANT, new String[] {"8", "Étudiants encadrés maximum par enseignant et par année (RG32)"});
        DEFAUTS.put(FREQUENCE_RAPPORT_JOURS, new String[] {"15", "Un rapport d'avancement au moins tous les N jours (RG33)"});
        DEFAUTS.put(DELAI_RAPPORT_APRES_FIN_JOURS, new String[] {"15", "Dépôt de rapport possible N jours après la fin (RG34)"});
        DEFAUTS.put(TAILLE_MAX_RAPPORT_MO, new String[] {"20", "Taille maximale du rapport final en Mo (RG38)"});
        DEFAUTS.put(DUREE_SOUTENANCE_MINUTES, new String[] {"45", "Durée d'un créneau de soutenance en minutes (RG40)"});
        DEFAUTS.put(PONDERATION_JURY, new String[] {"60", "Poids de la moyenne du jury dans la note d'un PFE, en % (RG41)"});
        DEFAUTS.put(PONDERATION_TUTEUR, new String[] {"40", "Poids de l'évaluation du tuteur dans la note d'un PFE, en % (RG41)"});
        DEFAUTS.put(NOTE_ADMISSION, new String[] {"10", "Note minimale pour être admis (RG42)"});
        DEFAUTS.put(MENTION_ASSEZ_BIEN, new String[] {"12", "Note minimale pour la mention assez bien (RG42)"});
        DEFAUTS.put(MENTION_BIEN, new String[] {"14", "Note minimale pour la mention bien (RG42)"});
        DEFAUTS.put(MENTION_TRES_BIEN, new String[] {"16", "Note minimale pour la mention très bien (RG42)"});
        // Ajout hors cahier des charges
        DEFAUTS.put(PLAGIAT_SEUIL_ALERTE, new String[] {"25", "Anti-plagiat : taux de ressemblance (en %) d'un rapport final à partir duquel l'encadrant et le coordinateur sont alertés"});
        DEFAUTS.put(ASSISTANT_QUESTIONS_JOUR, new String[] {"30", "Assistant Nis : nombre maximum de questions par utilisateur et par jour (limite le coût du service d'IA)"});
    }

    /** Ces délais peuvent valoir 0 ; les autres paramètres valent au moins 1. */
    private static final Set<String> ZERO_PERMIS = Set.of(ALERTE_CONVENTION_JOURS, DELAI_RAPPORT_APRES_FIN_JOURS);

    /** Paramètres qui doivent rester dans l'ordre croissant. */
    private static final List<List<String>> ORDRE_CROISSANT = List.of(
            List.of("offre.duree_min.STAGE_INITIATION", "offre.duree_max.STAGE_INITIATION"),
            List.of("offre.duree_min.STAGE_ETE", "offre.duree_max.STAGE_ETE"),
            List.of("offre.duree_min.PFE", "offre.duree_max.PFE"),
            List.of(NOTE_ADMISSION, MENTION_ASSEZ_BIEN, MENTION_BIEN, MENTION_TRES_BIEN));

    private final ParametreRepository parametreRepository;

    public ParametreService(ParametreRepository parametreRepository) {
        this.parametreRepository = parametreRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Une seule lecture : au réveil du serveur, une requête par paramètre coûterait plusieurs secondes
        Set<String> connus = parametreRepository.findAll().stream().map(Parametre::getCle).collect(java.util.stream.Collectors.toSet());
        DEFAUTS.forEach((cle, v) -> {
            if (!connus.contains(cle)) {
                parametreRepository.save(new Parametre(cle, v[0], v[1]));
            }
        });
    }

    @Transactional(readOnly = true)
    public int entier(String cle) {
        String valeur = parametreRepository.findById(cle).map(Parametre::getValeur)
                .orElseGet(() -> DEFAUTS.containsKey(cle) ? DEFAUTS.get(cle)[0] : null);
        if (valeur == null) {
            throw new ResourceNotFoundException("Paramètre inconnu : " + cle);
        }
        return Integer.parseInt(valeur.trim());
    }

    @Transactional(readOnly = true)
    public List<Parametre> lister() {
        return parametreRepository.findAll();
    }

    // Modification par le coordinateur (RG46)
    @Transactional
    public Parametre modifier(String cle, String valeur) {
        Parametre p = parametreRepository.findById(cle)
                .orElseThrow(() -> new ResourceNotFoundException("Paramètre inconnu : " + cle));
        int v;
        try {
            v = Integer.parseInt(valeur.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException("La valeur d'un paramètre doit être un nombre entier");
        }
        verifier(cle, v);
        p.setValeur(String.valueOf(v));
        // RG41 : les deux poids de la note finale font toujours 100 %, changer l'un ajuste l'autre
        if (cle.equals(PONDERATION_JURY)) ajuster(PONDERATION_TUTEUR, 100 - v);
        if (cle.equals(PONDERATION_TUTEUR)) ajuster(PONDERATION_JURY, 100 - v);
        return p;
    }

    private void ajuster(String cle, int v) {
        parametreRepository.findById(cle).ifPresent(p -> p.setValeur(String.valueOf(v)));
    }

    /** Une valeur absurde (délai négatif, note sur 30, minimum au-dessus du maximum…) bloquerait le site. */
    private void verifier(String cle, int v) {
        boolean poids = cle.equals(PONDERATION_JURY) || cle.equals(PONDERATION_TUTEUR);
        boolean note = cle.startsWith("note.") && !poids;
        int min = poids || note || ZERO_PERMIS.contains(cle) ? 0 : 1;
        int max = poids || cle.equals(PLAGIAT_SEUIL_ALERTE) ? 100 : note ? 20 : 365;
        if (v < min || v > max) {
            throw new BusinessException("Choisissez une valeur entre " + min + " et " + max);
        }
        for (List<String> ordre : ORDRE_CROISSANT) {
            int i = ordre.indexOf(cle);
            if (i > 0 && v < entier(ordre.get(i - 1))) {
                throw new BusinessException("Valeur trop basse : " + nom(ordre.get(i - 1)) + " vaut " + entier(ordre.get(i - 1)));
            }
            if (i >= 0 && i < ordre.size() - 1 && v > entier(ordre.get(i + 1))) {
                throw new BusinessException("Valeur trop haute : " + nom(ordre.get(i + 1)) + " vaut " + entier(ordre.get(i + 1)));
            }
        }
    }

    private static String nom(String cle) {
        return "« " + DEFAUTS.get(cle)[1] + " »";
    }
}
