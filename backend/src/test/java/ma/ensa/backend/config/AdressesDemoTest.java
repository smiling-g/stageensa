package ma.ensa.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class AdressesDemoTest {

    @Test
    void sansReglageLesAdressesRestentFictives() {
        assertEquals("rh@ocp-demo.ma", new AdressesDemo("").de("rh@ocp-demo.ma"));
    }

    @Test
    void uneSeuleBoiteSuffitPourTousLesRoles() {
        AdressesDemo a = new AdressesDemo("boite@example.com");
        assertEquals("boite+alaoui.sara@example.com", a.de("sara.alaoui@usms.ac.ma"));
        assertEquals("boite+entreprise.ocp@example.com", a.de("rh@ocp-demo.ma"));
        assertEquals("boite+tuteur.ocp.ouazzani.rachid@example.com", a.de("rachid.ouazzani@ocp-demo.ma"));
        assertEquals("boite+coord.general@example.com", a.de("coordinateur@ensa.ma"));
        assertEquals("boite+ens.bennani.nadia@example.com", a.de("nadia.bennani@ensa.ma"));
        assertEquals("boite+coord.iid@example.com", a.de("coord.iid@ensa.ma"));
    }

    @Test
    void troisBoitesUneParGroupe() {
        AdressesDemo a = new AdressesDemo("e@example.com, s@example.com, p@example.com");
        assertEquals("e+alaoui.sara@example.com", a.de("sara.alaoui@usms.ac.ma"));
        assertEquals("s+entreprise.ocp@example.com", a.de("rh@ocp-demo.ma"));
        assertEquals("p+ens.alami.karim@example.com", a.de("enseignant@ensa.ma"));
        assertThrows(IllegalStateException.class, () -> new AdressesDemo("pas-une-adresse"));
    }
}
