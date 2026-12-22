package ma.ensa.backend.transversal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.utilisateur.Utilisateur;

/** RG45 : historise chaque validation ou refus (qui, quand, motif). */
@Service
public class HistoriqueService {

    private final HistoriqueValidationRepository historiqueRepository;

    public HistoriqueService(HistoriqueValidationRepository historiqueRepository) {
        this.historiqueRepository = historiqueRepository;
    }

    @Transactional
    public void enregistrer(Utilisateur auteur, String typeEntite, Long idEntite, Decision decision, String motif) {
        HistoriqueValidation h = new HistoriqueValidation();
        h.setAuteur(auteur);
        h.setTypeEntite(typeEntite);
        h.setIdEntite(idEntite);
        h.setDecision(decision);
        h.setMotif(motif);
        historiqueRepository.save(h);
    }
}
