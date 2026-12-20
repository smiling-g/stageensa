package ma.ensa.backend.commun;

public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}