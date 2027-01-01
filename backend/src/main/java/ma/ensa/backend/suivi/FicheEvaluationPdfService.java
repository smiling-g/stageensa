package ma.ensa.backend.suivi;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;

import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.utilisateur.Enseignant;

/** Ajout hors cahier des charges : PDF de la fiche d'évaluation (stagiaire, stage, notes par critère, moyenne, appréciation). */
@Service
public class FicheEvaluationPdfService {

    public byte[] generer(EvaluationTuteur e, Enseignant encadrant, PdfMiseEnPage.Verification verification, PdfMiseEnPage.Signataire pourEntreprise) {
        var c = e.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        var offre = c.getCandidature().getOffre();
        var entreprise = offre.getEntreprise();
        var tuteur = c.getTuteur();
        byte[] logo = entreprise.getLogo() == null ? null : Fichiers.charger(entreprise.getLogo()).getContenu();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document doc = PdfMiseEnPage.ouvrir(sortie, "Fiche d'évaluation - Convention N° " + c.getNumero(), verification);
        PdfMiseEnPage.enteteAvecEntreprise(doc, logo, entreprise.getRaisonSociale());
        PdfMiseEnPage.titre(doc, "FICHE D'ÉVALUATION DU STAGIAIRE", null,
                "Convention n° " + c.getNumero() + " - Année universitaire " + c.getAnneeUniversitaire().getLibelle(), 16);

        List<String[]> infos = new ArrayList<>();
        infos.add(new String[] {"Stagiaire", etudiant.getNomComplet() + " (n° étudiant " + etudiant.getNumeroEtudiant() + ")"});
        infos.add(new String[] {"Formation", etudiant.getLibelleAnnee() + ", filière " + etudiant.getFiliere().getNom()});
        infos.add(new String[] {"Entreprise", entreprise.getRaisonSociale()
                + (offre.getLieu() == null || offre.getLieu().isBlank() ? "" : ", " + offre.getLieu())});
        infos.add(new String[] {"Stage", libelle(offre.getType()) + ", du " + PdfMiseEnPage.dateEnLettres(c.getDateDebut())
                + " au " + PdfMiseEnPage.dateEnLettres(c.getDateFin())});
        infos.add(new String[] {"Sujet", c.getSujet()});
        if (tuteur != null) {
            infos.add(new String[] {"Tuteur en entreprise", tuteur.getNomComplet()
                    + (tuteur.getFonction() == null || tuteur.getFonction().isBlank() ? "" : ", " + tuteur.getFonction())});
        }
        if (encadrant != null) infos.add(new String[] {"Encadrant pédagogique", encadrant.getNomComplet()});
        PdfMiseEnPage.informations(doc, infos);

        PdfMiseEnPage.article(doc, "Évaluation du tuteur");
        List<String[]> notes = e.getNotes().stream().sorted(Comparator.comparing(n -> n.getCritere().getId()))
                .map(n -> new String[] {n.getCritere().getLibelle(), n.getNote() + " / 20"}).toList();
        PdfMiseEnPage.tableauNotes(doc, notes, "Moyenne", String.format(Locale.FRANCE, "%.2f / 20", e.calculerMoyenne()));

        PdfMiseEnPage.article(doc, "Appréciation");
        String appreciation = e.getAppreciation() == null || e.getAppreciation().isBlank() ? "Aucune appréciation écrite." : e.getAppreciation().strip();
        doc.add(PdfMiseEnPage.texte(appreciation));

        doc.add(PdfMiseEnPage.faitA(entreprise.getVille(), e.getDateEvaluation()));
        PdfMiseEnPage.signatures(doc, pourEntreprise);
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
