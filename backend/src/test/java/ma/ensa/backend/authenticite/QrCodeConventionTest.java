package ma.ensa.backend.authenticite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionPdfService;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;

/** Le QR code imprimé sur la convention se lit vraiment (comme avec un téléphone) et ouvre la page de vérification. */
class QrCodeConventionTest {

    private static final PdfMiseEnPage.Verification VERIF = new PdfMiseEnPage.Verification("7KQ2M9XA3PLD",
            "https://stageensa.vercel.app/verifier/7KQ2M9XA3PLD", "stageensa.vercel.app");

    @Test
    void leQrCodeDuPdfOuvreLaPageDeVerification() throws Exception {
        byte[] pdf = new ConventionPdfService().generer(convention(), new ma.ensa.backend.utilisateur.Enseignant("x@ensa.ma", "Tazi", "Youssef"), "Hind Alami", VERIF, LocalDate.of(2026, 12, 1), null, null, null, null);
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String texte = new PDFTextStripper().getText(doc);
            assertTrue(texte.contains("7KQ2-M9XA-3PLD"), "le code est écrit en clair");
            assertTrue(texte.contains("validée par le coordinateur de la filière le 1er décembre 2026"), "la date de validation est celle donnée");
            assertTrue(texte.contains("Hind Alami"), "nom du représentant de l'école");
            assertTrue(texte.contains("Youssef Tazi"), "nom de l'encadrant pédagogique");
            assertEquals(1, doc.getNumberOfPages(), "le QR code du pied de page n'ajoute pas de page");
            PDFRenderer rendu = new PDFRenderer(doc);
            ImageIO.write(rendu.renderImageWithDPI(0, 80, ImageType.RGB), "png", new File("target/apercu-convention.png"));
            // 300 points par pouce : la finesse d'un téléphone qui photographie la feuille imprimée
            BufferedImage page = rendu.renderImageWithDPI(0, 300, ImageType.RGB);
            ImageIO.write(page.getSubimage(0, page.getHeight() - 330, page.getWidth(), 330), "png",
                    new File("target/apercu-convention-pied.png"));
            assertEquals(VERIF.lien(), lireQrCode(page));
            // Même à 150 points par pouce (photo rapide, de plus loin), le QR code reste lisible
            assertEquals(VERIF.lien(), lireQrCode(rendu.renderImageWithDPI(0, 150, ImageType.RGB)));
        }
    }

    @Test
    void unSeulOctetChangeDonneUneAutreEmpreinte() {
        byte[] pdf = new ConventionPdfService().generer(convention(), new ma.ensa.backend.utilisateur.Enseignant("x@ensa.ma", "Tazi", "Youssef"), "Hind Alami", VERIF, LocalDate.of(2026, 12, 1), null, null, null, null);
        String avant = AuthenticiteService.empreinte(pdf);
        pdf[pdf.length / 2] ^= 1;
        assertEquals(64, avant.length());
        assertNotEquals(avant, AuthenticiteService.empreinte(pdf));
    }

    @Test
    void codeSaisiDeToutesLesFacons() {
        assertEquals("7KQ2M9XA3PLD", AuthenticiteService.normaliserCode(" 7kq2-m9xa-3pld "));
        assertEquals("7KQ2M9XA3PLD", AuthenticiteService.normaliserCode("https://stageensa.vercel.app/verifier/7KQ2M9XA3PLD"));
        assertEquals("", AuthenticiteService.normaliserCode(null));
    }

    static String lireQrCode(BufferedImage img) throws Exception {
        int l = img.getWidth();
        int h = img.getHeight();
        int[] pixels = img.getRGB(0, 0, l, h, null, 0, l);
        var bitmap = new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(l, h, pixels)));
        return new QRCodeReader().decode(bitmap, Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE)).getText();
    }

    static Convention convention() {
        Filiere f = new Filiere();
        f.setNom("Informatique et Ingénierie des Données");
        Etudiant e = new Etudiant();
        e.setPrenom("Sara");
        e.setNom("Alaoui");
        e.setNumeroEtudiant("2400101");
        e.setAnneeEtude(5);
        e.setFiliere(f);
        Entreprise ent = new Entreprise();
        ent.setRaisonSociale("Atlas Digital");
        ent.setSecteur("Services numériques");
        ent.setVille("Casablanca");
        ent.setResponsable("Responsable RH");
        Offre o = new Offre();
        o.setType(TypeOffre.PFE);
        o.setLieu("Casablanca");
        o.setEntreprise(ent);
        Candidature cand = new Candidature();
        cand.setEtudiant(e);
        cand.setOffre(o);
        AnneeUniversitaire a = new AnneeUniversitaire();
        a.setLibelle("2026-2027");
        Convention c = new Convention();
        c.setCandidature(cand);
        c.setAnneeUniversitaire(a);
        c.setNumero("CONV-2026-0001");
        c.setSujet("Détection de fraude par apprentissage automatique");
        c.setMissions("Analyse des données, modélisation, tableau de bord de suivi.");
        c.setDateDebut(LocalDate.of(2027, 2, 1));
        c.setDateFin(LocalDate.of(2027, 6, 30));
        c.setGratificationMensuelle(new BigDecimal("3000"));
        return c;
    }
}
