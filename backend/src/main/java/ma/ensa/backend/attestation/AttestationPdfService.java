package ma.ensa.backend.attestation;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
        PdfMiseEnPage.enteteEntreprise(doc, logo, entreprise.getRaisonSociale(),
                Stream.of(entreprise.getSecteur(), entreprise.getVille()).filter(v -> v != null && !v.isBlank()).collect(Collectors.joining(" - ")));
        PdfMiseEnPage.titre(doc, "ATTESTATION DE FIN DE STAGE", null,
                "N° " + numero + " - Année universitaire " + c.getAnneeUniversitaire().getLibelle(), 34);

        doc.add(PdfMiseEnPage.texte("Je soussigné(e), ", responsableConnu ? entreprise.getResponsable() : "le responsable",
                ", représentant l'entreprise ", entreprise.getRaisonSociale(), ", atteste que :"));
        doc.add(PdfMiseEnPage.personne(etudiant.getNomComplet(), "élève ingénieur(e) en " + etudiant.getLibelleAnnee() + ", filière "
                + etudiant.getFiliere().getNom() + ",\nà l'École Nationale des Sciences Appliquées de Khouribga (n° étudiant "
                + etudiant.getNumeroEtudiant() + "),"));
        doc.add(PdfMiseEnPage.texte("a effectué un " + libelle(offre.getType()) + " au sein de notre entreprise"
                + (offre.getLieu() == null || offre.getLieu().isBlank() ? "" : ", à " + offre.getLieu()) + ", du ",
                PdfMiseEnPage.dateEnLettres(c.getDateDebut()), " au ", PdfMiseEnPage.dateEnLettres(c.getDateFin()), "."));
        doc.add(PdfMiseEnPage.texte("Le stage a porté sur le sujet suivant : ", "« " + c.getSujet() + " »", "."));
        String tuteurNom = tuteur == null ? null : tuteur.getNomComplet()
                + (tuteur.getFonction() == null || tuteur.getFonction().isBlank() ? "" : " (" + tuteur.getFonction() + ")");
        if (tuteurNom != null || encadrant != null) {
            doc.add(PdfMiseEnPage.texte("Il a été encadré par " + Stream.of(
                    tuteurNom == null ? null : tuteurNom + ", tuteur en entreprise",
                    encadrant == null ? null : encadrant.getNomComplet() + ", encadrant pédagogique de l'école")
                    .filter(Objects::nonNull).collect(Collectors.joining(", et par ")) + "."));
        }
        // Un avenant a pu changer la période, le lieu ou le sujet : l'attestation le rappelle
        doc.add(PdfMiseEnPage.texte("Ce stage a fait l'objet de la convention n° " + c.getNumero()
                + (c.getAvenants().isEmpty() ? "." : ", modifiée par avenant : " + c.getAvenants().stream()
                        .map(a -> a.getModification() + " (" + PdfMiseEnPage.date(a.getDateAvenant()) + ")").collect(Collectors.joining(" ; ")))));
        doc.add(PdfMiseEnPage.texte("La présente attestation est délivrée à l'intéressé(e) pour servir et valoir ce que de droit."));
        doc.add(PdfMiseEnPage.faitA(entreprise.getVille(), date));
        PdfMiseEnPage.signatures(doc, pourEntreprise);
        doc.close();
        return sortie.toByteArray();
    }

    private static String libelle(TypeOffre t) {
        return switch (t) {
            case STAGE_INITIATION -> "stage d'initiation";
            case STAGE_ETE -> "stage d'été";
            case PFE -> "stage de projet de fin d'études";
        };
    }
}
