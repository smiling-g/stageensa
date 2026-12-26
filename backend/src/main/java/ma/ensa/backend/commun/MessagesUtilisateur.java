package ma.ensa.backend.commun;

import java.util.regex.Pattern;

/**
 * Les messages montrés aux utilisateurs restent une simple phrase : on retire les repères du cahier des charges
 * comme « (RG17) » ou « (F2.3) ». Ces repères restent dans le code (commentaires et exceptions) pour la traçabilité.
 */
public final class MessagesUtilisateur {

    private static final Pattern REPERE = Pattern.compile("\\s*\\((?:RG|F)\\d[^)]*\\)");

    private MessagesUtilisateur() {
    }

    public static String sansRepere(String message) {
        if (message == null) return null;
        return REPERE.matcher(message).replaceAll("").replaceAll("\\s+([.,])", "$1").replaceAll(" {2,}", " ").trim();
    }
}
