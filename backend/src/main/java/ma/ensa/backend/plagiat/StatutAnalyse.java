package ma.ensa.backend.plagiat;

public enum StatutAnalyse {
    /** Texte extrait, pas encore comparé aux autres rapports. */
    EN_ATTENTE,
    ANALYSE,
    /** PDF scanné (images), protégé ou presque vide : pas assez de texte pour comparer. */
    TEXTE_INSUFFISANT
}
