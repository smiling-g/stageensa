package ma.ensa.backend.transversal;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * RG45 : historique des validations et refus (qui, quand, motif).
 * F7.5 : journal des actions importantes (chaque décision y figure aussi).
 */
@Service
public class HistoriqueService {

    private static final Map<String, String> LIBELLES = Map.of(
            "OFFRE", "Offre", "CONVENTION", "Convention", "ENTREPRISE", "Compte entreprise",
            "COMPTE", "Compte", "CANDIDATURE", "Candidature", "PROCES_VERBAL", "Procès-verbal");

    private final HistoriqueValidationRepository historiqueRepository;
    private final JournalActionRepository journalRepository;

    public HistoriqueService(HistoriqueValidationRepository historiqueRepository, JournalActionRepository journalRepository) {
        this.historiqueRepository = historiqueRepository;
        this.journalRepository = journalRepository;
    }

    @Transactional
    public void enregistrer(Utilisateur auteur, String typeEntite, Long idEntite, Decision decision, String motif) {
        HistoriqueValidation h = new HistoriqueValidation();
        h.setAuteur(auteur);
        h.setTypeEntite(typeEntite);
        h.setIdEntite(idEntite);
        h.setDecision(decision);
        h.setMotif(ma.ensa.backend.commun.MessagesUtilisateur.sansRepere(motif));
        historiqueRepository.save(h);
        String libelle = LIBELLES.getOrDefault(typeEntite, typeEntite) + " n° " + idEntite;
        tracer(auteur, decision == Decision.VALIDE ? "Validation" : "Refus",
                libelle + (motif == null || motif.isBlank() ? "" : " : « " + motif + " »"));
    }

    /** F7.5 : ajoute une ligne au journal. auteur null = action du système (tâche planifiée). */
    @Transactional
    public void tracer(Utilisateur auteur, String action, String details) {
        JournalAction j = new JournalAction();
        j.setAuteur(auteur == null ? "Système" : auteur.getNomComplet());
        j.setRoleAuteur(auteur == null ? null : auteur.getRole().name());
        j.setAction(ma.ensa.backend.commun.MessagesUtilisateur.sansRepere(action));
        j.setDetails(ma.ensa.backend.commun.MessagesUtilisateur.sansRepere(details));
        journalRepository.save(j);
    }
}
