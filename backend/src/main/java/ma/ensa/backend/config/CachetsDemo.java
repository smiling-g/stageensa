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
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Entreprise;

/**
 * Logos, cachets et signatures des entreprises fictives de la démonstration (le cachet porte le mot « DÉMONSTRATION »).
 * Avec DEMO_IMAGES (dossier privé, un sous-dossier par entreprise : « 01 OCP Demo » avec logo.png, cachet.png et
 * signature.png), ces images sont utilisées. Sinon un cachet et une signature simples sont dessinés ici.
 * Avec DEMO_IMAGES_ECOLE (autre dossier privé : cachet.png, signature-general.png, signature-IID.png, signature-GI.png…), les
 * coordinateurs reçoivent aussi leurs images. Sans ce dossier, rien n'est inventé pour l'école : chacun les ajoute dans son profil.
 */
@Component
@Profile({"local", "demo"})
public class CachetsDemo {

    private static final Color ENCRE = new Color(0x1F, 0x3A, 0x8A);

    private static final int TAILLE_MAX = 1024 * 1024; // même limite que dans le profil

    /** « ocp demo/logo » → image. Tout est lu et contrôlé au démarrage, avant d'écrire quoi que ce soit dans la base. */
    private final Map<String, byte[]> images = new HashMap<>();

    /** « cachet », « signature-general », « signature-iid »… → image du dossier de l'école. */
    private final Map<String, byte[]> ecole = new HashMap<>();

    public CachetsDemo(@Value("${stageensa.demo.images:}") String dossier, @Value("${stageensa.demo.images-ecole:}") String dossierEcole) {
        lireEcole(dossierEcole);
        if (dossier.isBlank()) return;
        try (var entreprises = Files.list(Path.of(dossier.trim()))) {
            for (Path d : entreprises.filter(Files::isDirectory).toList()) {
                for (String sorte : List.of("logo", "cachet", "signature")) {
                    Path f = d.resolve(sorte + ".png");
                    if (Files.exists(f)) images.put(cle(d.getFileName().toString().replaceFirst("^\\d+\\s+", ""), sorte), lire(f));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("DEMO_IMAGES : dossier illisible", e);
        }
        if (images.isEmpty()) throw new IllegalStateException("DEMO_IMAGES : aucune image trouvée dans ce dossier");
    }

    private void lireEcole(String dossier) {
        if (dossier.isBlank()) return;
        try (var fichiers = Files.list(Path.of(dossier.trim()))) {
            for (Path f : fichiers.filter(x -> x.getFileName().toString().toLowerCase().matches("cachet\\.png|signature-[a-z]+\\.png")).toList()) {
                ecole.put(f.getFileName().toString().toLowerCase().replace(".png", ""), lire(f));
            }
        } catch (IOException e) {
            throw new IllegalStateException("DEMO_IMAGES_ECOLE : dossier illisible", e);
        }
        if (!ecole.containsKey("cachet") || !ecole.containsKey("signature-general")) {
            throw new IllegalStateException("DEMO_IMAGES_ECOLE : il faut au moins cachet.png et signature-general.png");
        }
    }

    /** Coordinateur général : sa signature et le cachet de l'école. Coordinateur de filière : sa signature seulement. */
    void ajouter(Coordinateur c) {
        boolean general = c.getFiliere() == null;
        byte[] signature = ecole.get("signature-" + (general ? "general" : c.getFiliere().getCode().toLowerCase()));
        if (signature != null) c.setSignature(new Fichier("signature.png", "image/png", signature));
        if (general && ecole.containsKey("cachet")) c.setCachet(new Fichier("cachet.png", "image/png", ecole.get("cachet")));
    }

    void ajouter(Entreprise e) {
        String nom = e.getRaisonSociale();
        byte[] logo = images.get(cle(nom, "logo"));
        byte[] cachet = images.get(cle(nom, "cachet"));
        byte[] signature = images.get(cle(nom, "signature"));
        if (logo != null) e.setLogo(new Fichier("logo.png", "image/png", logo));
        e.setCachet(new Fichier("cachet.png", "image/png", cachet != null ? cachet : cachet(nom, e.getVille())));
        e.setSignature(new Fichier("signature.png", "image/png", signature != null ? signature : signature(nom)));
    }

    private static String cle(String entreprise, String sorte) {
        return Normalizer.normalize(entreprise.trim(), Normalizer.Form.NFC).toLowerCase() + "/" + sorte;
    }

    private static byte[] lire(Path f) throws IOException {
        if (Files.size(f) > TAILLE_MAX || ImageIO.read(f.toFile()) == null) {
            throw new IllegalStateException("Images de démonstration : image illisible ou de plus de 1 Mo (" + f.getFileName() + " de " + f.getParent().getFileName() + ")");
        }
        return Files.readAllBytes(f);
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
