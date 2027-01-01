package ma.ensa.backend.candidature.dto;

import java.time.LocalDateTime;
import java.util.List;

import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.candidature.TypePiece;
import ma.ensa.backend.offre.TypeOffre;

public record CandidatureResponse(
        Long id,
        LocalDateTime dateCandidature,
        String message,
        StatutCandidature statut,
        String motifRefus,
        LocalDateTime dateAcceptation,
        LocalDateTime dateLimiteConfirmation,
        LocalDateTime dateConfirmation,
        boolean confirmee,
        EtudiantResume etudiant,
        OffreResume offre,
        List<PieceResume> pieces,
        List<EntretienResume> entretiens,
        Integer compatibilite) {

    public record EtudiantResume(Long id, String nomComplet, String numeroEtudiant, String email, String filiere, int anneeEtude) {
    }

    public record OffreResume(Long id, String titre, TypeOffre type, Long entrepriseId, String entreprise, String lieu,
            String anneeUniversitaire) {
    }

    public record PieceResume(Long id, TypePiece type, String nomFichier, long taille) {
    }

    public record EntretienResume(Long id, LocalDateTime dateHeure, String lieu, String lienVisio) {
    }

    /** delaiJours : délai de confirmation (RG22), pour afficher la date limite à l'étudiant. */
    public static CandidatureResponse de(Candidature c, int delaiJours) {
        var e = c.getEtudiant();
        var o = c.getOffre();
        return new CandidatureResponse(c.getId(), c.getDateCandidature(), c.getMessage(), c.getStatut(), c.getMotifRefus(),
                c.getDateAcceptation(),
                c.getDateAcceptation() == null ? null : c.getDateAcceptation().plusDays(delaiJours),
                c.getDateConfirmation(), c.estConfirmee(),
                new EtudiantResume(e.getId(), e.getNomComplet(), e.getNumeroEtudiant(), e.getEmail(),
                        e.getFiliere().getCode(), e.getFiliere().anneeDuCycle(e.getAnneeEtude())),
                new OffreResume(o.getId(), o.getTitre(), o.getType(), o.getEntreprise().getId(),
                        o.getEntreprise().getRaisonSociale(), o.getLieu(), o.getAnneeUniversitaire().getLibelle()),
                c.getPieces().stream().map(p -> new PieceResume(p.getId(), p.getType(), p.getNomFichier(),
                        p.getTailleFichier() != null ? p.getTailleFichier() : p.getFichier().getTaille())).toList(),
                c.getEntretiens().stream().map(en -> new EntretienResume(en.getId(), en.getDateHeure(), en.getLieu(), en.getLienVisio())).toList(),
                // Valeur ajoutée : compétences de l'étudiant comparées à celles de l'offre
                ma.ensa.backend.commun.Compatibilite.taux(e.getCompetences(), o.getCompetences()));
    }
}
