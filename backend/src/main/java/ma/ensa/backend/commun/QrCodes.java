package ma.ensa.backend.commun;

import java.util.Map;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lowagie.text.Image;

/**
 * QR code imprimé sur les PDF officiels. ZXing calcule les cases noires et blanches, puis on en fait
 * une image noir et blanc (1 bit par case) que le PDF agrandit sans flou.
 */
public final class QrCodes {

    private QrCodes() {
    }

    /** Image PDF du QR code qui contient le texte (ici, le lien de vérification), de côté « taille » points. */
    public static Image image(String texte, float taille) {
        BitMatrix cases = matrice(texte);
        int largeur = cases.getWidth();
        int hauteur = cases.getHeight();
        int octetsParLigne = (largeur + 7) / 8;
        byte[] pixels = new byte[octetsParLigne * hauteur];
        for (int y = 0; y < hauteur; y++) {
            for (int x = 0; x < largeur; x++) {
                // Dans une image en niveaux de gris sur 1 bit : 1 = blanc, 0 = noir
                if (!cases.get(x, y)) pixels[y * octetsParLigne + x / 8] |= (byte) (0x80 >> (x % 8));
            }
        }
        try {
            Image img = Image.getInstance(largeur, hauteur, 1, 1, pixels);
            img.scaleAbsolute(taille, taille);
            return img;
        } catch (Exception e) {
            throw new IllegalStateException("QR code impossible à dessiner", e);
        }
    }

    /** Cases du QR code (marge blanche de 2 cases, correction d'erreurs moyenne : lisible même un peu abîmé). */
    public static BitMatrix matrice(String texte) {
        try {
            return new QRCodeWriter().encode(texte, BarcodeFormat.QR_CODE, 0, 0, Map.of(
                    EncodeHintType.MARGIN, 2,
                    EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M,
                    EncodeHintType.CHARACTER_SET, "UTF-8"));
        } catch (WriterException e) {
            throw new IllegalStateException("QR code impossible à calculer", e);
        }
    }
}
