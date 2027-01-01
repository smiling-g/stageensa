package ma.ensa.backend.compte.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import ma.ensa.backend.compte.EtudiantReference;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.StatutCompteEntreprise;
import ma.ensa.backend.utilisateur.Utilisateur;

/** DTO du module 1 (comptes, profils et sécurité), regroupés dans un seul fichier. */
public final class CompteDtos {

    private CompteDtos() {
    }

    public record ConnexionRequest(@NotBlank @Email String email, @NotBlank String motDePasse, Role role) {
    }

    public record ConnexionResponse(String token, long expireDansSecondes, UtilisateurResponse utilisateur) {
    }

    public record VerifierEtudiantRequest(@NotBlank String numeroEtudiant, @NotBlank @Email String email) {
    }

    public record InscriptionEtudiantRequest(@NotBlank String numeroEtudiant, @NotBlank @Email String email,
            @NotBlank @Size(min = 8, message = "doit contenir au moins 8 caractères") String motDePasse) {
    }

    public record InscriptionEntrepriseRequest(@NotBlank @Email String email,
            @NotBlank @Size(min = 8, message = "doit contenir au moins 8 caractères") String motDePasse,
            @NotBlank String raisonSociale, @NotBlank String secteur, @NotBlank String ville, @NotBlank String responsable) {
    }

    /** F1.3 : compte enseignant ou coordinateur créé par un coordinateur, avec un mot de passe provisoire. */
    public record CompteRequest(@NotBlank @Email String email, @NotBlank String nom, @NotBlank String prenom,
            @NotBlank @Size(min = 8, message = "doit contenir au moins 8 caractères") String motDePasse, Long filiereId) {
    }

    public record ProfilEtudiantRequest(List<Long> competenceIds, List<String> competencesAjoutees, String liensProfessionnels) {
    }

    public record ProfilEntrepriseRequest(@NotBlank String raisonSociale, @NotBlank String secteur, @NotBlank String ville,
            @NotBlank String responsable) {
    }

    public record MotDePasseRequest(@NotBlank String ancien,
            @NotBlank @Size(min = 8, message = "doit contenir au moins 8 caractères") String nouveau) {
    }

    // Dans les échanges avec le site, anneeEtude est l'année du cycle ingénieur : 1, 2 ou 3.

    /** F1.1 : ajout ou correction d'un étudiant de la liste de l'école, sans passer par un CSV. */
    public record ReferenceRequest(@NotBlank String numeroEtudiant, @NotBlank String nom, @NotBlank String prenom,
            @NotBlank @Email String email, @NotBlank String filiere, @jakarta.validation.constraints.Min(1) int anneeEtude) {
    }

    public record ImportResponse(int ajoutes, int misAJour, List<String> erreurs) {
    }

    public record ReferenceResponse(Long id, String numeroEtudiant, String nom, String prenom, String email, String filiere,
            String filiereNom, int anneeEtude, boolean derniereAnnee, boolean compteCree) {
        public static ReferenceResponse de(EtudiantReference r, boolean compteCree) {
            return new ReferenceResponse(r.getId(), r.getNumeroEtudiant(), r.getNom(), r.getPrenom(), r.getEmail(),
                    r.getFiliere().getCode(), r.getFiliere().getNom(), r.getFiliere().anneeDuCycle(r.getAnneeEtude()),
                    r.getAnneeEtude() >= r.getFiliere().getNombreAnnees(), compteCree);
        }
    }

    /** Vue d'un compte ; les champs propres aux autres rôles valent null. */
    public record UtilisateurResponse(Long id, String email, Role role, boolean actif, String nomComplet,
            LocalDateTime dateCreation,
            String numeroEtudiant, String nom, String prenom, String filiere, Integer anneeEtude, Boolean derniereAnnee,
            List<String> competences, List<Long> competenceIds, String liensProfessionnels, Boolean cvDisponible,
            String raisonSociale, String secteur, String ville, String responsable, StatutCompteEntreprise statutCompte,
            Boolean logoDisponible, ma.ensa.backend.offre.TypeOffre typeDeStage,
            boolean signatureDisponible, boolean cachetDisponible) {

        public static UtilisateurResponse de(Utilisateur u) {
            String numero = null, nom = null, prenom = null, filiere = null, liens = null;
            String rs = null, secteur = null, ville = null, resp = null;
            Integer annee = null;
            Boolean derniere = null, cv = null, logo = null;
            List<String> comp = null;
            List<Long> compIds = null;
            StatutCompteEntreprise statut = null;
            ma.ensa.backend.offre.TypeOffre typeDeStage = null;
            if (u instanceof Etudiant e) {
                numero = e.getNumeroEtudiant();
                nom = e.getNom();
                prenom = e.getPrenom();
                filiere = e.getFiliere().getCode();
                annee = e.getFiliere().anneeDuCycle(e.getAnneeEtude());
                derniere = e.estEnDerniereAnnee();
                // Même ordre dans les deux listes : le formulaire associe chaque nom à son identifiant
                var triees = e.getCompetences().stream().sorted(java.util.Comparator.comparing(c -> c.getNom())).toList();
                comp = triees.stream().map(c -> c.getNom()).toList();
                compIds = triees.stream().map(c -> c.getId()).toList();
                liens = e.getLiensProfessionnels();
                cv = e.getCv() != null;
                typeDeStage = e.typeDeStage();
            } else if (u instanceof Entreprise en) {
                rs = en.getRaisonSociale();
                secteur = en.getSecteur();
                ville = en.getVille();
                resp = en.getResponsable();
                statut = en.getStatutCompte();
                logo = en.getLogo() != null;
            } else if (u instanceof Coordinateur c && c.getFiliere() != null) {
                filiere = c.getFiliere().getCode();
            }
            return new UtilisateurResponse(u.getId(), u.getEmail(), u.getRole(), u.isActif(), u.getNomComplet(),
                    u.getDateCreation(), numero, nom, prenom, filiere, annee, derniere, comp, compIds, liens, cv,
                    rs, secteur, ville, resp, statut, logo, typeDeStage, u.getSignature() != null, u.getCachet() != null);
        }
    }

    public record ParametreResponse(String cle, String valeur, String description) {
    }

    public record ParametreRequest(@NotBlank String valeur) {
    }

    /** Mot de passe oublié (valeur ajoutée). */
    public record MotDePasseOublieRequest(@NotBlank @Email String email) {
    }

    public record ReinitialisationRequest(@NotBlank String jeton,
            @NotBlank @Size(min = 8, message = "doit contenir au moins 8 caractères") String motDePasse) {
    }
}
