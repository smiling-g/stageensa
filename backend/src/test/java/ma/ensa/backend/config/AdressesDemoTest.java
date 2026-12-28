package ma.ensa.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AdressesDemoTest {

    @Test
    void sansReglageLesAdressesRestentFictives() {
        assertEquals("rh@ocp-demo.ma", new AdressesDemo("").de("rh@ocp-demo.ma"));
    }

    @Test
    void uneSeuleBoiteSuffitPourTousLesRoles() {
        AdressesDemo a = new AdressesDemo("boite@example.com");
        assertEquals("boite+alaoui.sara@example.com", a.de("sara.alaoui@usms.ac.ma"));
        assertEquals("boite+entrp.ocp@example.com", a.de("rh@ocp-demo.ma"));
        assertEquals("boite+tuteur.ocp.ouazzani.rachid@example.com", a.de("rachid.ouazzani@ocp-demo.ma"));
        assertEquals("boite+coord.general@example.com", a.de("coordinateur@ensa.ma"));
        assertEquals("boite+ens.bennani.nadia@example.com", a.de("nadia.bennani@ensa.ma"));
        assertEquals("boite+coord.iid@example.com", a.de("coord.iid@ensa.ma"));
    }

    @Test
    void leFichierPriveRemplaceSeulementLesPersonnesCitees(@TempDir Path dossier) throws Exception {
        Path f = Files.writeString(dossier.resolve("p.txt"), "# essai\nenseignant@ensa.ma = El Éxemple | Zoé\ncoord.iid@ensa.ma=Modèle|Léa\nenseignant = Er-Essai | Ana\n");
        AdressesDemo a = new AdressesDemo("boite@example.com", f.toString());
        assertEquals("boite+ens.elexemple.zoe@example.com", a.de("enseignant@ensa.ma"));
        assertEquals("boite+coord.iid@example.com", a.de("coord.iid@ensa.ma"));
        assertEquals("Modèle", a.identite("coord.iid@ensa.ma", "Alami", "Hind")[0]);
        assertEquals("Naciri", a.identite("coord.gind@ensa.ma", "Naciri", "Walid")[0]);
        assertEquals(1, a.enseignantsEnPlus().size());
        assertEquals("boite+ens.eressai.ana@example.com", a.de(a.enseignantsEnPlus().keySet().iterator().next()));
        Files.writeString(f, "enseignant = Double | Ana\nenseignant = Double | Ana");
        assertThrows(IllegalStateException.class, () -> new AdressesDemo("", f.toString()));
        Files.writeString(f, "enseignant@ensa.ma = Sans prénom");
        assertThrows(IllegalStateException.class, () -> new AdressesDemo("", f.toString()));
    }

    @Test
    void troisBoitesUneParGroupe() {
        AdressesDemo a = new AdressesDemo("e@example.com, s@example.com, p@example.com");
        assertEquals("e+alaoui.sara@example.com", a.de("sara.alaoui@usms.ac.ma"));
        assertEquals("s+entrp.ocp@example.com", a.de("rh@ocp-demo.ma"));
        assertEquals("p+ens.alami.karim@example.com", a.de("enseignant@ensa.ma"));
        assertThrows(IllegalStateException.class, () -> new AdressesDemo("pas-une-adresse"));
    }
}
