package ma.ensa.backend.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Adresses e-mail des comptes de démonstration. Sans réglage, elles restent fictives.
 * Avec DEMO_BOITES (1 à 3 vraies boîtes séparées par des virgules : étudiants, entreprises, école), chaque compte
 * reçoit un alias qui dit son rôle (coord.iid, entrp.ocp, ens.nom.prenom, nom.prenom pour un étudiant) : tous les e-mails arrivent vraiment. Les boîtes ne sont jamais écrites dans le code.
 * Avec DEMO_PERSONNEL (fichier privé, une ligne « adresse fictive = Nom | Prénom » par personne), les enseignants et
 * coordinateurs prennent les noms de ce fichier ; les autres gardent leur nom inventé. Une ligne
 * « enseignant = Nom | Prénom » ajoute un enseignant de plus.
 */
@Component
@Profile({"local", "demo"})
public class AdressesDemo {

    private final List<String> boites;
    private final Map<String, String[]> personnel = new LinkedHashMap<>();
    private final Map<String, String[]> enseignantsEnPlus = new LinkedHashMap<>();

    AdressesDemo(String boites) {
        this(boites, "");
    }

    @Autowired
    public AdressesDemo(@Value("${stageensa.demo.boites:}") String boites, @Value("${stageensa.demo.personnel:}") String fichierPersonnel) {
        if (!fichierPersonnel.isBlank()) lirePersonnel(Path.of(fichierPersonnel.trim()));
        this.boites = Arrays.stream(boites.split(",")).map(b -> b.trim().toLowerCase()).filter(b -> !b.isEmpty()).toList();
        for (String b : this.boites) {
            if (!b.matches("[^@+\\s]+@[^@\\s]+")) {
                throw new IllegalStateException("DEMO_BOITES : adresse invalide (attendu : nom@domaine, sans « + »)");
            }
        }
    }

    private void lirePersonnel(Path fichier) {
        try {
            for (String brute : Files.readAllLines(fichier, StandardCharsets.UTF_8)) {
                String ligne = brute.replace("\uFEFF", "").trim();
                if (ligne.isEmpty() || ligne.startsWith("#")) continue;
                String[] m = ligne.split("\\s*[=|]\\s*");
                if (m.length != 3 || !(m[0].equals("enseignant") || m[0].endsWith("@ensa.ma")) || m[1].isEmpty() || m[2].isEmpty()) {
                    throw new IllegalStateException("DEMO_PERSONNEL : ligne invalide (attendu : adresse@ensa.ma = Nom | Prénom)");
                }
                String[] p = {m[1], m[2]};
                boolean enPlus = m[0].equals("enseignant");
                String adresse = enPlus ? simple(m[2]) + "." + simple(m[1]) + "@ensa.ma" : m[0];
                if (personnel.putIfAbsent(adresse, p) != null) {
                    throw new IllegalStateException("DEMO_PERSONNEL : personne citée deux fois (" + m[1] + ")");
                }
                if (enPlus) enseignantsEnPlus.put(adresse, p);
            }
        } catch (IOException e) {
            throw new IllegalStateException("DEMO_PERSONNEL : fichier illisible", e);
        }
    }

    /** Nom et prénom de cette personne : ceux du fichier privé s'il la cite, sinon les noms inventés donnés ici. */
    public String[] identite(String fictive, String nom, String prenom) {
        return personnel.getOrDefault(fictive, new String[] {nom, prenom});
    }

    /** Enseignants ajoutés par le fichier privé : adresse fictive, puis nom et prénom. */
    public Map<String, String[]> enseignantsEnPlus() {
        return enseignantsEnPlus;
    }

    public boolean reelles() {
        return !boites.isEmpty();
    }

    /** L'adresse fictive elle-même, ou l'alias de la vraie boîte qui correspond au rôle. */
    public String de(String fictive) {
        if (boites.isEmpty()) return fictive;
        String compte = fictive.substring(0, fictive.indexOf('@'));
        String domaine = fictive.substring(fictive.indexOf('@') + 1);
        int role = domaine.equals("usms.ac.ma") ? 0 : domaine.endsWith("-demo.ma") ? 1 : 2;
        String alias;
        if (role == 0) {
            alias = nomPrenom(compte);
        } else if (role == 1) {
            String societe = domaine.substring(0, domaine.length() - "-demo.ma".length());
            alias = compte.contains(".") ? "tuteur." + societe + "." + nomPrenom(compte) : "entrp." + societe;
        } else if (compte.equals("coordinateur")) {
            alias = "coord.general";
        } else if (compte.startsWith("coord.")) {
            alias = compte;
        } else {
            String[] p = personnel.get(fictive);
            alias = "ens." + (p != null ? simple(p[0]) + "." + simple(p[1]) : compte.equals("enseignant") ? "alami.karim" : nomPrenom(compte));
        }
        String boite = boites.get(Math.min(role, boites.size() - 1));
        int arobase = boite.indexOf('@');
        return boite.substring(0, arobase) + "+" + alias + boite.substring(arobase);
    }

    /** « El Hadfi » devient « elhadfi ». */
    private static String simple(String nom) {
        return Normalizer.normalize(nom, Normalizer.Form.NFD).toLowerCase().replaceAll("[^a-z]", "");
    }

    /** « sara.alaoui » devient « alaoui.sara ». */
    private static String nomPrenom(String compte) {
        int point = compte.indexOf('.');
        return compte.substring(point + 1) + "." + compte.substring(0, point);
    }
}
