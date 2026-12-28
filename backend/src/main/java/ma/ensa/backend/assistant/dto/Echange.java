package ma.ensa.backend.assistant.dto;

/** Une question posée à Nis et sa réponse (historique de la conversation, gardé par le navigateur). */
public record Echange(String question, String reponse) {
}
