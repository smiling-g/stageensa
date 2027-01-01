package ma.ensa.backend.convention;

import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;

import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.utilisateur.Enseignant;

/**
 * F4.4, RG30 : génère le PDF de la convention à partir de la version validée (OpenPDF).
 * En-tête à trois logos : ENSA Khouribga, NIStage ENSAKH et l'entreprise (son nom si elle n'a pas déposé de logo).
 * En pied de chaque page : le QR code et le code de vérification (ajout hors cahier des charges).
 */
@Service
public class ConventionPdfService {

    /**
     * @param encadrant enseignant choisi à la validation (F5.1)
     * @param coordinateur nom du coordinateur de la filière (null : nom non écrit)
     * @param verification code et lien imprimés dans le QR code (null : pas de cadre d'authenticité)
     * @param dateValidation date de validation par le coordinateur (gardée telle quelle si le PDF est régénéré)
     * @param pourEntreprise signature et cachet électroniques de l'entreprise (null : à signer à la main)
     * @param pourEcole signature du coordinateur qui valide et cachet de l'école (null : à signer à la main)
     */
    public byte[] generer(Convention c, Enseignant encadrant, String coordinateur, PdfMiseEnPage.Verification verification,
            LocalDate dateValidation, Signataire pourEntreprise, Signataire pourEcole) {
        var cand = c.getCandidature();
        var etudiant = cand.getEtudiant();
        var entreprise = cand.getOffre().getEntreprise();
        var tuteur = c.getTuteur();
        byte[] logo = entreprise.getLogo() == null ? null : Fichiers.charger(entreprise.getLogo()).getContenu();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = PdfMiseEnPage.ouvrir(sortie, "Convention N° " + c.getNumero(), verification);
        PdfMiseEnPage.enteteAvecEntreprise(doc, logo, entreprise.getRaisonSociale());
        PdfMiseEnPage.titre(doc, "CONVENTION DE STAGE", libelleType(cand.getOffre().getType()),
                "N° " + c.getNumero() + "   ·   Année universitaire " + c.getAnneeUniversitaire().getLibelle());

        PdfMiseEnPage.section(doc, "1", "Les parties");
        doc.add(PdfMiseEnPage.tableau(
                "Établissement", "École Nationale des Sciences Appliquées de Khouribga, représentée par "
                        + (coordinateur == null ? "le coordinateur de la filière" : coordinateur + ", coordinateur de la filière"),
                "Encadrant pédagogique", encadrant == null ? "-" : encadrant.getNomComplet(),
                "Entreprise", entreprise.getRaisonSociale() + " — " + val(entreprise.getSecteur()) + ", " + val(entreprise.getVille()),
                "Responsable", val(entreprise.getResponsable()),
                "Tuteur en entreprise", tuteur == null ? "-" : tuteur.getNomComplet() + ", " + val(tuteur.getFonction())
                        + " (" + val(tuteur.getEmail()) + ")",
                "Étudiant(e)", etudiant.getNomComplet() + " — n° " + etudiant.getNumeroEtudiant(),
                "Filière / année", etudiant.getFiliere().getNom() + " — " + etudiant.getAnneeEtude() + "e année"));

        PdfMiseEnPage.section(doc, "2", "Objet du stage");
        doc.add(PdfMiseEnPage.tableau(
                "Sujet", val(c.getSujet()),
                "Missions", val(c.getMissions())));

        PdfMiseEnPage.section(doc, "3", "Période, lieu et gratification");
        String gratification = c.getGratificationMensuelle() == null ? "Aucune gratification prévue"
                : NumberFormat.getNumberInstance(Locale.FRANCE).format(c.getGratificationMensuelle()) + " MAD par mois";
        doc.add(PdfMiseEnPage.tableau(
                "Période", "Du " + PdfMiseEnPage.date(c.getDateDebut()) + " au " + PdfMiseEnPage.date(c.getDateFin()),
                "Lieu", val(cand.getOffre().getLieu()),
                "Gratification", gratification));

        PdfMiseEnPage.section(doc, "4", "Engagements");
        doc.add(PdfMiseEnPage.texte("L'entreprise s'engage à confier au stagiaire des missions en rapport avec sa formation "
                + "et à désigner un tuteur chargé de l'accompagner. L'étudiant(e) s'engage à respecter le règlement intérieur "
                + "de l'entreprise et à déposer des rapports d'avancement réguliers sur la plateforme NIStage ENSAKH. "
                + "Toute modification de la présente convention après signature fait l'objet d'un avenant."));
        doc.add(PdfMiseEnPage.texte("Convention validée par le coordinateur le " + PdfMiseEnPage.date(dateValidation) + "."));

        PdfMiseEnPage.signatures(doc, 94,
                Signataire.aLaMain("L'étudiant(e)", etudiant.getNomComplet(), false),
                pourEntreprise != null ? pourEntreprise : Signataire.aLaMain("L'entreprise", entreprise.getRaisonSociale(), true),
                pourEcole != null ? pourEcole : Signataire.aLaMain("L'établissement", coordinateur == null ? "ENSA Khouribga" : coordinateur, true));
        doc.close();
        return sortie.toByteArray();
    }

    private static String libelleType(TypeOffre type) {
        return switch (type) {
            case STAGE_INITIATION -> "Stage d'initiation";
            case STAGE_ETE -> "Stage d'été";
            case PFE -> "Projet de fin d'études";
        };
    }

    private static String val(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }
}
