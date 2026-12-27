package ma.ensa.backend.plagiat;

/** Événement publié au dépôt d'un rapport final : l'analyse anti-plagiat se lance une fois le dépôt enregistré. */
public record RapportFinalDepose(Long rapportId) {
}
