package ma.ensa.backend.config;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

import ma.ensa.backend.commun.Dates;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.utilisateur.Etudiant;

/** CV, lettres et rapports d'avancement lisibles (une page) pour les comptes de démonstration. */
final class DocumentsDemo {

    private static final String[][] AVANCEMENT = {
            {"Prise en main du projet, lecture de la documentation et rencontres avec l'équipe.",
                    "Rédaction du cahier des besoins et validation avec le tuteur.",
                    "Commencer la conception et préparer l'environnement de travail."},
            {"Conception de la solution et choix des outils.",
                    "Première version présentée à l'équipe ; les remarques ont été prises en compte.",
                    "Terminer les fonctions principales et écrire les premiers tests."},
            {"Réalisation des fonctions principales et des tests.",
                    "Correction des défauts trouvés pendant la démonstration interne.",
                    "Améliorer les performances et commencer la rédaction du rapport final."}};

    private DocumentsDemo() {
    }

    static byte[] cv(Etudiant e) {
        String competences = e.getCompetences().stream().map(Competence::getNom).sorted().collect(Collectors.joining(", "));
        return pdf(e.getPrenom() + " " + e.getNom(), new String[][] {
                {"Coordonnées", e.getEmail()},
                {"Formation", "ENSA Khouribga, filière " + e.getFiliere().getNom() + ", " + e.getAnneeEtude() + "e année.",
                        "Baccalauréat scientifique."},
                {"Compétences", competences.isEmpty() ? "Travail en équipe, rédaction, outils bureautiques" : competences},
                {"Projets", "Projet de module réalisé en binôme : analyse du besoin, conception, réalisation et présentation orale."},
                {"Langues", "Arabe, français, anglais."}});
    }

    static byte[] lettre(Etudiant e, Offre o, LocalDate date) {
        return pdf("Lettre de motivation", new String[][] {
                {o.getEntreprise().getRaisonSociale() + ", " + o.getLieu(), "Le " + Dates.jour(date)},
                {"Objet : candidature à l'offre « " + o.getTitre() + " »", "Madame, Monsieur,",
                        "Étudiant·e en " + e.getAnneeEtude() + "e année à l'ENSA Khouribga, filière " + e.getFiliere().getNom()
                                + ", je souhaite rejoindre votre équipe pour ce stage de " + o.getDureeMois() + " mois.",
                        "Le sujet correspond à ma formation et à mon projet professionnel. J'aimerais mettre en pratique mes "
                                + "connaissances et progresser aux côtés de vos équipes.",
                        "Je reste à votre disposition pour un entretien.", e.getPrenom() + " " + e.getNom()}});
    }

    static byte[] avancement(Etudiant e, String sujet, int numero, LocalDate date) {
        String[] t = AVANCEMENT[Math.min(numero, AVANCEMENT.length) - 1];
        return pdf("Rapport d'avancement n° " + numero, new String[][] {
                {sujet, e.getPrenom() + " " + e.getNom() + ", le " + Dates.jour(date)},
                {"Travail réalisé", t[0]}, {"Résultats et difficultés", t[1]}, {"Prochaines étapes", t[2]}});
    }

    private static byte[] pdf(String titre, String[][] sections) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 60, 60, 60, 60);
        PdfWriter.getInstance(doc, sortie);
        doc.open();
        doc.add(new Paragraph(titre, new Font(Font.HELVETICA, 20, Font.BOLD)));
        for (String[] s : sections) {
            Paragraph t = new Paragraph(s[0], new Font(Font.HELVETICA, 13, Font.BOLD));
            t.setSpacingBefore(16);
            doc.add(t);
            for (String texte : List.of(s).subList(1, s.length)) {
                Paragraph p = new Paragraph(texte, new Font(Font.HELVETICA, 11));
                p.setLeading(16);
                p.setSpacingBefore(5);
                doc.add(p);
            }
        }
        doc.close();
        return sortie.toByteArray();
    }
}
