package ma.ensa.backend.soutenance;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import ma.ensa.backend.suivi.EvaluationTuteur;

/** F6.5, RG43 : génère le procès-verbal de soutenance (OpenPDF). */
@Service
public class ProcesVerbalPdfService {

    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final Color ROUGE = new Color(0xB9, 0x1F, 0x1F);
    private static final Color FOND = new Color(0xF5, 0xEB, 0xEB);
    private static final Font TITRE = new Font(Font.HELVETICA, 16, Font.BOLD, ROUGE);
    private static final Font SECTION = new Font(Font.HELVETICA, 12, Font.BOLD, ROUGE);
    private static final Font NORMAL = new Font(Font.HELVETICA, 10);
    private static final Font GRAS = new Font(Font.HELVETICA, 10, Font.BOLD);

    public byte[] generer(Soutenance s, Double moyenneJury, EvaluationTuteur evaluation) {
        var c = s.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(doc, sortie);
        doc.open();

        Paragraph entete = new Paragraph("Université Sultan Moulay Slimane\nÉcole Nationale des Sciences Appliquées de Khouribga", GRAS);
        entete.setAlignment(Element.ALIGN_CENTER);
        doc.add(entete);
        Paragraph titre = new Paragraph("\nPROCÈS-VERBAL DE SOUTENANCE\nProjet de fin d'études", TITRE);
        titre.setAlignment(Element.ALIGN_CENTER);
        doc.add(titre);
        Paragraph annee = new Paragraph("Année universitaire " + c.getAnneeUniversitaire().getLibelle()
                + "  —  Convention N° " + c.getNumero() + "\n\n", GRAS);
        annee.setAlignment(Element.ALIGN_CENTER);
        doc.add(annee);

        doc.add(new Paragraph("Le candidat", SECTION));
        PdfPTable infos = new PdfPTable(new float[] {1.3f, 3.7f});
        infos.setWidthPercentage(100);
        infos.setSpacingBefore(4);
        infos.setSpacingAfter(10);
        ligne(infos, "Étudiant(e)", etudiant.getNomComplet() + " (n° " + etudiant.getNumeroEtudiant() + ")");
        ligne(infos, "Filière", etudiant.getFiliere().getNom());
        ligne(infos, "Sujet", c.getSujet());
        ligne(infos, "Entreprise", c.getCandidature().getOffre().getEntreprise().getRaisonSociale());
        ligne(infos, "Soutenance", s.getDateHeure().format(DATE_HEURE) + ", " + s.getSalle().getNom());
        doc.add(infos);

        doc.add(new Paragraph("Le jury", SECTION));
        PdfPTable jury = new PdfPTable(new float[] {2.5f, 1.5f, 1f});
        jury.setWidthPercentage(100);
        jury.setSpacingBefore(4);
        jury.setSpacingAfter(10);
        for (String h : new String[] {"Membre", "Rôle", "Note /20"}) entete(jury, h);
        for (MembreJury m : s.getJury().getMembres()) {
            jury.addCell(new Phrase(m.getEnseignant().getNomComplet(), NORMAL));
            jury.addCell(new Phrase(libelle(m.getRole()), NORMAL));
            jury.addCell(new Phrase(note(m.getNote()), NORMAL));
        }
        doc.add(jury);

        doc.add(new Paragraph("Résultat", SECTION));
        PdfPTable res = new PdfPTable(new float[] {1.3f, 3.7f});
        res.setWidthPercentage(100);
        res.setSpacingBefore(4);
        res.setSpacingAfter(10);
        ligne(res, "Moyenne du jury", note(moyenneJury) + " / 20");
        ligne(res, "Évaluation du tuteur", note(evaluation.calculerMoyenne()) + " / 20");
        ligne(res, "Note finale", note(c.getNoteFinale()) + " / 20");
        ligne(res, "Décision", Boolean.TRUE.equals(c.getAdmis()) ? "ADMIS(E)" : "AJOURNÉ(E)");
        ligne(res, "Mention", c.getMention() == null ? "-" : libelle(c.getMention()));
        doc.add(res);

        doc.add(new Paragraph("Procès-verbal validé le " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + ". Les notes sont verrouillées (RG43).\n\n", NORMAL));
        PdfPTable signatures = new PdfPTable(s.getJury().getMembres().size());
        signatures.setWidthPercentage(100);
        for (MembreJury m : s.getJury().getMembres()) {
            PdfPCell cell = new PdfPCell(new Phrase(libelle(m.getRole()) + "\n" + m.getEnseignant().getNomComplet() + "\n\n\nSignature :", GRAS));
            cell.setFixedHeight(80);
            signatures.addCell(cell);
        }
        doc.add(signatures);
        doc.close();
        return sortie.toByteArray();
    }

    private static void ligne(PdfPTable t, String cle, String valeur) {
        PdfPCell k = new PdfPCell(new Phrase(cle, GRAS));
        k.setBackgroundColor(FOND);
        t.addCell(k);
        t.addCell(new PdfPCell(new Phrase(valeur == null ? "-" : valeur, NORMAL)));
    }

    private static void entete(PdfPTable t, String texte) {
        PdfPCell cell = new PdfPCell(new Phrase(texte, GRAS));
        cell.setBackgroundColor(FOND);
        t.addCell(cell);
    }

    private static String note(Double n) {
        return n == null ? "-" : String.format("%.2f", n);
    }

    private static String libelle(RoleJury r) {
        return switch (r) {
            case PRESIDENT -> "Président";
            case ENCADRANT -> "Encadrant";
            case EXAMINATEUR -> "Examinateur";
        };
    }

    private static String libelle(Mention m) {
        return switch (m) {
            case PASSABLE -> "Passable";
            case ASSEZ_BIEN -> "Assez bien";
            case BIEN -> "Bien";
            case TRES_BIEN -> "Très bien";
        };
    }
}
