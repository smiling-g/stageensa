package ma.ensa.backend.transversal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Aucun e-mail n'est envoyé aux adresses inventées des comptes de démonstration (elles reviendraient en erreur). */
class AdresseFictiveTest {

    @Test
    void adressesDeDemonstrationIgnorees() {
        assertTrue(EmailService.adresseFictive("hamza.tahiri@etu.stageensa-demo.test"));
        assertTrue(EmailService.adresseFictive("rh@ocp.stageensa-demo.test"));
        assertTrue(EmailService.adresseFictive("rh@ocp-demo.ma"));
        assertTrue(EmailService.adresseFictive("x@example.com"));
        assertTrue(EmailService.adresseFictive("pas-une-adresse"));
        assertTrue(EmailService.adresseFictive(null));
    }

    @Test
    void vraiesAdressesEnvoyees() {
        assertFalse(EmailService.adresseFictive("prenom.nom@gmail.com"));
        assertFalse(EmailService.adresseFictive("sara.alaoui@usms.ac.ma"));
        assertFalse(EmailService.adresseFictive("contact@ensa.ma"));
    }
}
