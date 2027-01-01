package ma.ensa.backend.authenticite;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.attestation.Attestation;
import ma.ensa.backend.attestation.AttestationRepository;
import ma.ensa.backend.authenticite.dto.VerificationResponse;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.PdfMiseEnPage;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.soutenance.Mention;
import ma.ensa.backend.soutenance.ProcesVerbal;
import ma.ensa.backend.soutenance.ProcesVerbalRepository;
import ma.ensa.backend.soutenance.Soutenance;
import ma.ensa.backend.soutenance.SoutenanceRepository;
import ma.ensa.backend.suivi.EvaluationTuteurRepository;
import ma.ensa.backend.suivi.FicheEvaluation;
import ma.ensa.backend.suivi.FicheEvaluationRepository;
import ma.ensa.backend.utilisateur.Etudiant;

/**
 * Ajout hors cahier des charges : documents officiels vérifiables.
 * - À l'émission d'un PDF (convention validée, PV validé) : code secret + QR code imprimés, empreinte SHA-256 gardée.
 * - Page publique : on retrouve le document par son code (QR code scanné) ou par son empreinte (PDF déposé).
 */
@Service
public class AuthenticiteService {

    // Sans 0/O, 1/I/L : impossible de confondre deux caractères en recopiant le code
    private static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LONGUEUR_CODE = 12;

    private final DocumentOfficielRepository documentRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final ProcesVerbalRepository pvRepository;
    private final AttestationRepository attestationRepository;
    private final FicheEvaluationRepository ficheRepository;
    private final EvaluationTuteurRepository evaluationRepository;
    private final String siteUrl;
    private final SecureRandom hasard = new SecureRandom();

    public AuthenticiteService(DocumentOfficielRepository documentRepository, SoutenanceRepository soutenanceRepository,
            ProcesVerbalRepository pvRepository, AttestationRepository attestationRepository,
            FicheEvaluationRepository ficheRepository, EvaluationTuteurRepository evaluationRepository,
            @Value("${stageensa.site.url}") String siteUrl) {
        this.documentRepository = documentRepository;
        this.soutenanceRepository = soutenanceRepository;
        this.pvRepository = pvRepository;
        this.attestationRepository = attestationRepository;
        this.ficheRepository = ficheRepository;
        this.evaluationRepository = evaluationRepository;
        this.siteUrl = siteUrl.replaceAll("/+$", "");
    }

    // ===================== Émission des documents =====================

    /** Nouveau code (unique) et lien de vérification, à imprimer dans le PDF avant de calculer son empreinte. */
    public PdfMiseEnPage.Verification nouvelleVerification() {
        String code;
        do {
            StringBuilder sb = new StringBuilder(LONGUEUR_CODE);
            for (int i = 0; i < LONGUEUR_CODE; i++) sb.append(ALPHABET.charAt(hasard.nextInt(ALPHABET.length())));
            code = sb.toString();
        } while (documentRepository.existsByCode(code) || attestationRepository.existsByCode(code)
                || ficheRepository.existsByCode(code));
        return verification(code);
    }

    /** Lien et code imprimés sur un document dont le code existe déjà. */
    public PdfMiseEnPage.Verification verification(String code) {
        return new PdfMiseEnPage.Verification(code, siteUrl + "/verifier/" + code, siteUrl.replaceFirst("^https?://", ""));
    }

    /**
     * Enregistre le PDF émis (son code et son empreinte), avec sa version à imprimer si elle existe (même code).
     * @param remplacerAnciens true : les versions précédentes du même document deviennent « remplacées »
     */
    @Transactional
    public void enregistrer(PdfMiseEnPage.Verification v, TypeDocument type, Convention c, byte[] pdf, byte[] pdfVierge,
            boolean remplacerAnciens) {
        if (remplacerAnciens) {
            for (DocumentOfficiel ancien : documentRepository.findByConventionIdAndTypeAndRemplaceFalse(c.getId(), type)) {
                ancien.setRemplace(true);
                ancien.setDateRemplacement(LocalDateTime.now());
            }
        }
        DocumentOfficiel d = new DocumentOfficiel();
        d.setCode(v.code());
        d.setType(type);
        d.setConvention(c);
        d.setEmpreinte(empreinte(pdf));
        if (pdfVierge != null) d.setEmpreinteVierge(empreinte(pdfVierge));
        documentRepository.save(d);
    }

    /** Ce PDF exact a-t-il été émis par la plateforme ? (Faux pour un PDF émis avant l'ajout du QR code.) */
    @Transactional(readOnly = true)
    public boolean estEnregistre(byte[] pdf) {
        return documentRepository.existsByEmpreinte(empreinte(pdf));
    }

    /** PDF émis avant l'ajout du QR code : on garde son empreinte, pour que les copies déjà téléchargées restent reconnues. */
    @Transactional
    public void enregistrerAncien(TypeDocument type, Convention c, byte[] pdf) {
        enregistrer(nouvelleVerification(), type, c, pdf, null, false);
    }

    /** Empreinte SHA-256 en hexadécimal (64 caractères). */
    public static String empreinte(byte[] octets) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    // ===================== Vérification publique =====================

    /** Code saisi à la main (avec ou sans tirets, en minuscules...) ou lu dans le QR code. */
    @Transactional(readOnly = true)
    public VerificationResponse verifierCode(String saisie) {
        String code = normaliserCode(saisie);
        if (code.length() != LONGUEUR_CODE) {
            throw new BusinessException("Le code de vérification compte 12 caractères (ex. 7KQ2-M9XA-3PLD)");
        }
        return documentRepository.findByCode(code).map(d -> reponse(d, false))
                .or(() -> attestationRepository.findByCode(code).map(a -> reponse(a, false)))
                .or(() -> ficheRepository.findByCode(code).map(f -> reponse(f, false)))
                .orElseGet(() -> VerificationResponse.inconnu(
                        "Aucun document émis par NIStage ENSAKH ne porte ce code. Vérifiez la saisie : le document est peut-être un faux.",
                        false));
    }

    /** PDF déposé : reconnu seulement s'il est identique, octet par octet, à un PDF émis par la plateforme. */
    @Transactional(readOnly = true)
    public VerificationResponse verifierFichier(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) throw new BusinessException("Choisissez le fichier PDF à vérifier");
        byte[] octets;
        try {
            octets = fichier.getBytes();
        } catch (IOException e) {
            throw new BusinessException("Lecture du fichier impossible");
        }
        String empreinte = empreinte(octets);
        return documentRepository.findByEmpreinteOrEmpreinteViergeOrderByDateEmissionDesc(empreinte, empreinte).stream().findFirst()
                .map(d -> reponse(d, true))
                .or(() -> attestationRepository.findFirstByEmpreinteOrEmpreinteVierge(empreinte, empreinte).map(a -> reponse(a, true)))
                .or(() -> ficheRepository.findFirstByEmpreinteOrEmpreinteVierge(empreinte, empreinte).map(f -> reponse(f, true)))
                .orElseGet(() -> VerificationResponse.inconnu(
                        "Ce fichier ne correspond à aucun document émis par NIStage ENSAKH : il a été modifié après son émission, "
                                + "ou ce n'est pas un original. Une version imprimée puis scannée n'est pas reconnue non plus : "
                                + "scannez plutôt son QR code.", true));
    }

    static String normaliserCode(String saisie) {
        if (saisie == null) return "";
        String s = saisie.trim();
        int i = s.lastIndexOf("/verifier/");
        if (i >= 0) s = s.substring(i + "/verifier/".length()); // lien complet collé
        return s.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    private VerificationResponse reponse(DocumentOfficiel d, boolean parFichier) {
        Convention c = d.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        var offre = c.getCandidature().getOffre();
        String etat;
        String titre;
        String message;
        LocalDateTime dateSoutenance = null;
        Double note = null;
        String mention = null;
        Boolean admis = null;

        if (d.isRemplace()) {
            etat = "INVALIDE";
            titre = "Version remplacée";
            message = "Ce document est authentique, mais une version plus récente a été émise le "
                    + jour(d.getDateRemplacement()) + (d.getType() == TypeDocument.PROCES_VERBAL
                            ? " (les notes ont été modifiées). Seule la nouvelle version fait foi."
                            : ". Seule la nouvelle version fait foi.");
        } else if (d.getType() == TypeDocument.CONVENTION) {
            switch (c.getStatut()) {
                case SIGNEE -> {
                    etat = "AUTHENTIQUE";
                    titre = "Convention authentique et signée";
                    message = "Convention validée par l'école ; la version signée par les trois parties a été déposée.";
                }
                case VALIDEE -> {
                    etat = "AUTHENTIQUE";
                    titre = "Convention authentique";
                    message = "Convention validée par l'école, en attente du dépôt de la version signée.";
                }
                case ANNULEE -> {
                    etat = "INVALIDE";
                    titre = "Convention annulée";
                    message = "Ce document a bien été émis par l'école, mais la convention a été annulée : elle n'est plus valable.";
                }
                default -> {
                    etat = "ATTENTION";
                    titre = "Convention en cours de modification";
                    message = "Ce document a bien été émis par l'école, mais la convention est en cours de modification.";
                }
            }
        } else {
            Soutenance s = soutenanceRepository.findByConventionId(c.getId()).orElse(null);
            ProcesVerbal pv = s == null ? null : pvRepository.findBySoutenanceId(s.getId()).orElse(null);
            dateSoutenance = s == null ? null : s.getDateHeure();
            if (pv != null && pv.isValide()) {
                etat = "AUTHENTIQUE";
                titre = "Procès-verbal authentique";
                message = "Procès-verbal validé par l'école. Comparez la note ci-dessous avec celle du document.";
                note = c.getNoteFinale();
                mention = libelle(c.getMention());
                admis = c.getAdmis();
            } else {
                etat = "ATTENTION";
                titre = "Procès-verbal en cours de modification";
                message = "Ce document a bien été émis par l'école, mais les notes ont été déverrouillées par le coordinateur : "
                        + "un nouveau procès-verbal sera émis.";
            }
        }
        return new VerificationResponse(true, etat, titre, message, d.getType().name(), c.getNumero(),
                c.getAnneeUniversitaire().getLibelle(), nomAbrege(etudiant), etudiant.getFiliere().getNom(),
                offre.getEntreprise().getRaisonSociale(), libelle(offre.getType()), c.getDateDebut(), c.getDateFin(),
                d.getDateEmission(), c.getVersionSignee() == null ? null : c.getVersionSignee().getDateDepot(),
                dateSoutenance, note, mention, admis, parFichier);
    }

    /** Attestation de fin de stage : délivrée une seule fois, elle n'est jamais remplacée ni annulée. */
    private VerificationResponse reponse(Attestation a, boolean parFichier) {
        Convention c = a.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        var offre = c.getCandidature().getOffre();
        return new VerificationResponse(true, "AUTHENTIQUE", "Attestation authentique",
                "Attestation de fin de stage délivrée par l'entreprise depuis son compte validé par l'école.", "ATTESTATION",
                a.getNumero(), c.getAnneeUniversitaire().getLibelle(), nomAbrege(etudiant), etudiant.getFiliere().getNom(),
                offre.getEntreprise().getRaisonSociale(), libelle(offre.getType()), c.getDateDebut(), c.getDateFin(),
                a.getDateEmission(), null, null, null, null, null, parFichier);
    }

    /** Fiche d'évaluation : l'évaluation ne change plus après son enregistrement (RG36), la fiche non plus. */
    private VerificationResponse reponse(FicheEvaluation f, boolean parFichier) {
        Convention c = f.getConvention();
        var etudiant = c.getCandidature().getEtudiant();
        var offre = c.getCandidature().getOffre();
        String moyenne = evaluationRepository.findByConventionId(c.getId())
                .map(e -> String.format(Locale.FRANCE, " Moyenne donnée par le tuteur : %.2f / 20. Comparez-la avec celle du document.", e.calculerMoyenne()))
                .orElse("");
        return new VerificationResponse(true, "AUTHENTIQUE", "Fiche d'évaluation authentique",
                "Évaluation enregistrée par l'entreprise depuis son compte validé par l'école." + moyenne, "FICHE_EVALUATION",
                c.getNumero(), c.getAnneeUniversitaire().getLibelle(), nomAbrege(etudiant), etudiant.getFiliere().getNom(),
                offre.getEntreprise().getRaisonSociale(), libelle(offre.getType()), c.getDateDebut(), c.getDateFin(),
                f.getDateEmission(), null, null, null, null, null, parFichier);
    }

    /** « Sara A. » : la page est publique. */
    private static String nomAbrege(Etudiant e) {
        String nom = e.getNom() == null || e.getNom().isBlank() ? "" : " " + e.getNom().substring(0, 1).toUpperCase() + ".";
        return (e.getPrenom() + nom).trim();
    }

    private static String jour(LocalDateTime d) {
        return d == null ? "-" : PdfMiseEnPage.date(d.toLocalDate());
    }

    private static String libelle(TypeOffre t) {
        return switch (t) {
            case STAGE_INITIATION -> "Stage d'initiation";
            case STAGE_ETE -> "Stage d'été";
            case PFE -> "Projet de fin d'études";
        };
    }

    private static String libelle(Mention m) {
        if (m == null) return null;
        return switch (m) {
            case PASSABLE -> "Passable";
            case ASSEZ_BIEN -> "Assez bien";
            case BIEN -> "Bien";
            case TRES_BIEN -> "Très bien";
        };
    }
}
