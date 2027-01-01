package ma.ensa.backend.offre;

/**
 * Chaque type de stage correspond à une année du cycle ingénieur (RG16 renforcée) :
 * initiation en première année, été en deuxième année, PFE en troisième et dernière année.
 */
public enum TypeOffre {
    STAGE_INITIATION(2),
    STAGE_ETE(1),
    PFE(0);

    private final int anneesAvantLaFin;

    TypeOffre(int anneesAvantLaFin) {
        this.anneesAvantLaFin = anneesAvantLaFin;
    }

    /** Nombre d'années d'études qui restent après celle où l'on fait ce stage. */
    public int getAnneesAvantLaFin() {
        return anneesAvantLaFin;
    }
}
