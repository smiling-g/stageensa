package ma.ensa.backend.commun;

/** 401 : identifiants incorrects ou jeton absent. */
public class NonAuthentifieException extends RuntimeException {
    public NonAuthentifieException(String message) {
        super(message);
    }
}
