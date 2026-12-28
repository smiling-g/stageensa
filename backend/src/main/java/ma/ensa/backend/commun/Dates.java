package ma.ensa.backend.commun;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Dates écrites à la française dans les messages et les e-mails : « 03/01/2027 », « 03/01/2027 à 10:00 ». */
public final class Dates {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter JOUR_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    private Dates() {
    }

    public static String jour(LocalDate date) {
        return date.format(JOUR);
    }

    public static String jourHeure(LocalDateTime date) {
        return date.format(JOUR_HEURE);
    }
}
