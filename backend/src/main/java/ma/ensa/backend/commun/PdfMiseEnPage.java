package ma.ensa.backend.commun;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

/**
 * Mise en page commune des PDF officiels (convention, procès-verbal) : en-tête avec logos, bandeau de titre,
 * sections numérotées, tableaux clairs, cadres de signature et pied de page.
 */
public final class PdfMiseEnPage {

    public static final Color ROUGE = new Color(0xB9, 0x1F, 0x1F);
    public static final Color ROUGE_FONCE = new Color(0x7A, 0x12, 0x12);
    public static final Color FOND = new Color(0xFA, 0xF1, 0xF1);
    public static final Color BORDURE = new Color(0xE3, 0xD3, 0xD3);
    public static final Color GRIS = new Color(0x6B, 0x5E, 0x5E);
    public static final Color TEXTE = new Color(0x2A, 0x1E, 0x1E);

    public static final Font NORMAL = new Font(Font.HELVETICA, 10, Font.NORMAL, TEXTE);
    public static final Font GRAS = new Font(Font.HELVETICA, 10, Font.BOLD, TEXTE);
    public static final Font PETIT_GRIS = new Font(Font.HELVETICA, 8, Font.NORMAL, GRIS);
    private static final Font ECOLE = new Font(Font.HELVETICA, 11, Font.BOLD, TEXTE);
    private static final Font UNIVERSITE = new Font(Font.HELVETICA, 9, Font.NORMAL, GRIS);
    private static final Font TITRE = new Font(Font.HELVETICA, 17, Font.BOLD, Color.WHITE);
    private static final Font SOUS_TITRE = new Font(Font.HELVETICA, 11, Font.NORMAL, Color.WHITE);
    private static final Font REFERENCE = new Font(Font.HELVETICA, 9, Font.BOLD, GRIS);
    private static final Font SECTION = new Font(Font.HELVETICA, 12, Font.BOLD, ROUGE_FONCE);
    private static final Font NUMERO = new Font(Font.HELVETICA, 10, Font.BOLD, Color.WHITE);
    private static final Font RAISON_SOCIALE = new Font(Font.HELVETICA, 11, Font.BOLD, ROUGE_FONCE);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Font AUTHENTICITE = new Font(Font.HELVETICA, 8, Font.BOLD, ROUGE_FONCE);
    private static final Font CODE = new Font(Font.COURIER, 8.5f, Font.BOLD, TEXTE);
    private static final float TAILLE_QR = 46;

    /**
     * Ce qu'il faut imprimer pour vérifier un document : son code secret (12 caractères, impossible à deviner)
     * et le lien de la page de vérification, que contient le QR code.
     */
    public record Verification(String code, String lien, String site) {

        /** Code lisible par groupes de 4 : 7KQ2-M9XA-3PLD. */
        public String codeAffiche() {
            return code.substring(0, 4) + "-" + code.substring(4, 8) + "-" + code.substring(8);
        }
    }

    private PdfMiseEnPage() {
    }

    /** Ouvre un document A4 avec le pied de page « NIStage ENSAKH · référence · page ». */
    public static Document ouvrir(ByteArrayOutputStream sortie, String reference) {
        return ouvrir(sortie, reference, null);
    }

    /**
     * Même document, avec en pied de chaque page le QR code de vérification et son code (ajout hors cahier des charges) :
     * il ne prend pas de place dans le texte, et chaque page agrafée reste vérifiable seule.
     */
    public static Document ouvrir(ByteArrayOutputStream sortie, String reference, Verification verification) {
        Document doc = new Document(PageSize.A4, 45, 45, 36, verification == null ? 56 : 64);
        PdfWriter writer = PdfWriter.getInstance(doc, sortie);
        writer.setPageEvent(new PiedDePage(reference, verification));
        doc.open();
        return doc;
    }

    /** En-tête officiel du procès-verbal : logo de l'ENSA, nom de l'école, logo NIStage ENSAKH. */
    public static void entete(Document doc) {
        PdfPTable t = new PdfPTable(new float[] {1.25f, 3f, 1.25f});
        t.setWidthPercentage(100);
        t.addCell(celluleImage(ressource("logo-ensa.png"), 92, 58, Element.ALIGN_LEFT));
        t.addCell(celluleEcole());
        t.addCell(celluleImage(ressource("logo-nistage.png"), 92, 58, Element.ALIGN_RIGHT));
        doc.add(t);
        traitRouge(doc);
    }

    /**
     * En-tête de la convention avec les trois parties : logo de l'ENSA, nom de l'école, logo NIStage ENSAKH,
     * puis logo de l'entreprise. Sans logo (ou logo illisible), le nom de l'entreprise est écrit à sa place.
     */
    public static void enteteAvecEntreprise(Document doc, byte[] logoEntreprise, String nomEntreprise) {
        // Choix d'Ichraq : ENSA, puis l'entreprise, puis NIStage, avec des espaces égaux entre les logos
        float hauteur = 56;
        Image ensa = ressource("logo-ensa.png");
        ensa.scaleToFit(110, hauteur);
        Image nistage = ressource("logo-nistage.png");
        nistage.scaleToFit(60, hauteur);
        Image logo = logoEntreprise == null ? null : image(logoEntreprise);
        if (logo != null) logo.scaleToFit(130, hauteur);
        float largeurEntreprise = logo != null ? logo.getScaledWidth() : 150;
        float largeurPage = doc.getPageSize().getWidth() - doc.leftMargin() - doc.rightMargin();
        float espace = (largeurPage - ensa.getScaledWidth() - largeurEntreprise - nistage.getScaledWidth()) / 2;

        PdfPTable t = new PdfPTable(5);
        t.setTotalWidth(new float[] {ensa.getScaledWidth(), espace, largeurEntreprise, espace, nistage.getScaledWidth()});
        t.setLockedWidth(true);
        t.addCell(celluleLogo(ensa, hauteur));
        t.addCell(sansBordure(new PdfPCell()));
        if (logo != null) {
            t.addCell(celluleLogo(logo, hauteur));
        } else {
            // Pas de logo (ou illisible) : le nom de l'entreprise à sa place
            PdfPCell nom = sansBordure(new PdfPCell(new Phrase(nomEntreprise, RAISON_SOCIALE)));
            nom.setHorizontalAlignment(Element.ALIGN_CENTER);
            nom.setVerticalAlignment(Element.ALIGN_MIDDLE);
            t.addCell(nom);
        }
        t.addCell(sansBordure(new PdfPCell()));
        t.addCell(celluleLogo(nistage, hauteur));
        doc.add(t);
        traitRouge(doc);
    }

    // Logo déjà mis à l'échelle, centré dans une colonne de sa largeur exacte
    private static PdfPCell celluleLogo(Image img, float hauteur) {
        PdfPCell c = sansBordure(new PdfPCell(img, false));
        c.setPadding(0);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setFixedHeight(hauteur + 4);
        return c;
    }

    private static PdfPCell celluleEcole() {
        Paragraph ecole = new Paragraph();
        ecole.add(new Chunk("Université Sultan Moulay Slimane\n", UNIVERSITE));
        ecole.add(new Chunk("École Nationale des Sciences Appliquées\nde Khouribga", ECOLE));
        ecole.setAlignment(Element.ALIGN_CENTER);
        ecole.setLeading(13);
        PdfPCell centre = sansBordure(new PdfPCell());
        centre.addElement(ecole);
        centre.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return centre;
    }

    private static void traitRouge(Document doc) {
        PdfPTable ligne = new PdfPTable(1);
        ligne.setWidthPercentage(100);
        ligne.setSpacingBefore(8);
        PdfPCell trait = new PdfPCell();
        trait.setFixedHeight(2.2f);
        trait.setBorder(Rectangle.NO_BORDER);
        trait.setBackgroundColor(ROUGE);
        ligne.addCell(trait);
        doc.add(ligne);
    }

    /** Bandeau rouge avec le titre, le sous-titre, puis la ligne de référence (numéro, année). */
    public static void titre(Document doc, String titre, String sousTitre, String reference) {
        PdfPTable t = new PdfPTable(1);
        t.setWidthPercentage(100);
        t.setSpacingBefore(8);
        Paragraph p = new Paragraph();
        p.add(new Chunk(titre + "\n", TITRE));
        p.add(new Chunk(sousTitre, SOUS_TITRE));
        p.setAlignment(Element.ALIGN_CENTER);
        p.setLeading(20);
        PdfPCell c = new PdfPCell();
        c.addElement(p);
        c.setBackgroundColor(ROUGE);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPaddingTop(6);
        c.setPaddingBottom(12);
        t.addCell(c);
        doc.add(t);

        Paragraph ref = new Paragraph(reference, REFERENCE);
        ref.setAlignment(Element.ALIGN_CENTER);
        ref.setSpacingBefore(6);
        ref.setSpacingAfter(4);
        doc.add(ref);
    }

    /** Titre de section avec une pastille numérotée. */
    public static void section(Document doc, String numero, String titre) {
        PdfPTable t = new PdfPTable(new float[] {0.32f, 9.68f});
        t.setWidthPercentage(100);
        t.setSpacingBefore(4);
        t.setSpacingAfter(3);
        PdfPCell n = new PdfPCell(new Phrase(numero, NUMERO));
        n.setBackgroundColor(ROUGE);
        n.setBorder(Rectangle.NO_BORDER);
        n.setHorizontalAlignment(Element.ALIGN_CENTER);
        n.setVerticalAlignment(Element.ALIGN_MIDDLE);
        n.setPaddingBottom(4);
        t.addCell(n);
        PdfPCell l = new PdfPCell(new Phrase(titre, SECTION));
        l.setBorder(Rectangle.BOTTOM);
        l.setBorderColor(BORDURE);
        l.setPaddingLeft(8);
        l.setPaddingBottom(5);
        t.addCell(l);
        doc.add(t);
    }

    /** Tableau « intitulé | valeur » (paires de chaînes). */
    public static PdfPTable tableau(String... cles) {
        return tableau(new float[] {1.35f, 3.65f}, cles);
    }

    /** Même tableau, avec des largeurs de colonnes choisies. */
    public static PdfPTable tableau(float[] largeurs, String... cles) {
        PdfPTable t = new PdfPTable(largeurs);
        t.setWidthPercentage(100);
        t.setSpacingAfter(6);
        for (int i = 0; i < cles.length; i += 2) {
            PdfPCell k = cellule(cles[i], GRAS);
            k.setBackgroundColor(FOND);
            t.addCell(k);
            t.addCell(cellule(cles[i + 1] == null || cles[i + 1].isBlank() ? "-" : cles[i + 1], NORMAL));
        }
        return t;
    }

    /** Cellule de tableau au style commun (bordure claire, marges intérieures). */
    public static PdfPCell cellule(String texte, Font police) {
        PdfPCell c = new PdfPCell(new Phrase(texte, police));
        c.setBorderColor(BORDURE);
        c.setPadding(6);
        c.setPaddingTop(4);
        return c;
    }

    /** Paragraphe de texte courant, justifié. */
    public static Paragraph texte(String texte) {
        Paragraph p = new Paragraph(texte, NORMAL);
        p.setAlignment(Element.ALIGN_JUSTIFIED);
        p.setLeading(14);
        p.setSpacingAfter(6);
        return p;
    }

    /**
     * Celui qui signe un document. Sans image (pas encore déposée dans son profil), la place reste libre
     * pour signer à la main.
     * @param cachetAttendu faux pour une personne qui n'a pas de cachet (étudiant, membre du jury)
     * @param date jour de la signature en ligne
     */
    public record Signataire(String titre, String nom, boolean cachetAttendu, byte[] signature, byte[] cachet, LocalDate date) {

        /** Signature à la main, sur le document imprimé. */
        public static Signataire aLaMain(String titre, String nom, boolean cachetAttendu) {
            return new Signataire(titre, nom, cachetAttendu, null, null, null);
        }
    }

    /** Cadres de signature, côte à côte : titre, nom, puis la signature et le cachet électroniques (ou leur place). */
    public static void signatures(Document doc, float hauteur, Signataire... signataires) {
        PdfPTable t = new PdfPTable(signataires.length);
        t.setWidthPercentage(100);
        t.setSpacingBefore(10);
        t.setKeepTogether(true);
        for (Signataire s : signataires) {
            Paragraph p = new Paragraph();
            p.add(new Chunk(s.titre() + "\n", GRAS));
            p.add(new Chunk(s.nom() == null ? "" : s.nom(), NORMAL));
            p.setLeading(13);
            PdfPCell c = new PdfPCell();
            c.addElement(p);
            float place = hauteur - 54;
            PdfPTable images = new PdfPTable(s.cachetAttendu() ? 2 : 1);
            images.setWidthPercentage(100);
            images.setSpacingBefore(4);
            images.addCell(celluleSignature(s.signature(), "Signature", place));
            if (s.cachetAttendu()) images.addCell(celluleSignature(s.cachet(), "Cachet", place));
            c.addElement(images);
            boolean enLigne = s.date() != null && s.signature() != null;
            if (enLigne) c.addElement(new Paragraph(9, "Signé en ligne le " + date(s.date()), PETIT_GRIS));
            c.setFixedHeight(hauteur);
            c.setBorderColor(BORDURE);
            c.setPadding(7);
            c.setPaddingTop(3);
            t.addCell(c);
        }
        doc.add(t);
    }

    private static PdfPCell celluleSignature(byte[] octets, String libelle, float hauteur) {
        Image img = octets == null ? null : image(octets);
        PdfPCell c;
        if (img == null) {
            c = new PdfPCell(new Phrase(libelle, PETIT_GRIS));
        } else {
            c = new PdfPCell(img, true); // réduite pour tenir dans la cellule, sans déformation
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        }
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(1);
        c.setFixedHeight(hauteur);
        return c;
    }

    public static String date(LocalDate d) {
        return d == null ? "-" : d.format(DATE);
    }

    // ===================== Outils internes =====================

    private static PdfPCell celluleImage(Image img, float largeurMax, float hauteurMax, int alignement) {
        img.scaleToFit(largeurMax, hauteurMax);
        PdfPCell c = sansBordure(new PdfPCell(img, false));
        c.setHorizontalAlignment(alignement);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setFixedHeight(hauteurMax + 4);
        return c;
    }

    private static PdfPCell sansBordure(PdfPCell c) {
        c.setBorder(Rectangle.NO_BORDER);
        return c;
    }

    private static Image image(byte[] octets) {
        try {
            return Image.getInstance(octets);
        } catch (Exception e) {
            return null; // logo illisible : on affichera le nom de l'entreprise
        }
    }

    private static Image ressource(String nom) {
        try (InputStream in = PdfMiseEnPage.class.getResourceAsStream("/pdf/" + nom)) {
            if (in == null) throw new IllegalStateException("Ressource PDF manquante : " + nom);
            return Image.getInstance(in.readAllBytes());
        } catch (IOException e) {
            throw new IllegalStateException("Lecture impossible : " + nom, e);
        }
    }

    /**
     * Pied de page de chaque page : trait fin, plateforme et date à gauche, référence et page à droite.
     * Document vérifiable : QR code à gauche et, à côté, le code à saisir sur la page de vérification.
     */
    private static final class PiedDePage extends PdfPageEventHelper {
        private final String reference;
        private final Verification verification;
        private final Image qr;

        PiedDePage(String reference, Verification verification) {
            this.reference = reference;
            this.verification = verification;
            this.qr = verification == null ? null : QrCodes.image(verification.lien(), TAILLE_QR);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            String genere = "Document généré par NIStage ENSAKH le " + LocalDate.now().format(DATE);
            String page = reference + "  ·  Page " + writer.getPageNumber();
            if (verification == null) {
                float y = document.bottom() - 18;
                trait(cb, document.left(), document.right(), y + 10);
                ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(genere, PETIT_GRIS), document.left(), y, 0);
                ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, new Phrase(page, PETIT_GRIS), document.right(), y, 0);
                return;
            }
            float haut = document.bottom() - 6;               // trait juste sous le texte de la page
            float basQr = haut - 4 - TAILLE_QR;
            trait(cb, document.left(), document.right(), haut);
            cb.addImage(qr, TAILLE_QR, 0, 0, TAILLE_QR, document.left() - 3, basQr);
            float x = document.left() + TAILLE_QR + 4;
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(genere, PETIT_GRIS), x, haut - 13, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, new Phrase(page, PETIT_GRIS), document.right(), haut - 13, 0);
            Phrase code = new Phrase();
            code.add(new Chunk("Authenticité : ", AUTHENTICITE));
            code.add(new Chunk("scannez le QR code ou saisissez le code ", PETIT_GRIS));
            code.add(new Chunk(verification.codeAffiche(), CODE));
            code.add(new Chunk(" sur " + verification.site() + "/verifier", PETIT_GRIS));
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, code, x, haut - 25, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(
                    "Le site indique si le document est valable. Toute modification de ce PDF est détectée en le déposant sur la même page.",
                    PETIT_GRIS), x, haut - 36, 0);
        }

        private static void trait(PdfContentByte cb, float gauche, float droite, float y) {
            cb.setColorStroke(BORDURE);
            cb.setLineWidth(0.6f);
            cb.moveTo(gauche, y);
            cb.lineTo(droite, y);
            cb.stroke();
        }
    }
}
