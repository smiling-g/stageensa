package ma.ensa.backend.config;

import java.io.ByteArrayOutputStream;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

/**
 * Rapports finals de démonstration (profil local) pour montrer l'anti-plagiat :
 * un rapport original, et un second qui en recopie trois paragraphes (dont un légèrement modifié).
 */
final class RapportsDemo {

    private RapportsDemo() {
    }

    // ----- Paragraphes du rapport original (détection de fraude) -----
    static final String INTRO_1 = "Le secteur bancaire marocain connaît une croissance rapide des paiements électroniques. "
            + "Cette évolution s'accompagne d'une hausse des tentatives de fraude, qui coûtent chaque année des sommes importantes "
            + "aux banques et inquiètent leurs clients. Notre stage s'est déroulé au sein de l'équipe données d'un établissement "
            + "financier, avec pour mission de concevoir un outil capable de repérer automatiquement les transactions suspectes.";
    static final String INTRO_2 = "Ce rapport présente d'abord le contexte du projet et la problématique, puis la préparation "
            + "des données, les modèles étudiés, les résultats obtenus et enfin les perspectives. Il décrit aussi les choix "
            + "techniques que nous avons faits et les difficultés rencontrées pendant les cinq mois de stage.";
    static final String CONTEXTE_1 = "Avant le projet, la détection reposait sur des règles fixes écrites par les analystes : "
            + "un montant supérieur à un seuil, un pays inhabituel ou plusieurs paiements en quelques minutes déclenchaient une "
            + "alerte. Ces règles produisaient beaucoup de fausses alertes et laissaient passer les fraudes nouvelles, que "
            + "personne n'avait encore décrites.";
    static final String CONTEXTE_2 = "La problématique était donc la suivante : comment réduire le nombre de fausses alertes "
            + "tout en détectant davantage de fraudes réelles, sans ralentir la validation des paiements légitimes qui doit "
            + "rester inférieure à une seconde ?";
    static final String DONNEES_1 = "Nous avons travaillé sur douze mois d'historique, soit environ quatre millions de "
            + "transactions anonymisées. Chaque transaction comporte le montant, la date et l'heure, le commerçant, le canal de "
            + "paiement et un identifiant de carte chiffré. Les fraudes confirmées ne représentent que trois transactions sur "
            + "mille, ce qui rend les classes très déséquilibrées.";
    static final String DONNEES_2 = "La préparation des données a constitué une part importante du travail. Nous avons "
            + "supprimé les doublons, corrigé les montants négatifs liés aux remboursements et créé de nouvelles variables : "
            + "la distance entre deux achats successifs, le nombre de paiements sur les dernières vingt-quatre heures, l'écart "
            + "entre le montant et la moyenne habituelle du client, ainsi que l'heure locale du paiement. Pour traiter le "
            + "déséquilibre des classes, nous avons combiné un sous-échantillonnage des transactions normales et une "
            + "pondération plus forte des fraudes pendant l'apprentissage.";
    static final String MODELE_1 = "Trois familles de modèles ont été comparées : une régression logistique servant de "
            + "référence, une forêt aléatoire et un modèle de gradient boosting. Chaque modèle a été entraîné sur les dix "
            + "premiers mois et évalué sur les deux derniers, afin de reproduire les conditions réelles où le modèle doit "
            + "reconnaître des fraudes futures. Les hyperparamètres ont été choisis par validation croisée temporelle, en "
            + "maximisant l'aire sous la courbe précision-rappel plutôt que l'exactitude, qui est trompeuse lorsque les "
            + "fraudes sont aussi rares.";
    static final String MODELE_2 = "Le modèle de gradient boosting a donné les meilleurs résultats. Pour expliquer ses "
            + "décisions aux analystes, nous avons calculé l'importance de chaque variable avec la méthode SHAP : la distance "
            + "entre deux achats, le nombre de paiements récents et l'écart au montant habituel sont les trois indices les plus "
            + "déterminants. Cette explication accompagne chaque alerte, ce qui aide l'analyste à prendre sa décision rapidement.";
    static final String RESULTATS_1 = "Sur la période de test, le rappel atteint quatre-vingt-onze pour cent pour une "
            + "précision de soixante-huit pour cent, contre quarante-deux pour cent de précision avec les anciennes règles. "
            + "Le nombre de fausses alertes est ainsi divisé par deux, et le temps de réponse moyen reste de quarante "
            + "millisecondes par transaction.";
    static final String RESULTATS_2 = "Le modèle a été intégré sous la forme d'un service web appelé à chaque paiement. "
            + "Un tableau de bord permet aux analystes de consulter les alertes, de confirmer ou d'infirmer une fraude, et ces "
            + "retours servent à réentraîner le modèle chaque mois.";
    static final String CONCLUSION_1 = "Ce stage nous a permis de mener un projet complet d'apprentissage automatique, de "
            + "la compréhension du besoin jusqu'à la mise en production. Les perspectives sont nombreuses : intégrer des "
            + "données sur les appareils utilisés, détecter les réseaux de fraudeurs grâce aux graphes, et surveiller la "
            + "dérive du modèle dans le temps.";

    // ----- Paragraphes propres au second rapport (plateforme de paiement) -----
    static final String H_INTRO_1 = "Les commerçants en ligne attendent des solutions de paiement simples, rapides et sûres. "
            + "Notre projet de fin d'études, réalisé dans une jeune entreprise de services de paiement, consistait à moderniser "
            + "sa plateforme d'encaissement et à y ajouter un module de contrôle des paiements à risque.";
    static final String H_INTRO_2 = "Nous présentons successivement l'architecture de la plateforme, le module de détection, "
            + "le déploiement dans le nuage et le bilan du projet. Chaque partie détaille les technologies retenues et les "
            + "raisons de ces choix.";
    static final String H_ARCHI_1 = "La plateforme a été réécrite sous la forme de services indépendants : un service "
            + "d'encaissement, un service de remboursement, un service de notification et un service de reporting. Ils "
            + "communiquent par messages, ce qui permet de faire évoluer chaque partie sans arrêter les autres et d'absorber "
            + "les pics d'activité des périodes de soldes.";
    static final String H_ARCHI_2 = "Une passerelle d'entrée vérifie l'identité des commerçants grâce à des jetons signés et "
            + "limite le nombre d'appels par minute. Toutes les données sensibles sont chiffrées, et les numéros de carte ne "
            + "sont jamais stockés en clair, conformément aux exigences de sécurité du secteur.";
    static final String H_MODELE_2 = "Le modèle de gradient boosting a obtenu les meilleurs résultats. Pour expliquer ses "
            + "décisions aux équipes, nous avons calculé l'importance de chaque variable avec la méthode SHAP : la distance "
            + "entre deux achats, le nombre de paiements récents et l'écart au montant habituel sont les trois critères les plus "
            + "déterminants. Cette explication accompagne chaque alerte, ce qui aide l'équipe à prendre sa décision rapidement.";
    static final String H_DEPLOIEMENT_1 = "Les services sont empaquetés dans des conteneurs et déployés sur un cluster "
            + "Kubernetes. Une chaîne d'intégration continue exécute les tests à chaque modification, construit les images et "
            + "les publie automatiquement dans l'environnement de recette, puis en production après validation.";
    static final String H_DEPLOIEMENT_2 = "La supervision repose sur des métriques collectées en continu et des tableaux de "
            + "bord partagés avec l'équipe d'exploitation. Des alertes préviennent l'équipe dès que le temps de réponse dépasse "
            + "deux cents millisecondes ou que le taux d'erreur augmente.";
    static final String H_CONCLUSION_1 = "Au terme du projet, la plateforme traite deux fois plus de paiements qu'avant, avec "
            + "une disponibilité de quatre-vingt-dix-neuf virgule neuf pour cent. Ce stage nous a appris à travailler en "
            + "équipe agile et à concevoir des systèmes fiables à grande échelle.";

    static final String BIBLIO = "Breiman L., Random Forests, Machine Learning, 2001. Chen T., Guestrin C., XGBoost: A "
            + "Scalable Tree Boosting System, 2016. Lundberg S., Lee S., A Unified Approach to Interpreting Model Predictions, "
            + "2017. Dal Pozzolo A., Calibrating Probability with Undersampling for Unbalanced Classification, 2015.";

    /** Rapport original : détection de fraude bancaire. */
    static byte[] original(String etudiant, String filiere, String annee) {
        return pdf("Détection de fraude bancaire par apprentissage automatique", etudiant, filiere, annee, BIBLIO, new String[][] {
                {"1. Introduction générale", INTRO_1, INTRO_2},
                {"2. Contexte et problématique", CONTEXTE_1, CONTEXTE_2},
                {"3. Données et préparation", DONNEES_1, DONNEES_2},
                {"4. Modélisation", MODELE_1, MODELE_2},
                {"5. Résultats et intégration", RESULTATS_1, RESULTATS_2},
                {"6. Conclusion et perspectives", CONCLUSION_1}});
    }

    /** Second rapport : il recopie la préparation des données et la modélisation du rapport original. */
    static byte[] copiePartielle(String etudiant, String filiere, String annee) {
        return pdf("Modernisation d'une plateforme de paiement en ligne", etudiant, filiere, annee, BIBLIO, new String[][] {
                {"1. Introduction", H_INTRO_1, H_INTRO_2},
                {"2. Architecture de la plateforme", H_ARCHI_1, H_ARCHI_2},
                {"3. Module de détection des paiements à risque", DONNEES_2, MODELE_1, H_MODELE_2},
                {"4. Déploiement et supervision", H_DEPLOIEMENT_1, H_DEPLOIEMENT_2},
                {"5. Conclusion", H_CONCLUSION_1}});
    }

    static byte[] pdf(String titre, String etudiant, String filiere, String annee, String biblio, String[][] sections) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 70, 70, 70, 70);
        PdfWriter.getInstance(doc, sortie);
        doc.open();
        Font grand = new Font(Font.HELVETICA, 20, Font.BOLD);
        Font moyen = new Font(Font.HELVETICA, 13, Font.NORMAL);
        Font section = new Font(Font.HELVETICA, 14, Font.BOLD);
        Font normal = new Font(Font.TIMES_ROMAN, 12, Font.NORMAL);
        for (String ligne : new String[] {"PROJET DE FIN D'ÉTUDES", "", titre, "", etudiant, "Filière " + filiere,
                "Année universitaire " + annee}) {
            Paragraph p = new Paragraph(ligne, ligne.equals(titre) ? grand : moyen);
            p.setAlignment(Element.ALIGN_CENTER);
            p.setSpacingAfter(14);
            doc.add(p);
        }
        int n = 0;
        for (String[] s : sections) {
            if (n++ % 2 == 0) doc.newPage(); // deux sections par page
            Paragraph t = new Paragraph(s[0], section);
            t.setSpacingBefore(10);
            t.setSpacingAfter(8);
            doc.add(t);
            for (int i = 1; i < s.length; i++) {
                Paragraph p = new Paragraph(s[i], normal);
                p.setAlignment(Element.ALIGN_JUSTIFIED);
                p.setLeading(17);
                p.setSpacingAfter(8);
                doc.add(p);
            }
        }
        doc.newPage();
        doc.add(new Paragraph("Bibliographie", section));
        doc.add(new Paragraph(biblio, normal));
        doc.close();
        return sortie.toByteArray();
    }
}
