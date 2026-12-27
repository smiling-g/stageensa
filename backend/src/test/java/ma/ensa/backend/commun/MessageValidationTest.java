package ma.ensa.backend.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Les erreurs de saisie s'affichent en français lisible, sans nom technique de champ. */
class MessageValidationTest {

    @Test
    void champTechniqueRenduLisible() {
        assertEquals("Date debut : ne doit pas être nul", GlobalExceptionHandler.lisible("dateDebut", "ne doit pas être nul"));
        assertEquals("Note : doit être positif", GlobalExceptionHandler.lisible("notes[0].note", "doit être positif"));
    }

    @Test
    void messageDejaRedigeGarde() {
        assertEquals("La note doit être comprise entre 0 et 20",
                GlobalExceptionHandler.lisible("note", "La note doit être comprise entre 0 et 20"));
    }
}
