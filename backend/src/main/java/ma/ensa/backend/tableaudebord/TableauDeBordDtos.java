package ma.ensa.backend.tableaudebord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import ma.ensa.backend.commun.MessagesUtilisateur;

/** Réponses des tableaux de bord (F7.2 étudiant, F7.3 coordinateur, plus entreprise et enseignant). */
public final class TableauDeBordDtos {

    private TableauDeBordDtos() {
    }

    public record Libelle(String label, long value) {
    }

    public record Echeance(LocalDate date, String libelle, String type) {
        // « (RG22) » sert à la traçabilité dans le code, pas à l'écran
        public Echeance {
            libelle = MessagesUtilisateur.sansRepere(libelle);
        }
    }

    public record Element(Long id, String titre, String sousTitre, String statut, LocalDate date) {
    }

    // ---------- F7.2 : étudiant ----------
    public record TableauEtudiant(
            long candidaturesActives, int maxActives, Map<String, Long> candidaturesParStatut,
            List<Element> candidaturesEnCours, Element convention, String encadrant,
            List<Echeance> echeances, long notificationsNonLues) {
    }

    // ---------- F7.3 : coordinateur ----------
    public record PlacementFiliere(String code, String nom, long signees, long total, double taux) {
    }

    public record ChargeEncadrant(Long id, String nom, long charge, int max) {
    }

    public record Alerte(String type, String texte, String detail) {
        public Alerte {
            texte = MessagesUtilisateur.sansRepere(texte);
            detail = MessagesUtilisateur.sansRepere(detail);
        }
    }

    public record Activite(String texte, String auteur, LocalDateTime quand) {
    }

    public record TableauCoordinateur(
            Long anneeId, String annee, boolean anneeCloturee, String perimetre,
            Map<String, Long> aTraiter, Map<String, Long> kpis, double tauxPlacement,
            List<PlacementFiliere> placementParFiliere, Map<String, Long> offresParStatut,
            List<Libelle> repartitionSecteur, List<Libelle> repartitionVille,
            Map<String, Long> conventionsParStatut, List<Element> conventionsEnAttente,
            List<ChargeEncadrant> chargeEncadrants, List<Libelle> candidaturesParMois,
            List<Alerte> alertes, List<Activite> activite) {
    }

    // ---------- entreprise et enseignant ----------
    public record TableauEntreprise(String statutCompte, Map<String, Long> offresParStatut,
            Map<String, Long> candidaturesParStatut, long candidaturesANouveau,
            Map<String, Long> conventionsParStatut, long evaluationsAFaire, List<Echeance> echeances) {
    }

    public record TableauEnseignant(long etudiantsEncadres, int maxEncadres, long rapportsSansCommentaire,
            long soutenancesAVenir, long notesASaisir, List<Echeance> echeances) {
    }
}
