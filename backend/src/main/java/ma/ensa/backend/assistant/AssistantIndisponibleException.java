package ma.ensa.backend.assistant;

/** Ajout hors cahier des charges : l'assistant Nis ne peut pas répondre pour l'instant (code 503). */
public class AssistantIndisponibleException extends RuntimeException {

    public AssistantIndisponibleException(String message) {
        super(message);
    }
}
