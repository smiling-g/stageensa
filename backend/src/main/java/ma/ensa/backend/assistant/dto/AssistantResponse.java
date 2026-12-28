package ma.ensa.backend.assistant.dto;

import java.util.List;

/** Réponse de Nis ; sources : titres des fiches utilisées ; ia : faux si c'est la réponse de secours, sans modèle de langage. */
public record AssistantResponse(String reponse, List<String> sources, boolean ia) {
}
