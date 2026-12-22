package ma.ensa.backend.commun;

/** Action interdite pour cet utilisateur (rôle ou propriété, RG6) : code 403. */
public class AccesRefuseException extends RuntimeException {

    public AccesRefuseException(String message) {
        super(message);
    }
}
