package ma.ensa.backend.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.validation.FieldError;

import ma.ensa.backend.tableaudebord.TableauDeBordDtos.Alerte;
import ma.ensa.backend.tableaudebord.TableauDeBordDtos.Echeance;

/** Les messages s'affichent en français lisible, sans nom technique de champ ni repère du cahier des charges. */
class MessageValidationTest {

    private static FieldError erreur(String champ, String code, String message) {
        return new FieldError("requete", champ, null, false, new String[] {code}, null, message);
    }

    @Test
    void champTechniqueRenduLisible() {
        assertEquals("Durée : doit être supérieur ou égal à 1", GlobalExceptionHandler.lisible("dureeMois", "doit être supérieur ou égal à 1"));
        assertEquals("Note : doit être positif", GlobalExceptionHandler.lisible("notes[0].note", "doit être positif"));
        assertEquals("Date limite : doit être une date future", GlobalExceptionHandler.lisible("dateLimite", "doit être une date future"));
    }

    @Test
    void messageDejaRedigeGarde() {
        assertEquals("La note doit être comprise entre 0 et 20",
                GlobalExceptionHandler.lisible("note", "La note doit être comprise entre 0 et 20"));
    }

    @Test
    void champsOubliesDansUneSeulePhrase() {
        assertEquals("À remplir : Date et heure, Examinateur, Président du jury, Salle", GlobalExceptionHandler.resumer(List.of(
                erreur("examinateurId", "NotNull", "ne doit pas être nul"), erreur("dateHeure", "NotNull", "ne doit pas être nul"),
                erreur("presidentId", "NotNull", "ne doit pas être nul"), erreur("salleId", "NotNull", "ne doit pas être nul"))));
        // Un mot de passe vide n'est pas signalé deux fois
        assertEquals("À remplir : Mot de passe ; E-mail : doit être une adresse électronique syntaxiquement correcte",
                GlobalExceptionHandler.resumer(List.of(
                        erreur("motDePasse", "Size", "doit contenir au moins 8 caractères"), erreur("motDePasse", "NotBlank", "ne doit pas être vide"),
                        erreur("email", "Email", "doit être une adresse électronique syntaxiquement correcte"))));
        assertEquals("Saisissez une note", GlobalExceptionHandler.resumer(List.of(erreur("note", "NotNull", "Saisissez une note"))));
        assertEquals("Données invalides", GlobalExceptionHandler.resumer(List.of()));
    }

    @Test
    void memeErreurAfficheeUneSeuleFois() {
        String m = "Chaque note doit être comprise entre 0 et 20";
        assertEquals(m, GlobalExceptionHandler.resumer(List.of(erreur("notes[0].note", "Max", m), erreur("notes[1].note", "Max", m))));
    }

    @Test
    void lesDatesDesMessagesSontEcritesALaFrancaise() {
        assertEquals("03/01/2027", Dates.jour(LocalDate.of(2027, 1, 3)));
        assertEquals("03/01/2027 à 09:30", Dates.jourHeure(LocalDateTime.of(2027, 1, 3, 9, 30)));
    }

    @Test
    void lesTableauxDeBordNAffichentPasLesNumerosDeRegles() {
        assertEquals("Dernier jour pour confirmer : PFE Data",
                new Echeance(LocalDate.now(), "Dernier jour pour confirmer : PFE Data (RG22)", "CONFIRMATION").libelle());
        assertEquals("Début le 03/01/2027", new Alerte("CONVENTION", "Convention non signée", "Début le 03/01/2027 (RG28)").detail());
    }
}
