package ma.ensa.backend.plagiat;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/** Lit le texte d'un rapport PDF avec Apache PDFBox, page par page. */
public final class ExtractionPdf {

    static final int PAGES_MAX = 200;
    static final int CARACTERES_MAX = 800_000;

    private ExtractionPdf() {
    }

    /**
     * Texte du PDF, pages séparées par un saut de page (\f). Null si le PDF est illisible
     * (abîmé ou protégé par un mot de passe). Un PDF scanné (images seulement) donne un texte presque vide.
     */
    public static String texte(byte[] pdf) {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDFTextStripper lecteur = new PDFTextStripper();
            int pages = Math.min(doc.getNumberOfPages(), PAGES_MAX);
            StringBuilder sb = new StringBuilder();
            for (int p = 1; p <= pages && sb.length() < CARACTERES_MAX; p++) {
                lecteur.setStartPage(p);
                lecteur.setEndPage(p);
                if (p > 1) sb.append("\n\f\n");
                sb.append(lecteur.getText(doc));
            }
            return sb.toString()
                    .replaceAll("[\\x00-\\x08\\x0B\\x0E-\\x1F]", "")            // caractères de contrôle (refusés par PostgreSQL)
                    .replaceAll("(\\p{L})-\\r?\\n[ \\t]*(\\p{Ll})", "$1$2");     // mots coupés en fin de ligne : « dévelop-pement »
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
