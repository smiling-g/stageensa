package ma.ensa.backend.convention;

import java.io.ByteArrayOutputStream;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Element;

import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.utilisateur.Coordinateur;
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
     * @param representantEcole nom et fonction de la personne qui représente l'école (le coordinateur général)
     * @param verification code et lien imprimés dans le QR code (null : pas de cadre d'authenticité)
     * @param dateValidation date de validation par le coordinateur de la filière (gardée telle quelle si le PDF est régénéré)
     * @param pourEtudiant signature en ligne de l'étudiant (null : il signe à la main)
     * @param pourEntreprise signature et cachet électroniques de l'entreprise (null : à signer à la main)
     * @param coordinateur coordinateur de la filière, qui a validé (sans cachet)
     * @param pourEcole signature du coordinateur général et cachet de l'école (null : à signer à la main)
     */
    public byte[] generer(Convention c, Enseignant encadrant, String representantEcole, PdfMiseEnPage.Verification verification,
            LocalDate dateValidation, Signataire pourEtudiant, Signataire pourEntreprise, Signataire coordinateur, Signataire pourEcole) {
        var cand = c.getCandidature();
        var etudiant = cand.getEtudiant();
        var entreprise = cand.getOffre().getEntreprise();
        var tuteur = c.getTuteur();
        byte[] logo = entreprise.getLogo() == null ? null : Fichiers.charger(entreprise.getLogo()).getContenu();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = PdfMiseEnPage.ouvrir(sortie, "Convention N° " + c.getNumero(), verification);
        PdfMiseEnPage.enteteAvecEntreprise(doc, logo, entreprise.getRaisonSociale());
        PdfMiseEnPage.titre(doc, "CONVENTION DE STAGE", libelleType(cand.getOffre().getType()),
                "N° " + c.getNumero() + " - Année universitaire " + c.getAnneeUniversitaire().getLibelle(), 12);

        doc.add(PdfMiseEnPage.texte("Entre les soussignés :"));
        doc.add(PdfMiseEnPage.texte("", "L'École Nationale des Sciences Appliquées de Khouribga", ", représentée par "
                + representantEcole + ", d'une part ;"));
        doc.add(PdfMiseEnPage.texte("", "L'entreprise " + entreprise.getRaisonSociale(), suite(entreprise.getSecteur()) + suite(entreprise.getVille())
                + (vide(entreprise.getResponsable()) ? "" : ", représentée par " + entreprise.getResponsable()) + ", d'autre part ;"));
        doc.add(PdfMiseEnPage.texte("Et ", etudiant.getNomComplet(), ", élève ingénieur(e) en " + etudiant.getLibelleAnnee() + ", filière "
                + etudiant.getFiliere().getNom() + " (n° étudiant " + etudiant.getNumeroEtudiant() + "), désigné(e) ci-après « le stagiaire »."));
        doc.add(PdfMiseEnPage.texte("Il a été convenu ce qui suit :"));

        PdfMiseEnPage.article(doc, "Article 1 : Objet du stage");
        doc.add(PdfMiseEnPage.texte("Le stage porte sur le sujet « ", val(c.getSujet()), " ». Missions confiées au stagiaire : " + val(c.getMissions())));

        PdfMiseEnPage.article(doc, "Article 2 : Durée et lieu");
        doc.add(PdfMiseEnPage.texte("Le stage se déroule du ", PdfMiseEnPage.dateEnLettres(c.getDateDebut()), " au ",
                PdfMiseEnPage.dateEnLettres(c.getDateFin()), vide(cand.getOffre().getLieu()) ? "." : ", à " + cand.getOffre().getLieu() + "."));

        PdfMiseEnPage.article(doc, "Article 3 : Encadrement");
        var encadrement = PdfMiseEnPage.texte("Dans l'entreprise, le stagiaire est suivi par ", tuteur == null ? "-" : tuteur.getNomComplet(),
                tuteur == null ? "" : suite(tuteur.getFonction()) + (vide(tuteur.getEmail()) ? "" : " (" + tuteur.getEmail() + ")"),
                "", ". Son encadrant pédagogique à l'école est ", encadrant == null ? "-" : encadrant.getNomComplet(), ".");
        encadrement.setAlignment(Element.ALIGN_LEFT); // justifiée, la ligne avant une longue adresse e-mail serait étirée
        doc.add(encadrement);

        PdfMiseEnPage.article(doc, "Article 4 : Gratification");
        doc.add(c.getGratificationMensuelle() == null ? PdfMiseEnPage.texte("Aucune gratification n'est prévue.")
                : PdfMiseEnPage.texte("L'entreprise verse au stagiaire une gratification de ",
                        NumberFormat.getNumberInstance(Locale.FRANCE).format(c.getGratificationMensuelle()).replace('\u202F', '\u00A0') + " MAD par mois", "."));

        PdfMiseEnPage.article(doc, "Article 5 : Engagements");
        doc.add(PdfMiseEnPage.texte("L'entreprise s'engage à confier au stagiaire des missions en rapport avec sa formation "
                + "et à désigner un tuteur chargé de l'accompagner. Le stagiaire s'engage à respecter le règlement intérieur "
                + "de l'entreprise et à déposer des rapports d'avancement réguliers sur la plateforme NIStage ENSAKH."));

        PdfMiseEnPage.article(doc, "Article 6 : Modification");
        doc.add(PdfMiseEnPage.texte("Toute modification de la présente convention après signature fait l'objet d'un avenant."));
        doc.add(PdfMiseEnPage.texte("Convention validée par " + validePar(c.getValidateur()) + " le " + PdfMiseEnPage.dateEnLettres(dateValidation) + "."));

        PdfMiseEnPage.signatures(doc,
                pourEtudiant != null ? pourEtudiant : Signataire.aLaMain("Le stagiaire", etudiant.getNomComplet(), false),
                pourEntreprise != null ? pourEntreprise : Signataire.aLaMain("Pour l'entreprise", entreprise.getRaisonSociale(), true),
                coordinateur != null ? coordinateur : Signataire.aLaMain("Coordinateur de filière", "", false),
                pourEcole != null ? pourEcole : Signataire.aLaMain("Pour l'école", nomSeul(representantEcole), true));
        doc.close();
        return sortie.toByteArray();
    }

    /** « Prénom Nom, fonction » du coordinateur général, qui représente l'école. */
    public static String representant(Coordinateur general) {
        return general == null ? "le coordinateur général des stages" : general.getNomComplet() + ", coordinateur général des stages";
    }

    /** Celui qui a décidé : le coordinateur de la filière. */
    private static String validePar(Coordinateur c) {
        if (c == null) return "le coordinateur de la filière";
        return c.getNomComplet() + (c.getFiliere() == null ? ", coordinateur général des stages," : ", coordinateur de la filière,");
    }

    /** « Prénom Nom, fonction » : sous la signature, le nom suffit. */
    private static String nomSeul(String representant) {
        int v = representant.indexOf(',');
        return v < 0 ? "ENSA Khouribga" : representant.substring(0, v);
    }

    private static String libelleType(TypeOffre type) {
        return switch (type) {
            case STAGE_INITIATION -> "Stage d'initiation";
            case STAGE_ETE -> "Stage d'été";
            case PFE -> "Projet de fin d'études";
        };
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }

    private static String val(String s) {
        return vide(s) ? "-" : s;
    }

    /** « , valeur », ou rien si elle n'est pas renseignée. */
    private static String suite(String s) {
        return vide(s) ? "" : ", " + s;
    }
}
