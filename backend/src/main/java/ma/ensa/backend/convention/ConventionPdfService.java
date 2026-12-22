package ma.ensa.backend.convention;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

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

import ma.ensa.backend.offre.TypeOffre;

/** F4.4, RG30 : génère le PDF de la convention à partir de la version validée (OpenPDF). */
@Service
public class ConventionPdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color ROUGE = new Color(0xB9, 0x1F, 0x1F);
    private static final Font TITRE = new Font(Font.HELVETICA, 16, Font.BOLD, ROUGE);
    private static final Font SECTION = new Font(Font.HELVETICA, 12, Font.BOLD, ROUGE);
    private static final Font NORMAL = new Font(Font.HELVETICA, 10);
    private static final Font GRAS = new Font(Font.HELVETICA, 10, Font.BOLD);

    public byte[] generer(Convention c) {
        var cand = c.getCandidature();
        var etudiant = cand.getEtudiant();
        var entreprise = cand.getOffre().getEntreprise();
        var tuteur = c.getTuteur();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(doc, sortie);
        doc.open();

        Paragraph entete = new Paragraph("Université Sultan Moulay Slimane\nÉcole Nationale des Sciences Appliquées de Khouribga", GRAS);
        entete.setAlignment(Element.ALIGN_CENTER);
        doc.add(entete);
        Paragraph titre = new Paragraph("\nCONVENTION DE STAGE\n" + libelleType(cand.getOffre().getType()), TITRE);
        titre.setAlignment(Element.ALIGN_CENTER);
        doc.add(titre);
        Paragraph numero = new Paragraph("N° " + c.getNumero() + "  —  Année universitaire " + c.getAnneeUniversitaire().getLibelle() + "\n\n", GRAS);
        numero.setAlignment(Element.ALIGN_CENTER);
        doc.add(numero);

        section(doc, "Article 1 — Les parties");
        doc.add(tableau(
                "Établissement", "ENSA Khouribga, représentée par le coordinateur de la filière",
                "Étudiant(e)", etudiant.getNomComplet() + " (n° " + etudiant.getNumeroEtudiant() + ")",
                "Filière / année", etudiant.getFiliere().getNom() + " — " + etudiant.getAnneeEtude() + "e année",
                "Entreprise", entreprise.getRaisonSociale() + " (" + val(entreprise.getSecteur()) + "), " + val(entreprise.getVille()),
                "Responsable", val(entreprise.getResponsable()),
                "Tuteur en entreprise", tuteur == null ? "-" : tuteur.getNomComplet() + ", " + val(tuteur.getFonction())
                        + " — " + val(tuteur.getEmail())));

        section(doc, "Article 2 — Objet du stage");
        doc.add(tableau(
                "Sujet", val(c.getSujet()),
                "Missions", val(c.getMissions())));

        section(doc, "Article 3 — Période et lieu");
        doc.add(tableau(
                "Période", "Du " + c.getDateDebut().format(DATE) + " au " + c.getDateFin().format(DATE),
                "Lieu", val(cand.getOffre().getLieu())));

        section(doc, "Article 4 — Gratification");
        String gratification = c.getGratificationMensuelle() == null ? "Aucune gratification prévue"
                : NumberFormat.getNumberInstance(Locale.FRANCE).format(c.getGratificationMensuelle()) + " MAD par mois";
        doc.add(new Paragraph(gratification + "\n", NORMAL));

        section(doc, "Article 5 — Engagements");
        doc.add(new Paragraph("L'entreprise s'engage à confier au stagiaire des missions en rapport avec sa formation "
                + "et à désigner un tuteur. L'étudiant(e) s'engage à respecter le règlement intérieur de l'entreprise "
                + "et à déposer des rapports d'avancement réguliers sur la plateforme Stage-NI-ENSAKH. "
                + "Toute modification de la présente convention après signature fait l'objet d'un avenant.\n\n", NORMAL));

        Paragraph validation = new Paragraph("Convention validée par le coordinateur le " + LocalDate.now().format(DATE) + ".\n\n", NORMAL);
        doc.add(validation);

        PdfPTable signatures = new PdfPTable(3);
        signatures.setWidthPercentage(100);
        for (String s : new String[] {"L'étudiant(e)", "L'entreprise", "L'établissement"}) {
            PdfPCell cell = new PdfPCell(new Phrase(s + "\n\n\n\nSignature :", GRAS));
            cell.setFixedHeight(80);
            signatures.addCell(cell);
        }
        doc.add(signatures);
        doc.close();
        return sortie.toByteArray();
    }

    private void section(Document doc, String titre) {
        doc.add(new Paragraph(titre, SECTION));
    }

    private PdfPTable tableau(String... cles) {
        PdfPTable t = new PdfPTable(new float[] {1.3f, 3.7f});
        t.setWidthPercentage(100);
        t.setSpacingBefore(4);
        t.setSpacingAfter(10);
        for (int i = 0; i < cles.length; i += 2) {
            PdfPCell k = new PdfPCell(new Phrase(cles[i], GRAS));
            k.setBackgroundColor(new Color(0xF5, 0xEB, 0xEB));
            t.addCell(k);
            t.addCell(new PdfPCell(new Phrase(cles[i + 1], NORMAL)));
        }
        return t;
    }

    private static String libelleType(TypeOffre type) {
        return switch (type) {
            case STAGE_INITIATION -> "Stage d'initiation";
            case STAGE_ETE -> "Stage d'été";
            case PFE -> "Projet de fin d'études";
        };
    }

    private static String val(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }
}
