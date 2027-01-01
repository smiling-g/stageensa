package ma.ensa.backend.config;

import java.util.Map;

/**
 * Rapports finals de l'année 2025-2026 (démonstration) : un texte original par étudiant, pour que l'anti-plagiat
 * ait de vrais rapports plus anciens à comparer, sans rien changer au résultat des rapports de l'année en cours.
 */
final class RapportsAnneeCloturee {

    private record Texte(String titre, String biblio, String contexte, String realisation, String bilan) {
    }

    /** Clé : nom de famille de l'étudiant fictif. */
    private static final Map<String, Texte> TEXTES = Map.of(
            "Benslimane", new Texte("Portail de suivi des commandes : espace client",
                    "Walls C., Spring in Action, Manning. Documentation officielle de React.",
                    "Les clients d'Atlas Digital téléphonaient chaque matin pour savoir où en était leur livraison. Le standard "
                            + "passait ainsi près de trois heures par jour à recopier des réponses depuis un tableur partagé. "
                            + "L'entreprise souhaitait offrir un espace personnel où chacun retrouve ses achats et leur avancement.",
                    "J'ai dessiné les maquettes avec deux clients pilotes avant d'écrire la première ligne de code. L'interface "
                            + "affiche une frise à quatre étapes, de la préparation jusqu'à la remise du colis. Le serveur expose des "
                            + "ressources protégées et n'envoie que les commandes du compte connecté. Quarante tests automatiques "
                            + "contrôlent les calculs de dates et les droits d'accès.",
                    "Un mois après l'ouverture, les appels ont baissé de moitié. J'ai appris à écouter les utilisateurs et à livrer "
                            + "de petites versions. Une application mobile prolongerait naturellement ce travail."),
            "Mouline", new Texte("Portail de suivi des commandes : préparation en entrepôt",
                    "Fowler M., Patterns of Enterprise Application Architecture. Manuel PostgreSQL.",
                    "Dans l'entrepôt, les préparateurs travaillaient avec des bons imprimés. Une feuille égarée suffisait à bloquer un "
                            + "envoi, et personne ne connaissait le stock réel avant l'inventaire du vendredi. Ma mission concernait ce "
                            + "côté invisible du portail.",
                    "Chaque rayon dispose désormais d'un code à lire avec une douchette. La lecture déduit l'article du stock et fait "
                            + "passer la commande à l'état suivant. J'ai traité le cas délicat où deux personnes saisissent le dernier "
                            + "exemplaire au même instant grâce à un verrou optimiste. Les données historiques ont été reprises par un "
                            + "programme de migration rejouable.",
                    "Les erreurs de préparation sont passées de six à deux pour cent. Le principal regret reste l'impression des "
                            + "étiquettes, encore manuelle faute de temps. L'équipe interne a repris le code après deux séances de formation."),
            "Tounsi", new Texte("Prévision des ventes hebdomadaires d'une enseigne de distribution",
                    "Hyndman R., Athanasopoulos G., Forecasting: Principles and Practice.",
                    "Une enseigne cliente de Maghreb Data Solutions commandait ses produits frais à l'intuition. Certaines semaines, les "
                            + "rayons étaient vides dès le samedi ; d'autres, un dixième de la marchandise partait à la benne.",
                    "Trois ans de tickets de caisse ont été regroupés par magasin et par famille d'articles. J'ai ajouté le calendrier du "
                            + "ramadan, les vacances scolaires et la météo, qui expliquent une grande partie des variations. Une méthode de "
                            + "lissage exponentiel sert de point de départ ; un ensemble d'arbres la dépasse nettement pour les fruits et "
                            + "légumes, mais pas pour l'épicerie.",
                    "L'erreur moyenne tombe de vingt-deux à treize pour cent. Les responsables de magasin gardent la main et peuvent "
                            + "corriger chaque proposition. Il faudrait maintenant étudier l'effet des promotions concurrentes."),
            "Lazrak", new Texte("Prévision des ventes : mise à disposition des résultats aux magasins",
                    "Kleppmann M., Designing Data-Intensive Applications, O'Reilly.",
                    "Un calcul statistique n'aide personne s'il reste dans le carnet d'un analyste. Les directeurs de magasin recevaient un "
                            + "classeur de huit onglets, souvent ouvert trop tard. Je devais leur remettre une information lisible avant "
                            + "sept heures.",
                    "Une chaîne de traitement récupère les ventes pendant la nuit, lance les prédictions puis range les sorties dans un "
                            + "entrepôt en étoile. Le site web présente, pour chaque rayon, la quantité conseillée et un intervalle de "
                            + "confiance en couleur. Lorsqu'une étape échoue, un message part vers l'astreinte et la dernière valeur connue "
                            + "est conservée.",
                    "Douze magasins utilisent l'outil quotidiennement. La partie la plus formatrice a été l'exploitation : surveiller, "
                            + "journaliser, reprendre après incident. Le passage à l'ensemble du réseau est prévu pour l'automne."),
            "Bennani", new Texte("Tableau de bord de production d'un site minier",
                    "Few S., Information Dashboard Design, Analytics Press.",
                    "À Khouribga, les chefs de poste notaient les tonnages sur un registre papier recopié le lendemain. La direction "
                            + "découvrait donc un arrêt de machine avec vingt-quatre heures de retard. Le service production voulait des "
                            + "chiffres du jour, compréhensibles d'un coup d'œil.",
                    "Après une semaine passée sur le terrain, j'ai retenu cinq indicateurs seulement, dont la disponibilité des engins et "
                            + "le tonnage extrait par équipe. Les mesures arrivent des automates toutes les dix minutes. Un écran mural les "
                            + "montre dans la salle de contrôle, et une alerte sonore signale tout arrêt supérieur à un quart d'heure.",
                    "La réunion du matin dure maintenant quinze minutes au lieu de quarante. Ce projet m'a montré qu'un bon tableau de bord "
                            + "se construit surtout en retirant des informations."),
            "Serghini", new Texte("Supervision d'un réseau d'entreprise multisite",
                    "Tanenbaum A., Computer Networks, Pearson. Recommandation RFC 3411 sur SNMP.",
                    "TelcoNet administre les liaisons de quarante agences réparties dans le royaume. Les pannes étaient signalées par les "
                            + "usagers eux-mêmes, parfois longtemps après leur apparition. Aucun historique ne permettait de discuter avec les "
                            + "opérateurs.",
                    "J'ai comparé trois outils libres puis déployé celui qui découvre seul les équipements. Des sondes interrogent routeurs et "
                            + "commutateurs, tandis qu'un collecteur reçoit leurs journaux. Les seuils sont adaptés à chaque lien : une "
                            + "latence normale par satellite serait anormale sur la fibre. Les accès passent par un réseau d'administration "
                            + "séparé et chiffré.",
                    "Le délai de détection descend de deux heures à trois minutes. Reste à automatiser l'ouverture des tickets d'incident et à "
                            + "étendre la surveillance aux points d'accès sans fil."),
            "Lamine", new Texte("Réduction des temps d'arrêt d'une ligne de conditionnement",
                    "Womack J., Jones D., Lean Thinking. Nakajima S., Introduction to TPM.",
                    "La ligne de conditionnement de Jorf Industries s'arrêtait en moyenne onze fois par équipe. Chaque interruption semblait "
                            + "courte, mais leur somme représentait presque un quart du temps disponible.",
                    "Un relevé de trois semaines, chronomètre en main, a permis de classer les causes dans un diagramme de Pareto. Le "
                            + "changement de format arrivait en tête. Avec les opérateurs, nous avons séparé les réglages faisables en marche "
                            + "de ceux qui exigent l'arrêt, puis remplacé des vis par des fixations rapides. Un plan de maintenance de premier "
                            + "niveau complète ces actions.",
                    "Le changement de format passe de cinquante-deux à dix-neuf minutes et le rendement global gagne neuf points. La réussite "
                            + "tient d'abord à la participation des équipes de nuit, longtemps oubliées dans les projets précédents."),
            "Jabri", new Texte("Suivi des performances d'une centrale solaire photovoltaïque",
                    "Duffie J., Beckman W., Solar Engineering of Thermal Processes. Norme IEC 61724.",
                    "Près d'Ouarzazate, la poussière réduit peu à peu la production des panneaux. Sahara Énergie lavait ses modules à date "
                            + "fixe, sans savoir si le gain compensait l'eau consommée.",
                    "J'ai rapproché l'ensoleillement mesuré, la température des cellules et l'énergie livrée par les onduleurs. Le ratio de "
                            + "performance obtenu révèle l'encrassement, rangée après rangée. Un programme écrit en Python estime ensuite la "
                            + "recette perdue et conseille le nettoyage seulement lorsqu'il devient rentable.",
                    "Sur quatre mois, deux lavages sur cinq ont été évités, soit plusieurs centaines de mètres cubes d'eau. Le modèle devra "
                            + "être vérifié pendant la saison des vents de sable, plus sévère que celle de l'étude."),
            "Hamdaoui", new Texte("Protection et raccordement électrique d'une centrale solaire",
                    "Guide de l'installation électrique, Schneider Electric. Norme NF C 15-712.",
                    "L'extension de la centrale ajoutait deux mégawatts derrière un poste de transformation prévu pour une puissance "
                            + "inférieure. Des disjoncteurs déclenchaient sans raison apparente au lever du soleil.",
                    "Les campagnes de mesure ont montré un courant d'appel important au démarrage simultané des onduleurs. J'ai recalculé les "
                            + "courts-circuits, revu la sélectivité des protections et proposé un démarrage échelonné. Les schémas "
                            + "unifilaires ont été entièrement redessinés, puis validés par le bureau de contrôle.",
                    "Aucun déclenchement intempestif n'a été relevé durant les six dernières semaines. Cette mission m'a familiarisé avec les "
                            + "normes, les consignations et la rigueur qu'impose le travail sous tension élevée."),
            "Bakkali", new Texte("Organisation du service client d'un cabinet de conseil",
                    "Référentiel ITIL 4, Axelos. Kaplan R., Norton D., The Balanced Scorecard.",
                    "Rabat Conseil recevait les demandes de ses clients par courriel, par téléphone et parfois par simple conversation. "
                            + "Certaines restaient sans réponse, et le cabinet ignorait leur nombre.",
                    "J'ai décrit le parcours d'une réclamation lors d'entretiens avec sept consultants. Une grille de priorités et un guichet "
                            + "unique ont ensuite été proposés. Un prototype sous tableur regroupe les demandes et calcule le délai moyen de "
                            + "traitement, mais son adoption est restée partielle.",
                    "La démarche a clarifié les responsabilités sans atteindre tous les objectifs fixés au départ. Avec le recul, il aurait "
                            + "fallu associer la direction plus tôt et réduire le périmètre du projet."));

    private RapportsAnneeCloturee() {
    }

    static byte[] pdf(String nom, String nomComplet, String filiere, String annee) {
        Texte t = TEXTES.get(nom);
        return RapportsDemo.pdf(t.titre(), nomComplet, filiere, annee, t.biblio(), new String[][] {
                {"1. Contexte de la mission", t.contexte()}, {"2. Travail réalisé", t.realisation()}, {"3. Bilan", t.bilan()}});
    }
}
