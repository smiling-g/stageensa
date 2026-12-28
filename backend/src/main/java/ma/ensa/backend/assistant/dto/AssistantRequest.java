package ma.ensa.backend.assistant.dto;

import java.util.List;

/** Question posée à Nis, avec les échanges précédents de la conversation (facultatifs). */
public record AssistantRequest(String question, List<Echange> historique) {
}
