package ma.ensa.backend.plagiat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;

import org.junit.jupiter.api.Test;

import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

import ma.ensa.backend.plagiat.ComparaisonTextes.Resultat;
import ma.ensa.backend.plagiat.ComparaisonTextes.Texte;

/** L'anti-plagiat retrouve les passages copiés, même légèrement modifiés, sans signaler les expressions courantes. */
class ComparaisonTextesTest {

    static final String FRAUDE = "La détection de fraude bancaire repose sur l'analyse des transactions en temps réel. "
            + "Nous avons construit un modèle de forêt aléatoire entraîné sur douze mois d'historique, puis comparé ses "
            + "performances à celles d'un réseau de neurones récurrent. Les variables les plus utiles sont le montant, "
            + "l'heure de la transaction, la distance avec le dernier achat et la fréquence des paiements sur la semaine. "
            + "Le rappel obtenu atteint quatre-vingt-onze pour cent, ce qui permet de bloquer la plupart des paiements "
            + "frauduleux avant leur validation par la banque.";
    static final String MICROSERVICES = "L'application a été découpée en microservices indépendants, chacun disposant de sa "
            + "propre base de données. Une passerelle centralise l'authentification par jetons et répartit les requêtes. "
            + "Les services communiquent par messages asynchrones grâce à une file de messages, ce qui évite qu'une panne "
            + "d'un service bloque toute la chaîne de traitement des commandes clients.";
    static final String LOGISTIQUE = "Le projet vise à optimiser les tournées de livraison d'un transporteur régional. "
            + "Nous avons modélisé le problème comme un problème de tournées de véhicules avec fenêtres de temps, résolu "
            + "par une métaheuristique de recherche tabou. Les essais sur trois entrepôts montrent une baisse de douze pour "
            + "cent des kilomètres parcourus, tout en respectant les horaires imposés par les clients professionnels.";
    static final String AGRICULTURE = "Des capteurs d'humidité installés dans les parcelles envoient leurs mesures toutes "
            + "les dix minutes vers une plateforme en ligne. Un tableau de bord indique à l'agriculteur le meilleur moment "
            + "pour irriguer, en tenant compte des prévisions météorologiques et du type de culture. Les premiers résultats "
            + "montrent une économie d'eau de près d'un quart sur la saison d'été.";

    @Test
    void unRapportIdentiqueRessembleACentPourCent() {
        Texte a = Texte.de(FRAUDE + " " + MICROSERVICES);
        Resultat r = ComparaisonTextes.comparer(a, Texte.de(FRAUDE + " " + MICROSERVICES));
        assertEquals(a.nombreMots(), r.motsCommuns());
        assertEquals(1, r.passages().size());
    }

    @Test
    void unParagrapheCopieEstRetrouve() {
        Texte nouveau = Texte.de(LOGISTIQUE + " " + FRAUDE + " " + AGRICULTURE);
        Texte ancien = Texte.de(MICROSERVICES + " " + FRAUDE);
        Resultat r = ComparaisonTextes.comparer(nouveau, ancien);
        assertEquals(1, r.passages().size());
        int motsFraude = Texte.de(FRAUDE).nombreMots();
        assertEquals(motsFraude, r.motsCommuns());
        String extrait = nouveau.extrait(r.passages().get(0).debut(), r.passages().get(0).fin(), 10_000);
        assertTrue(extrait.startsWith("La détection de fraude"), extrait);
        assertTrue(extrait.endsWith("validation par la banque"), extrait);
    }

    @Test
    void unCopierCollerLegerementModifieResteDetecte() {
        // Quelques mots changés, accents et majuscules différents : la copie reste visible
        String modifie = FRAUDE.replace("construit", "conçu").replace("douze mois", "une année")
                .replace("Les variables", "LES VARIABLES").replace("détection", "detection");
        Resultat r = ComparaisonTextes.comparer(Texte.de(modifie), Texte.de(FRAUDE));
        assertEquals(1, r.passages().size(), "un seul passage malgré les mots changés");
        assertTrue(r.motsCommuns() > Texte.de(FRAUDE).nombreMots() * 0.75, "mots communs : " + r.motsCommuns());
    }

    @Test
    void lesExpressionsCourantesNeSontPasDuPlagiat() {
        Texte a = Texte.de("Dans le cadre de ce projet de fin d'études, " + LOGISTIQUE + " Nous tenons à remercier notre encadrant.");
        Texte b = Texte.de("Dans le cadre de ce projet de fin d'études, " + AGRICULTURE + " Nous tenons à remercier notre encadrant.");
        assertEquals(0, ComparaisonTextes.comparer(a, b).motsCommuns());
    }

    @Test
    void lesFormulesDeTousLesRapportsSontIgnorees() {
        String garde = "Rapport de projet de fin d'études présenté en vue de l'obtention du diplôme d'ingénieur d'État "
                + "à l'École Nationale des Sciences Appliquées de Khouribga. ";
        Texte nouveau = Texte.de(garde + LOGISTIQUE);
        java.util.List<Texte> autres = java.util.List.of(Texte.de(garde + FRAUDE), Texte.de(garde + AGRICULTURE),
                Texte.de(garde + MICROSERVICES));
        var formules = ComparaisonTextes.formulesCommunes(nouveau, autres, 3);
        assertTrue(ComparaisonTextes.comparer(nouveau, autres.get(0)).motsCommuns() > 15, "sans filtre, la page de garde ressort");
        assertEquals(0, ComparaisonTextes.comparer(nouveau, autres.get(0), formules).motsCommuns());
    }

    @Test
    void laBibliographieNestPasComparee() {
        String biblio = "\nBibliographie\nBreiman L. Random forests. Machine Learning, 2001. "
                + "Goodfellow I., Bengio Y., Courville A. Deep Learning. MIT Press, 2016. Hastie T., Tibshirani R. "
                + "The Elements of Statistical Learning. Springer, 2009.";
        Texte a = Texte.de(LOGISTIQUE + " " + MICROSERVICES + " " + FRAUDE + biblio);
        Texte b = Texte.de(AGRICULTURE + biblio);
        assertEquals(0, ComparaisonTextes.comparer(a, b).motsCommuns());
    }

    @Test
    void lesPagesSontRetrouvees() {
        Texte a = Texte.de(LOGISTIQUE + "\n\f\n" + AGRICULTURE + "\n\f\n" + FRAUDE);
        Resultat r = ComparaisonTextes.comparer(a, Texte.de(MICROSERVICES + "\n\f\n" + FRAUDE));
        assertEquals(3, a.mots().get(r.passages().get(0).debut()).page());
        assertEquals(2, Texte.de(MICROSERVICES + "\n\f\n" + FRAUDE).mots().get(r.passages().get(0).motSource()).page());
    }

    @Test
    void leTexteDunVraiPdfEstLuPageParPage() throws Exception {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = new Document();
        PdfWriter.getInstance(doc, sortie);
        doc.open();
        doc.add(new Paragraph(LOGISTIQUE));
        doc.newPage();
        doc.add(new Paragraph(FRAUDE));
        doc.close();
        String texte = ExtractionPdf.texte(sortie.toByteArray());
        assertNotNull(texte);
        Texte t = Texte.de(texte);
        Resultat r = ComparaisonTextes.comparer(t, Texte.de(FRAUDE));
        assertEquals(Texte.de(FRAUDE).nombreMots(), r.motsCommuns());
        assertEquals(2, t.mots().get(r.passages().get(0).debut()).page());
    }

    @Test
    void unFichierQuiNestPasUnPdfDonneNull() {
        assertEquals(null, ExtractionPdf.texte("pas un pdf".getBytes()));
        assertEquals(25.0, PlagiatService.pourcentage(1, 4));
    }
}
