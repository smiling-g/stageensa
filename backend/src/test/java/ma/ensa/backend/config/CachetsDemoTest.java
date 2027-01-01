package ma.ensa.backend.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Entreprise;

class CachetsDemoTest {

    private static Entreprise entreprise(String nom) {
        return new Entreprise("rh@exemple.ma", nom, "Énergie", "Rabat", "Mme Exemple");
    }

    @Test
    void sansDossierUnCachetEtUneSignatureSimples() {
        Entreprise e = entreprise("OCP Demo");
        new CachetsDemo("", "").ajouter(e);
        assertNotNull(e.getCachet());
        assertNotNull(e.getSignature());
        assertNull(e.getLogo());
    }

    @Test
    void lesImagesDuDossierPriveSontUtilisees(@TempDir Path dossier) throws Exception {
        Path d = Files.createDirectory(dossier.resolve("04 Sahara Énergie"));
        for (String sorte : new String[] {"logo", "cachet", "signature"}) {
            ImageIO.write(new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB), "png", d.resolve(sorte + ".png").toFile());
        }
        CachetsDemo cachets = new CachetsDemo(dossier.toString(), "");
        Entreprise sahara = entreprise("Sahara Énergie");
        cachets.ajouter(sahara);
        assertArrayEquals(Files.readAllBytes(d.resolve("logo.png")), sahara.getLogo().getContenu());
        assertArrayEquals(Files.readAllBytes(d.resolve("cachet.png")), sahara.getCachet().getContenu());
        assertArrayEquals(Files.readAllBytes(d.resolve("signature.png")), sahara.getSignature().getContenu());
        // Une entreprise sans sous-dossier garde les images simples
        Entreprise autre = entreprise("Autre");
        cachets.ajouter(autre);
        assertNull(autre.getLogo());
        assertNotNull(autre.getCachet());
    }

    @Test
    void uneMauvaiseImageArreteAvantLeChargement(@TempDir Path dossier) throws Exception {
        assertThrows(IllegalStateException.class, () -> new CachetsDemo(dossier.toString(), ""));
        Files.writeString(Files.createDirectory(dossier.resolve("OCP Demo")).resolve("logo.png"), "pas une image");
        assertThrows(IllegalStateException.class, () -> new CachetsDemo(dossier.toString(), ""));
    }

    @Test
    void lesCoordinateursRecoiventLeursImages(@TempDir Path dossier) throws Exception {
        for (String nom : new String[] {"cachet", "signature-general", "signature-IID"}) {
            ImageIO.write(new BufferedImage(20, 10 + nom.length(), BufferedImage.TYPE_INT_ARGB), "png", dossier.resolve(nom + ".png").toFile());
        }
        CachetsDemo cachets = new CachetsDemo("", dossier.toString());
        Coordinateur general = new Coordinateur("g@exemple.ma", "Nom", "Prénom");
        cachets.ajouter(general);
        assertArrayEquals(Files.readAllBytes(dossier.resolve("signature-general.png")), general.getSignature().getContenu());
        assertArrayEquals(Files.readAllBytes(dossier.resolve("cachet.png")), general.getCachet().getContenu());
        Filiere f = new Filiere();
        f.setCode("IID");
        Coordinateur iid = new Coordinateur("i@exemple.ma", "Nom", "Prénom");
        iid.setFiliere(f);
        cachets.ajouter(iid);
        assertArrayEquals(Files.readAllBytes(dossier.resolve("signature-IID.png")), iid.getSignature().getContenu());
        assertNull(iid.getCachet(), "un coordinateur de filière n'a pas de cachet");
        // Sans dossier, rien n'est inventé pour l'école
        Coordinateur sans = new Coordinateur("s@exemple.ma", "Nom", "Prénom");
        new CachetsDemo("", "").ajouter(sans);
        assertNull(sans.getSignature());
        Files.delete(dossier.resolve("cachet.png"));
        assertThrows(IllegalStateException.class, () -> new CachetsDemo("", dossier.toString()));
    }
}
