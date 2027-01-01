package ma.ensa.backend.soutenance;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;

import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.utilisateur.SignatureService;

/** F6.5, RG43 : génère le procès-verbal de soutenance (OpenPDF), avec la mise en page commune. */
@Service
public class ProcesVerbalPdfService {

    private final SignatureService signatureService;

    public ProcesVerbalPdfService(SignatureService signatureService) {
        this.signatureService = signatureService;
    }

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH 'h' mm");

    /**
     * @param verification code et lien imprimés dans le QR code (null : pas de cadre d'authenticité)
     * @param dateValidation date de validation du PV (gardée telle quelle si le PDF est régénéré)
     * @param coordinateur coordinateur de la filière, qui valide le PV (sans cachet)
     * @param pourEcole signature du coordinateur général et cachet de l'école (null : tout le monde signe à la main)
     */
    public byte[] generer(Soutenance s, Double moyenneJury, EvaluationTuteur evaluation,
            PdfMiseEnPage.Verification verification, LocalDate dateValidation, Signataire coordinateur, Signataire pourEcole) {
        var c = s.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = PdfMiseEnPage.ouvrir(sortie, "PV · Convention N° " + c.getNumero(), verification);
        PdfMiseEnPage.entete(doc);
        PdfMiseEnPage.titre(doc, "PROCÈS-VERBAL DE SOUTENANCE", "Projet de fin d'études",
                "Année universitaire " + c.getAnneeUniversitaire().getLibelle() + " - Convention n° " + c.getNumero(), 20);

        doc.add(PdfMiseEnPage.texte("Le ", PdfMiseEnPage.dateEnLettres(s.getDateHeure().toLocalDate()) + " à " + s.getDateHeure().format(HEURE),
                ", " + s.getSalle().getNom() + ", s'est tenue la soutenance du projet de fin d'études de :"));
        doc.add(PdfMiseEnPage.personne(etudiant.getNomComplet(), "n° étudiant " + etudiant.getNumeroEtudiant() + ", filière " + etudiant.getFiliere().getNom()));
        doc.add(PdfMiseEnPage.texte("Sujet : ", "« " + c.getSujet() + " »", ", stage effectué dans l'entreprise "
                + c.getCandidature().getOffre().getEntreprise().getRaisonSociale() + "."));

        doc.add(PdfMiseEnPage.texte("Le jury, composé de :"));
        for (MembreJury m : s.getJury().getMembres()) {
            Paragraph ligne = PdfMiseEnPage.texte("-  ", m.getEnseignant().getNomComplet(), ", " + libelle(m.getRole()).toLowerCase()
                    + ", a attribué la note de ", note(m.getNote()) + " / 20", " ;");
            ligne.setIndentationLeft(24);
            ligne.setSpacingAfter(2);
            doc.add(ligne);
        }
        Paragraph moyennes = PdfMiseEnPage.texte("a établi une moyenne de ", note(moyenneJury) + " / 20",
                ". L'évaluation du tuteur en entreprise est de ", note(evaluation.calculerMoyenne()) + " / 20",
                ". La note finale tient compte des deux, selon la pondération fixée par l'école.");
        moyennes.setSpacingBefore(4);
        doc.add(moyennes);

        doc.add(PdfMiseEnPage.texte("Après délibération, le jury déclare le candidat :"));
        doc.add(PdfMiseEnPage.personne(Boolean.TRUE.equals(c.getAdmis()) ? "ADMIS(E)" : "AJOURNÉ(E)",
                "avec la note finale de " + note(c.getNoteFinale()) + " / 20" + (c.getMention() == null ? "" : ", mention " + libelle(c.getMention()))));
        doc.add(PdfMiseEnPage.texte("Procès-verbal validé le " + PdfMiseEnPage.dateEnLettres(dateValidation)
                + ". Les notes sont verrouillées : toute modification exige un déverrouillage motivé par le coordinateur."));

        var membres = s.getJury().getMembres();
        // Les membres du jury, puis le coordinateur de la filière et l'école avec son cachet
        Signataire[] cadres = new Signataire[membres.size()];
        for (int i = 0; i < membres.size(); i++) {
            var m = membres.get(i);
            cadres[i] = pourEcole == null ? Signataire.aLaMain(libelle(m.getRole()), m.getEnseignant().getNomComplet(), false)
                    : signatureService.enseignant(libelle(m.getRole()), m.getEnseignant(), dateValidation);
        }
        PdfMiseEnPage.signatures(doc, cadres);
        PdfMiseEnPage.signatures(doc, coordinateur, pourEcole != null ? pourEcole : signatureService.ecoleALaMain("Pour l'école"));
        doc.close();
        return sortie.toByteArray();
    }

    private static String note(Double n) {
        return n == null ? "-" : String.format(Locale.FRANCE, "%.2f", n);
    }

    private static String libelle(RoleJury r) {
        return switch (r) {
            case PRESIDENT -> "Président";
            case ENCADRANT -> "Encadrant";
            case EXAMINATEUR -> "Examinateur";
        };
    }

    private static String libelle(Mention m) {
        return switch (m) {
            case PASSABLE -> "Passable";
            case ASSEZ_BIEN -> "Assez bien";
            case BIEN -> "Bien";
            case TRES_BIEN -> "Très bien";
        };
    }
}
