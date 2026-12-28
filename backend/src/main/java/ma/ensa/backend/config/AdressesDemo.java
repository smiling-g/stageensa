package ma.ensa.backend.config;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Adresses e-mail des comptes de démonstration. Sans réglage, elles restent fictives.
 * Avec DEMO_BOITES (1 à 3 vraies boîtes séparées par des virgules : étudiants, entreprises, école), chaque compte
 * reçoit un alias qui dit son rôle (coord.iid, entreprise.ocp, ens.nom.prenom, nom.prenom pour un étudiant) : tous les e-mails arrivent vraiment. Les boîtes ne sont jamais écrites dans le code.
 */
@Component
@Profile({"local", "demo"})
public class AdressesDemo {

    private final List<String> boites;

    public AdressesDemo(@Value("${stageensa.demo.boites:}") String boites) {
        this.boites = Arrays.stream(boites.split(",")).map(b -> b.trim().toLowerCase()).filter(b -> !b.isEmpty()).toList();
        for (String b : this.boites) {
            if (!b.matches("[^@+\\s]+@[^@\\s]+")) {
                throw new IllegalStateException("DEMO_BOITES : adresse invalide (attendu : nom@domaine, sans « + »)");
            }
        }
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
            alias = compte.contains(".") ? "tuteur." + societe + "." + nomPrenom(compte) : "entreprise." + societe;
        } else if (compte.equals("coordinateur")) {
            alias = "coord.general";
        } else if (compte.startsWith("coord.")) {
            alias = compte;
        } else {
            alias = "ens." + (compte.equals("enseignant") ? "alami.karim" : nomPrenom(compte));
        }
        String boite = boites.get(Math.min(role, boites.size() - 1));
        int arobase = boite.indexOf('@');
        return boite.substring(0, arobase) + "+" + alias + boite.substring(arobase);
    }

    /** « sara.alaoui » devient « alaoui.sara ». */
    private static String nomPrenom(String compte) {
        int point = compte.indexOf('.');
        return compte.substring(point + 1) + "." + compte.substring(0, point);
    }
}
