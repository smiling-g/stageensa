package ma.ensa.backend.convention.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.soutenance.Mention;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.dto.TuteurDto;

public record ConventionResponse(
        Long id,
        String numero,
        StatutConvention statut,
        LocalDate dateDebut,
        LocalDate dateFin,
        String sujet,
        String missions,
        BigDecimal gratificationMensuelle,
        String motifRefus,
        boolean pdfDisponible,
        boolean versionSigneeDisponible,
        Long candidatureId,
        TypeOffre type,
        String offre,
        String anneeUniversitaire,
        Long etudiantId,
        String etudiant,
        String filiere,
        Long entrepriseId,
        String entreprise,
        TuteurDto tuteur,
        List<AvenantResume> avenants,
        Double noteFinale,
        Boolean admis,
        Mention mention,
        Long encadrantId,
        String encadrant,
        boolean signatureAVerifier,
        String motifRejetSignature,
        boolean evaluee,
        String attestation,
        boolean attestationADelivrer,
        boolean signeeEnLigne,
        List<String> manqueSignatureEnLigne) {

    public record AvenantResume(Long id, LocalDate dateAvenant, String motif, String modification) {
    }

    /** encadrant : enseignant affecté au stage (null si aucun) ; evaluee : le tuteur a déjà évalué le stagiaire ;
     *  attestation : numéro de l'attestation de fin de stage (null si pas encore délivrée) ;
     *  manque : ce que l'entreprise et l'école doivent encore ajouter pour que l'étudiant puisse signer en ligne. */
    public static ConventionResponse de(Convention c, Enseignant encadrant, boolean evaluee, String attestation, List<String> manque) {
        var cand = c.getCandidature();
        var et = cand.getEtudiant();
        var ent = cand.getOffre().getEntreprise();
        return new ConventionResponse(c.getId(), c.getNumero(), c.getStatut(), c.getDateDebut(), c.getDateFin(),
                c.getSujet(), c.getMissions(), c.getGratificationMensuelle(), c.getMotifRefus(),
                c.getPdf() != null, c.getVersionSignee() != null,
                cand.getId(), cand.getOffre().getType(), cand.getOffre().getTitre(), c.getAnneeUniversitaire().getLibelle(),
                et.getId(), et.getNomComplet(), et.getFiliere().getCode(), ent.getId(), ent.getRaisonSociale(),
                c.getTuteur() == null ? null : TuteurDto.de(c.getTuteur()),
                c.getAvenants().stream().map(a -> new AvenantResume(a.getId(), a.getDateAvenant(), a.getMotif(), a.getModification())).toList(),
                c.getNoteFinale(), c.getAdmis(), c.getMention(),
                encadrant == null ? null : encadrant.getId(), encadrant == null ? null : encadrant.getNomComplet(),
                c.signatureAVerifier(), c.getMotifRejetSignature(), evaluee, attestation,
                evaluee && attestation == null && c.getStatut() == StatutConvention.SIGNEE && !c.getAnneeUniversitaire().isCloturee(),
                c.getPdf() != null && c.getVersionSignee() != null && c.getPdf().getId() != null
                        && c.getPdf().getId().equals(c.getVersionSignee().getId()), manque);
    }
}
