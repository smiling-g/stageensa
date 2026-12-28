package ma.ensa.backend.assistant;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import ma.ensa.backend.utilisateur.Role;

/**
 * Ajout hors cahier des charges (assistant Nis) : lit la base de connaissances
 * (resources/assistant/connaissances.txt), une fiche par sujet, écrite à partir des règles de gestion.
 */
@Component
public class BaseConnaissances {

    static final String FICHIER = "assistant/connaissances.txt";

    private final List<FicheConnaissance> fiches;

    public BaseConnaissances() {
        try (InputStream in = new ClassPathResource(FICHIER).getInputStream()) {
            this.fiches = lire(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Base de connaissances de Nis introuvable : " + FICHIER, e);
        }
    }

    public List<FicheConnaissance> fiches() {
        return fiches;
    }

    /** Format : « === RÈGLES | PROFILS | Titre » puis le texte ; « # » en début de ligne = commentaire. */
    static List<FicheConnaissance> lire(String contenu) {
        List<FicheConnaissance> liste = new ArrayList<>();
        String[] entete = null;
        StringBuilder texte = new StringBuilder();
        for (String ligne : contenu.split("\\R")) {
            if (ligne.startsWith("#")) continue;
            if (ligne.startsWith("===")) {
                ajouter(liste, entete, texte);
                entete = ligne.substring(3).split("\\|");
                if (entete.length != 3) throw new IllegalStateException("En-tête de fiche invalide : " + ligne);
                texte.setLength(0);
            } else if (entete != null && !ligne.isBlank()) {
                if (!texte.isEmpty()) texte.append('\n');
                texte.append(ligne.trim());
            }
        }
        ajouter(liste, entete, texte);
        return List.copyOf(liste);
    }

    private static void ajouter(List<FicheConnaissance> liste, String[] entete, StringBuilder texte) {
        if (entete == null) return;
        if (texte.isEmpty()) throw new IllegalStateException("Fiche sans texte : " + entete[2].trim());
        liste.add(new FicheConnaissance(entete[0].trim(), profils(entete[1].trim()), entete[2].trim(), texte.toString()));
    }

    private static Set<Role> profils(String valeur) {
        if (valeur.equalsIgnoreCase("TOUS")) return Set.of();
        Set<Role> roles = EnumSet.noneOf(Role.class);
        Arrays.stream(valeur.split(",")).map(String::trim).map(Role::valueOf).forEach(roles::add);
        return Set.copyOf(roles);
    }
}
