package ma.ensa.backend.tableaudebord;

/** Accès de test à la méthode package-private ExportService.cellule. */
public final class ExportServiceAcces {
    private ExportServiceAcces() {
    }

    public static String cellule(Object v) {
        return ExportService.cellule(v);
    }
}
