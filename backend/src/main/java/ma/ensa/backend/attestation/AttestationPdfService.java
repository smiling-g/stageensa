package ma.ensa.backend.attestation;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;

import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.utilisateur.Enseignant;

/** Ajout hors cahier des charges : PDF de l'attestation de fin de stage (une page, sans la note du stagiaire). */
@Service
public class AttestationPdfService {

    public byte[] generer(Convention c, String numero, Enseignant encadrant, PdfMiseEnPage.Verification verification, LocalDate date,
            PdfMiseEnPage.Signataire pourEntreprise) {
        var etudiant = c.getCandidature().getEtudiant();
        var offre = c.getCandidature().getOffre();
        var entreprise = offre.getEntreprise();
        var tuteur = c.getTuteur();
        byte[] logo = entreprise.getLogo() == null ? null : Fichiers.charger(entreprise.getLogo()).getContenu();
        boolean responsableConnu = entreprise.getResponsable() != null && !entreprise.getResponsable().isBlank();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = PdfMiseEnPage.ouvrir(sortie, "Attestation N° " + numero, verification);
        PdfMiseEnPage.enteteAvecEntreprise(doc, logo, entreprise.getRaisonSociale());
        PdfMiseEnPage.titre(doc, "ATTESTATION DE FIN DE STAGE", libelle(offre.getType()),
                "N° " + numero + "   ·   Année universitaire " + c.getAnneeUniversitaire().getLibelle());

        doc.add(PdfMiseEnPage.texte("L'entreprise " + entreprise.getRaisonSociale()
                + (responsableConnu ? ", représentée par " + entreprise.getResponsable() : "")
                + ", atteste que " + etudiant.getNomComplet()
                + ", élève ingénieur(e) à l'École Nationale des Sciences Appliquées de Khouribga, a effectué un stage "
                + "en son sein du " + PdfMiseEnPage.date(c.getDateDebut()) + " au " + PdfMiseEnPage.date(c.getDateFin()) + "."));

        PdfMiseEnPage.section(doc, "1", "Le stagiaire");
        doc.add(PdfMiseEnPage.tableau(
                "Étudiant(e)", etudiant.getNomComplet() + " — n° " + etudiant.getNumeroEtudiant(),
                "Filière / année", etudiant.getFiliere().getNom() + " — " + etudiant.getAnneeEtude() + "e année"));

        PdfMiseEnPage.section(doc, "2", "Le stage");
        doc.add(PdfMiseEnPage.tableau(
                "Type de stage", libelle(offre.getType()),
                "Sujet", c.getSujet(),
                "Période", "Du " + PdfMiseEnPage.date(c.getDateDebut()) + " au " + PdfMiseEnPage.date(c.getDateFin()),
                "Lieu", offre.getLieu(),
                "Tuteur en entreprise", tuteur == null ? null : tuteur.getNomComplet()
                        + (tuteur.getFonction() == null || tuteur.getFonction().isBlank() ? "" : ", " + tuteur.getFonction()),
                "Encadrant pédagogique", encadrant == null ? null : encadrant.getNomComplet(),
                "Convention", "N° " + c.getNumero()));
        // Un avenant a pu changer la période, le lieu ou le sujet : l'attestation le rappelle
        if (!c.getAvenants().isEmpty()) {
            doc.add(PdfMiseEnPage.tableau("Avenants", c.getAvenants().stream()
                    .map(a -> PdfMiseEnPage.date(a.getDateAvenant()) + " : " + a.getModification()).collect(Collectors.joining("\n"))));
        }

        doc.add(PdfMiseEnPage.texte("Cette attestation est délivrée à l'intéressé(e) pour servir et valoir ce que de droit."));
        doc.add(PdfMiseEnPage.texte("Fait le " + PdfMiseEnPage.date(date) + ", depuis le compte de l'entreprise sur NIStage ENSAKH."));
        PdfMiseEnPage.signatures(doc, 150, pourEntreprise);
        doc.close();
        return sortie.toByteArray();
    }

    private static String libelle(TypeOffre t) {
        return switch (t) {
            case STAGE_INITIATION -> "Stage d'initiation";
            case STAGE_ETE -> "Stage d'été";
            case PFE -> "Projet de fin d'études";
        };
    }
}
