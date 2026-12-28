package ma.ensa.backend.assistant;

import java.util.List;

import ma.ensa.backend.assistant.dto.Echange;

/**
 * Ajout hors cahier des charges (assistant Nis) : le modèle de langage qui rédige la réponse (étape « génération » du RAG).
 * Deux implémentations au choix (stageensa.assistant.fournisseur) : GroqModeleLangage (gratuit, par défaut)
 * et ClaudeModeleLangage. Les tests en utilisent une fausse (aucun appel réseau).
 */
public interface ModeleLangage {

    /** Faux si aucune clé n'est configurée ou si elle vient d'être refusée. */
    boolean disponible();

    /** Nom du service affiché à l'utilisateur, à qui la question est envoyée. */
    String service();

    /**
     * @param consignes   instructions fixes de Nis (rôle, ton, limites)
     * @param historique  questions et réponses précédentes de la conversation
     * @param message     fiches retrouvées + données de l'utilisateur + question
     * @return la réponse en français, en texte simple
     * @throws AssistantIndisponibleException si le service ne peut pas répondre
     */
    String repondre(String consignes, List<Echange> historique, String message);
}
