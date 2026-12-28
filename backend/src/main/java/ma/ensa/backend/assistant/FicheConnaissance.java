package ma.ensa.backend.assistant;

import java.util.Set;

import ma.ensa.backend.utilisateur.Role;

/**
 * Ajout hors cahier des charges (assistant Nis) : une fiche de la base de connaissances.
 * regles : les règles de gestion qu'elle résume (pour le rapport, jamais montrées à l'utilisateur) ;
 * profils : les rôles concernés (vide = tous les rôles).
 */
public record FicheConnaissance(String regles, Set<Role> profils, String titre, String texte) {

    public boolean concerne(Role role) {
        return profils.isEmpty() || profils.contains(role);
    }
}
