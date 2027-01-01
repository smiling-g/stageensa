package ma.ensa.backend.commun;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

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
import com.lowagie.text.pdf.PdfGState;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

/**
 * Mise en page commune des PDF officiels (attestation, convention, fiche d'évaluation, procès-verbal), comme un document administratif :
 * en-tête avec logos, titre centré, texte rédigé en noir, signature posée sur le cachet, pied de page discret.
 */
public final class PdfMiseEnPage {

    private static final Color GRIS = new Color(0x55, 0x55, 0x55);
    private static final Color TRAIT = new Color(0x99, 0x99, 0x99);

    private static final Font NORMAL = new Font(Font.TIMES_ROMAN, 11.5f, Font.NORMAL, Color.BLACK);
    private static final Font GRAS = new Font(Font.TIMES_ROMAN, 11.5f, Font.BOLD, Color.BLACK);
    private static final Font NOM = new Font(Font.TIMES_ROMAN, 15, Font.BOLD, Color.BLACK);
    private static final Font ECOLE = new Font(Font.TIMES_ROMAN, 11.5f, Font.BOLD, Color.BLACK);
    private static final Font UNIVERSITE = new Font(Font.TIMES_ROMAN, 10.5f, Font.NORMAL, Color.BLACK);
    private static final Font TITRE = new Font(Font.TIMES_ROMAN, 17, Font.BOLD, Color.BLACK);
    private static final Font SOUS_TITRE = new Font(Font.TIMES_ROMAN, 12.5f, Font.ITALIC, Color.BLACK);
    private static final Font REFERENCE = new Font(Font.TIMES_ROMAN, 10.5f, Font.NORMAL, Color.BLACK);
    private static final Font RAISON_SOCIALE = new Font(Font.TIMES_ROMAN, 16, Font.BOLD, Color.BLACK);
    private static final Font PETIT = new Font(Font.TIMES_ROMAN, 8, Font.NORMAL, GRIS);
    private static final Font MENTION = new Font(Font.TIMES_ROMAN, 9.5f, Font.ITALIC, GRIS);
    private static final Font CODE = new Font(Font.COURIER, 8, Font.BOLD, Color.BLACK);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MOIS_ANNEE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH);
    private static final float TAILLE_QR = 42;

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
        Document doc = new Document(PageSize.A4, 62, 62, 36, 62);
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
        filet(doc);
    }

    /** En-tête de l'attestation : papier à en-tête de l'entreprise (logo s'il existe, nom, secteur et ville). */
    public static void enteteEntreprise(Document doc, byte[] logoEntreprise, String nom, String details) {
        Image logo = logoEntreprise == null ? null : image(logoEntreprise);
        if (logo != null) {
            logo.scaleToFit(150, 54);
            logo.setAlignment(Element.ALIGN_CENTER);
            doc.add(logo);
        }
        Paragraph p = new Paragraph();
        p.setLeading(17);
        p.setAlignment(Element.ALIGN_CENTER);
        p.add(new Chunk(nom + "\n", RAISON_SOCIALE));
        p.add(new Chunk(details, UNIVERSITE));
        doc.add(p);
        filet(doc);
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
        filet(doc);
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

    private static void filet(Document doc) {
        PdfPTable ligne = new PdfPTable(1);
        ligne.setWidthPercentage(100);
        ligne.setSpacingBefore(6);
        PdfPCell trait = new PdfPCell();
        trait.setFixedHeight(1);
        trait.setBorder(Rectangle.BOTTOM);
        trait.setBorderWidth(0.7f);
        ligne.addCell(trait);
        doc.add(ligne);
    }

    /** Titre centré en majuscules, sous-titre en italique, puis la référence (numéro, année). */
    public static void titre(Document doc, String titre, String sousTitre, String reference, float espace) {
        Paragraph t = new Paragraph(titre, TITRE);
        t.setAlignment(Element.ALIGN_CENTER);
        t.setSpacingBefore(espace);
        doc.add(t);
        Paragraph p = new Paragraph();
        p.setLeading(16);
        p.setAlignment(Element.ALIGN_CENTER);
        if (sousTitre != null) p.add(new Chunk(sousTitre + "\n", SOUS_TITRE));
        p.add(new Chunk(reference, REFERENCE));
        p.setSpacingAfter(espace * 0.7f);
        doc.add(p);
    }

    /** Titre d'un article (« Article 1 : Objet »). */
    public static void article(Document doc, String titre) {
        Paragraph p = new Paragraph(titre, GRAS);
        p.setLeading(14);
        p.setSpacingBefore(3);
        doc.add(p);
    }

    /** Paragraphe justifié. Les morceaux alternent texte normal et texte en gras : texte("Du ", "1er juin", " au ", "31 août"). */
    public static Paragraph texte(String... morceaux) {
        Paragraph p = new Paragraph();
        for (int i = 0; i < morceaux.length; i++) p.add(new Chunk(insecables(morceaux[i]), i % 2 == 0 ? NORMAL : GRAS));
        p.setAlignment(Element.ALIGN_JUSTIFIED);
        p.setLeading(14);
        p.setSpacingAfter(4);
        return p;
    }

    /** Typographie française : « : », « ; » et les guillemets ne passent jamais seuls à la ligne. */
    private static String insecables(String s) {
        return s.replaceAll(" (?=[:;»?!])", "\u00A0").replace("« ", "«\u00A0");
    }

    /** Nom de la personne concernée, seul sur sa ligne, puis ses précisions. */
    public static Paragraph personne(String nom, String precisions) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(nom + "\n", NOM));
        p.add(new Chunk(precisions, NORMAL));
        p.setAlignment(Element.ALIGN_CENTER);
        p.setLeading(18);
        p.setSpacingBefore(6);
        p.setSpacingAfter(12);
        return p;
    }

    /** Informations sur deux colonnes, sans cadre : libellé en gras, puis valeur. */
    public static void informations(Document doc, List<String[]> lignes) {
        PdfPTable t = new PdfPTable(new float[] {1.3f, 3.2f});
        t.setWidthPercentage(100);
        for (String[] l : lignes) {
            for (int i = 0; i < 2; i++) {
                PdfPCell c = sansBordure(new PdfPCell(new Phrase(14, l[i] == null || l[i].isBlank() ? "-" : insecables(l[i]), i == 0 ? GRAS : NORMAL)));
                c.setPadding(0);
                c.setPaddingBottom(5);
                t.addCell(c);
            }
        }
        t.setSpacingAfter(4);
        doc.add(t);
    }

    /** Tableau des notes : un critère par ligne, puis la moyenne en gras. */
    public static void tableauNotes(Document doc, List<String[]> lignes, String libelleTotal, String total) {
        PdfPTable t = new PdfPTable(new float[] {4, 1.2f});
        t.setWidthPercentage(100);
        t.setSpacingBefore(6);
        t.setSpacingAfter(8);
        t.setHeaderRows(1);
        ligneNote(t, "Critère", "Note", GRAS);
        for (String[] l : lignes) ligneNote(t, l[0], l[1], NORMAL);
        ligneNote(t, libelleTotal, total, GRAS);
        doc.add(t);
    }

    private static void ligneNote(PdfPTable t, String libelle, String note, Font police) {
        PdfPCell gauche = new PdfPCell(new Phrase(libelle, police));
        PdfPCell droite = new PdfPCell(new Phrase(note, police));
        droite.setHorizontalAlignment(Element.ALIGN_CENTER);
        for (PdfPCell c : new PdfPCell[] {gauche, droite}) {
            c.setPadding(5);
            c.setPaddingTop(3);
            c.setBorderColor(TRAIT);
            c.setBorderWidth(0.6f);
            t.addCell(c);
        }
    }

    /** « Fait à Khouribga, le 1er janvier 2027 », à droite. */
    public static Paragraph faitA(String ville, LocalDate date) {
        Paragraph p = new Paragraph("Fait " + (ville == null || ville.isBlank() ? "" : "à " + ville + ", ") + "le " + dateEnLettres(date) + ".", NORMAL);
        p.setAlignment(Element.ALIGN_RIGHT);
        p.setSpacingBefore(8);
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

    /**
     * Signatures côte à côte, sans cadre : titre, nom, puis la signature posée sur le cachet.
     * Un seul signataire : il est placé à droite de la page, comme sur une lettre.
     */
    public static void signatures(Document doc, Signataire... signataires) {
        boolean seul = signataires.length == 1;
        // Une rangée sans cachet (le jury) prend moins de place
        float hauteur = java.util.Arrays.stream(signataires).anyMatch(Signataire::cachetAttendu) ? HAUTEUR_CACHET : HAUTEUR_SIGNATURE;
        PdfPTable t = new PdfPTable(seul ? 2 : signataires.length);
        t.setWidthPercentage(100);
        t.setSpacingBefore(seul ? 8 : 12);
        t.setKeepTogether(true);
        if (seul) t.addCell(sansBordure(new PdfPCell()));
        for (Signataire s : signataires) {
            Image signature = s.signature() == null ? null : image(s.signature());
            Image cachet = s.cachet() == null ? null : image(s.cachet());
            boolean complet = signature != null && (cachet != null || !s.cachetAttendu());
            Paragraph p = new Paragraph();
            p.add(new Chunk(s.titre() + "\n", GRAS));
            p.add(new Chunk((s.nom() == null ? "" : s.nom()) + "\n", NORMAL));
            // Ce qui manque s'ajoute à la main, à cet endroit
            if (!complet) p.add(new Chunk(signature != null ? "Cachet" : cachet != null || !s.cachetAttendu() ? "Signature" : "Signature et cachet", MENTION));
            else if (s.date() != null) p.add(new Chunk("Signé en ligne le " + date(s.date()), MENTION));
            p.setLeading(14);
            p.setAlignment(Element.ALIGN_CENTER);
            PdfPCell c = sansBordure(new PdfPCell());
            c.addElement(p);
            c.setPadding(2);
            c.setPaddingBottom(hauteur + 9); // place des images, dessinées par l'événement ci-dessous
            c.setCellEvent((cellule, zone, calques) -> poser(calques[PdfPTable.TEXTCANVAS], zone, hauteur, signature, cachet));
            t.addCell(c);
        }
        doc.add(t);
    }

    private static final float HAUTEUR_CACHET = 70;
    private static final float HAUTEUR_SIGNATURE = 48;

    /** Le cachet, puis la signature centrée par-dessus. Le fond blanc d'une image ne cache pas ce qui est dessous. */
    private static void poser(PdfContentByte cb, Rectangle zone, float hauteur, Image signature, Image cachet) {
        float centre = (zone.getLeft() + zone.getRight()) / 2;
        float milieu = zone.getBottom() + 4 + hauteur / 2;
        cb.saveState();
        PdfGState encre = new PdfGState();
        encre.setBlendMode(PdfGState.BM_MULTIPLY);
        cb.setGState(encre);
        if (cachet != null) {
            cachet.scaleToFit(Math.min(110, zone.getWidth() - 8), HAUTEUR_CACHET);
            placer(cb, cachet, centre, milieu);
        }
        if (signature != null) {
            signature.scaleToFit(Math.min(100, zone.getWidth() - 12), cachet == null ? 48 : 42);
            placer(cb, signature, centre, milieu);
        }
        cb.restoreState();
    }

    private static void placer(PdfContentByte cb, Image img, float x, float y) {
        cb.addImage(img, img.getScaledWidth(), 0, 0, img.getScaledHeight(), x - img.getScaledWidth() / 2, y - img.getScaledHeight() / 2);
    }

    /** « 1er janvier 2027 ». */
    public static String dateEnLettres(LocalDate d) {
        return d == null ? "-" : (d.getDayOfMonth() == 1 ? "1er" : d.getDayOfMonth()) + " " + d.format(MOIS_ANNEE);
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
            String page = reference + " - page " + writer.getPageNumber();
            float haut = document.bottom() - 6;               // trait juste sous le texte de la page
            trait(cb, document.left(), document.right(), haut);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, new Phrase(page, PETIT), document.right(), haut - 12, 0);
            if (verification == null) {
                ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(genere, PETIT), document.left(), haut - 12, 0);
                return;
            }
            cb.addImage(qr, TAILLE_QR, 0, 0, TAILLE_QR, document.left() - 3, haut - 4 - TAILLE_QR);
            float x = document.left() + TAILLE_QR + 4;
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(genere, PETIT), x, haut - 12, 0);
            Phrase code = new Phrase();
            code.add(new Chunk("Pour vérifier ce document : scannez le QR code ou saisissez le code ", PETIT));
            code.add(new Chunk(verification.codeAffiche(), CODE));
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, code, x, haut - 23, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase("sur " + verification.site()
                    + "/verifier. Toute modification du PDF y est détectée.", PETIT), x, haut - 33, 0);
        }

        private static void trait(PdfContentByte cb, float gauche, float droite, float y) {
            cb.setColorStroke(TRAIT);
            cb.setLineWidth(0.6f);
            cb.moveTo(gauche, y);
            cb.lineTo(droite, y);
            cb.stroke();
        }
    }
}
