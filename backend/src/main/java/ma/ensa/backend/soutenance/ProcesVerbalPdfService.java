package ma.ensa.backend.soutenance;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;

import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.utilisateur.SignatureService;

/** F6.5, RG43 : génère le procès-verbal de soutenance (OpenPDF), avec la mise en page commune. */
@Service
public class ProcesVerbalPdfService {

    private final SignatureService signatureService;

    public ProcesVerbalPdfService(SignatureService signatureService) {
        this.signatureService = signatureService;
    }

    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final Font GRANDE_NOTE = new Font(Font.HELVETICA, 26, Font.BOLD, PdfMiseEnPage.ROUGE_FONCE);
    private static final Font DECISION = new Font(Font.HELVETICA, 13, Font.BOLD, PdfMiseEnPage.ROUGE_FONCE);

    /**
     * @param verification code et lien imprimés dans le QR code (null : pas de cadre d'authenticité)
     * @param dateValidation date de validation du PV (gardée telle quelle si le PDF est régénéré)
     * @param pourEcole coordinateur qui valide et cachet de l'école (null : tout le monde signe à la main)
     */
    public byte[] generer(Soutenance s, Double moyenneJury, EvaluationTuteur evaluation,
            PdfMiseEnPage.Verification verification, LocalDate dateValidation, Signataire pourEcole) {
        var c = s.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = PdfMiseEnPage.ouvrir(sortie, "PV · Convention N° " + c.getNumero(), verification);
        PdfMiseEnPage.entete(doc);
        PdfMiseEnPage.titre(doc, "PROCÈS-VERBAL DE SOUTENANCE", "Projet de fin d'études",
                "Année universitaire " + c.getAnneeUniversitaire().getLibelle() + "   ·   Convention N° " + c.getNumero());

        PdfMiseEnPage.section(doc, "1", "Le candidat");
        doc.add(PdfMiseEnPage.tableau(
                "Étudiant(e)", etudiant.getNomComplet() + " — n° " + etudiant.getNumeroEtudiant(),
                "Filière", etudiant.getFiliere().getNom(),
                "Sujet", c.getSujet(),
                "Entreprise", c.getCandidature().getOffre().getEntreprise().getRaisonSociale(),
                "Soutenance", s.getDateHeure().format(DATE_HEURE) + ", " + s.getSalle().getNom()));

        PdfMiseEnPage.section(doc, "2", "Le jury");
        PdfPTable jury = new PdfPTable(new float[] {2.6f, 1.6f, 0.9f});
        jury.setWidthPercentage(100);
        jury.setSpacingAfter(6);
        for (String h : new String[] {"Membre", "Rôle", "Note /20"}) {
            PdfPCell cell = PdfMiseEnPage.cellule(h, PdfMiseEnPage.GRAS);
            cell.setBackgroundColor(PdfMiseEnPage.FOND);
            jury.addCell(cell);
        }
        for (MembreJury m : s.getJury().getMembres()) {
            jury.addCell(PdfMiseEnPage.cellule(m.getEnseignant().getNomComplet(), PdfMiseEnPage.NORMAL));
            jury.addCell(PdfMiseEnPage.cellule(libelle(m.getRole()), PdfMiseEnPage.NORMAL));
            PdfPCell n = PdfMiseEnPage.cellule(note(m.getNote()), PdfMiseEnPage.NORMAL);
            n.setHorizontalAlignment(Element.ALIGN_CENTER);
            jury.addCell(n);
        }
        doc.add(jury);

        PdfMiseEnPage.section(doc, "3", "Résultat");
        PdfPTable res = new PdfPTable(new float[] {3f, 2f});
        res.setWidthPercentage(100);
        res.setSpacingAfter(6);
        PdfPTable detail = PdfMiseEnPage.tableau(new float[] {1.9f, 3.1f},
                "Moyenne du jury", note(moyenneJury) + " / 20",
                "Évaluation du tuteur", note(evaluation.calculerMoyenne()) + " / 20",
                "Pondération", "Jury et tuteur selon les paramètres de l'école");
        PdfPCell gauche = new PdfPCell(detail);
        gauche.setBorder(Rectangle.NO_BORDER);
        gauche.setPaddingRight(8);
        res.addCell(gauche);

        Paragraph finale = new Paragraph();
        finale.add(new Chunk("Note finale\n", PdfMiseEnPage.GRAS));
        finale.add(new Chunk(note(c.getNoteFinale()) + " / 20\n", GRANDE_NOTE));
        finale.add(new Chunk((Boolean.TRUE.equals(c.getAdmis()) ? "ADMIS(E)" : "AJOURNÉ(E)")
                + (c.getMention() == null ? "" : "  ·  Mention " + libelle(c.getMention())), DECISION));
        finale.setAlignment(Element.ALIGN_CENTER);
        finale.setLeading(26);
        PdfPCell droite = new PdfPCell();
        droite.addElement(finale);
        droite.setBackgroundColor(PdfMiseEnPage.FOND);
        droite.setBorderColor(PdfMiseEnPage.ROUGE);
        droite.setBorderWidth(1.2f);
        droite.setPadding(8);
        droite.setPaddingBottom(12);
        droite.setVerticalAlignment(Element.ALIGN_MIDDLE);
        res.addCell(droite);
        doc.add(res);

        doc.add(PdfMiseEnPage.texte("Procès-verbal validé le " + PdfMiseEnPage.date(dateValidation)
                + ". Les notes sont verrouillées : toute modification exige un déverrouillage motivé par le coordinateur."));

        var membres = s.getJury().getMembres();
        // Trois membres du jury, puis l'école avec son cachet
        Signataire[] cadres = new Signataire[membres.size() + 1];
        for (int i = 0; i < membres.size(); i++) {
            var m = membres.get(i);
            cadres[i] = pourEcole == null ? Signataire.aLaMain(libelle(m.getRole()), m.getEnseignant().getNomComplet(), false)
                    : signatureService.enseignant(libelle(m.getRole()), m.getEnseignant(), dateValidation);
        }
        cadres[membres.size()] = pourEcole != null ? pourEcole : Signataire.aLaMain("Pour l'école", "ENSA Khouribga", true);
        PdfMiseEnPage.signatures(doc, 108, cadres);
        doc.close();
        return sortie.toByteArray();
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
