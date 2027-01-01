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
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;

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

    /** Un étudiant qui a signé sa convention en ligne a forcément une signature dans son profil. */
    void ajouter(Etudiant e) {
        if (e.getSignature() == null) e.setSignature(new Fichier("signature.png", "image/png", signature(e.getNomComplet())));
    }

    /** Un membre du jury signe le procès-verbal. Les noms peuvent être réels : le trait inventé est marqué EXEMPLE. */
    void ajouter(Enseignant e) {
        if (e.getSignature() == null) e.setSignature(new Fichier("signature.png", "image/png", signature(e.getNomComplet(), "EXEMPLE")));
    }

    /** Signature faite à la main sur le papier : elle n'est pas dans le profil. */
    byte[] manuscrite(Etudiant e) {
        return signature(e.getNomComplet());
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
        return signature(nom, null);
    }

    private static byte[] signature(String nom, String mention) {
        BufferedImage img = new BufferedImage(480, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = pinceau(img);
        g.setStroke(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Random r = new Random(nom.hashCode()); // toujours le même trait pour le même nom
        // Chacun a la sienne : largeur, hauteur, nombre de boucles et inclinaison changent
        int pas = 34 + r.nextInt(40);
        int fin = 230 + r.nextInt(170);
        int haut = 15 + r.nextInt(45);
        g.rotate((r.nextDouble() - 0.6) * 0.25, 240, 110);
        Path2D trait = new Path2D.Double();
        trait.moveTo(40, 130);
        for (int x = 40; x < fin; x += pas) {
            int sommet = haut + r.nextInt(70);
            trait.curveTo(x + pas * 0.2, sommet, x + pas * 0.9, sommet + 10, x + pas * 0.6, 110 + r.nextInt(50));
            trait.quadTo(x + pas * 0.5, 150 + r.nextInt(40), x + pas, 95 + r.nextInt(45));
        }
        if (r.nextBoolean()) trait.quadTo(fin - 60, 210, 60 + r.nextInt(80), 185);
        else trait.quadTo(fin + 20, 90, Math.min(fin + 70, 450), 120);
        g.draw(trait);
        if (mention != null) {
            g.setTransform(new java.awt.geom.AffineTransform());
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
            g.drawString(mention, 330, 214);
        }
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
