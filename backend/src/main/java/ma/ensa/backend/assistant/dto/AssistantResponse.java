package ma.ensa.backend.assistant.dto;

import java.util.List;

/** Réponse de Nis ; sources : titres des fiches de la base de connaissances utilisées. */
public record AssistantResponse(String reponse, List<String> sources) {
}
