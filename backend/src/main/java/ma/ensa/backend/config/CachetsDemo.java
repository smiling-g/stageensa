package ma.ensa.backend.config;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;

import javax.imageio.ImageIO;

import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.utilisateur.Entreprise;

/**
 * Cachets et signatures des entreprises fictives de la démonstration (le cachet porte le mot « DÉMONSTRATION »).
 * Rien n'est inventé pour l'école ni pour les enseignants : ils ajoutent eux-mêmes leurs images dans leur profil.
 */
final class CachetsDemo {

    private static final Color ENCRE = new Color(0x1F, 0x3A, 0x8A);

    private CachetsDemo() {
    }

    static void ajouter(Entreprise e) {
        e.setCachet(new Fichier("cachet.png", "image/png", cachet(e.getRaisonSociale(), e.getVille())));
        e.setSignature(new Fichier("signature.png", "image/png", signature(e.getRaisonSociale())));
    }

    private static byte[] cachet(String nom, String ville) {
        BufferedImage img = new BufferedImage(420, 420, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = pinceau(img);
        g.setStroke(new BasicStroke(9));
        g.drawOval(12, 12, 396, 396);
        g.setStroke(new BasicStroke(3));
        g.drawOval(34, 34, 352, 352);
        centrer(g, "DÉMONSTRATION", 120, 26, 250);
        centrer(g, nom, 222, 52, 320);
        centrer(g, ville == null ? "" : ville, 290, 32, 250);
        g.dispose();
        return png(img);
    }

    private static byte[] signature(String nom) {
        BufferedImage img = new BufferedImage(480, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = pinceau(img);
        g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Random r = new Random(nom.hashCode()); // toujours le même trait pour la même entreprise
        Path2D trait = new Path2D.Double();
        trait.moveTo(30, 130);
        for (int x = 30; x < 380; x += 50) {
            trait.curveTo(x + 10, 20 + r.nextInt(60), x + 45, 30 + r.nextInt(60), x + 30, 110 + r.nextInt(50));
            trait.quadTo(x + 25, 170 + r.nextInt(30), x + 50, 110 + r.nextInt(30));
        }
        trait.quadTo(300, 215, 60, 190);
        g.draw(trait);
        g.dispose();
        return png(img);
    }

    private static Graphics2D pinceau(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(ENCRE);
        return g;
    }

    /** Texte centré, réduit s'il dépasse la largeur permise. */
    private static void centrer(Graphics2D g, String texte, int y, int taille, int largeurMax) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, taille));
        while (taille > 12 && g.getFontMetrics().stringWidth(texte) > largeurMax) g.setFont(g.getFont().deriveFont((float) --taille));
        g.drawString(texte, (420 - g.getFontMetrics().stringWidth(texte)) / 2, y);
    }

    private static byte[] png(BufferedImage img) {
        try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", sortie);
            return sortie.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
