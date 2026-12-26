package ma.ensa.backend.offre.dto;

/** Valeur ajoutée : une offre recommandée à l'étudiant, avec son taux de compatibilité (en %). */
public record RecommandationResponse(OffreResponse offre, int compatibilite) {
}
