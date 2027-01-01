package ma.ensa.backend.offre;

/**
 * Chaque type de stage correspond à une année du cycle ingénieur (RG16 renforcée) :
 * initiation en 1re année du cycle (3e année), été en 2e (4e année), PFE en dernière année (5e année).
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
