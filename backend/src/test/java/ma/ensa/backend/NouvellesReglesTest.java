package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.attestation.AttestationService;
import ma.ensa.backend.authenticite.AuthenticiteService;
import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.candidature.CandidatureService;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.candidature.dto.EntretienRequest;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.compte.CompteService;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.soutenance.Soutenance;
import ma.ensa.backend.soutenance.SoutenanceService;
import ma.ensa.backend.suivi.SuiviService;
import ma.ensa.backend.suivi.dto.SuiviDtos;
import ma.ensa.backend.transversal.JournalController;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.SignatureService;
import ma.ensa.backend.utilisateur.TuteurService;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;
import ma.ensa.backend.utilisateur.dto.TuteurDto;

/** Règles demandées en plus du sujet : un seul stage par an, nouvelle démarche des conventions, tuteurs, confidentialité des notes. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class NouvellesReglesTest {

    private static final String SARA = "sara.alaoui@usms.ac.ma";      // IID, troisième année
    private static final String YASSINE = "yassine.elidrissi@usms.ac.ma"; // IID, deuxième année
    private static final String GENERAL = "coordinateur@ensa.ma";

    @Autowired private OffreService offreService;
    @Autowired private CandidatureService candidatureService;
    @Autowired private ConventionService conventionService;
    @Autowired private SuiviService suiviService;
    @Autowired private SoutenanceService soutenanceService;
    @Autowired private TuteurService tuteurService;
    @Autowired private CompteService compteService;
    @Autowired private JournalController journal;
    @Autowired private AttestationService attestationService;
    @Autowired private SignatureService signatureService;
    @Autowired private ma.ensa.backend.suivi.FicheEvaluationService ficheService;
    @Autowired private AuthenticiteService authenticiteService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private ma.ensa.backend.referentiel.AnneeUniversitaireRepository anneeRepository;
    @Autowired private JwtService jwtService;
    @Autowired private EntityManager em;

    private static final MockMultipartFile PDF = new MockMultipartFile("fichier", "f.pdf", "application/pdf", "%PDF-1.4\n%%EOF\n".getBytes());

    private void connecter(String email) {
        Utilisateur u = utilisateurRepository.findByEmailIgnoreCase(email).orElseThrow();
        var jwt = jwtService.decoder().decode(jwtService.creer(u));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private void postuler(String titre) {
        Long id = em.createQuery("select o.id from Offre o where o.titre = :t", Long.class).setParameter("t", titre).getSingleResult();
        candidatureService.postuler(id, "Motivation", PDF, PDF);
    }

    private Candidature candidature(String email, String titre) {
        return em.createQuery("select c from Candidature c where c.etudiant.email = :e and c.offre.titre = :t", Candidature.class)
                .setParameter("e", email).setParameter("t", titre).getSingleResult();
    }

    private Convention convention(String email) {
        return em.createQuery("select c from Convention c where c.candidature.etudiant.email = :e order by c.id desc", Convention.class)
                .setParameter("e", email).setMaxResults(1).getSingleResult();
    }

    private Long enseignant(String email) {
        return utilisateurRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private static void refus(String extrait, Runnable action) {
        BusinessException e = assertThrows(BusinessException.class, action::run);
        assertTrue(e.getMessage().contains(extrait), e.getMessage());
    }

    private Set<TypeOffre> typesDuCatalogue() {
        return offreService.catalogue(null, null, null, null, null, null, 0, 50).contenu().stream().map(o -> o.type()).collect(Collectors.toSet());
    }

    private static String texte(byte[] pdf) {
        try (var doc = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(doc).replaceAll("\\s+", " ");
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private Convention conventionDeSaraConfirmee() {
        Candidature c = candidature(SARA, "PFE Tableau de bord du risque de crédit");
        connecter(SARA);
        candidatureService.confirmer(c.getId());
        return convention(SARA);
    }

    // ---------- Offres selon l'année ----------

    @Test
    void chaqueAnneeVoitSesOffresEtCellesDesAnneesSuivantes() {
        connecter("bilal.rachidi@usms.ac.ma"); // première année
        assertEquals(Set.of(TypeOffre.STAGE_INITIATION, TypeOffre.STAGE_ETE, TypeOffre.PFE), typesDuCatalogue());
        refus("RG16", () -> postuler("Stage d'été Maintenance industrielle"));
        connecter(YASSINE); // deuxième année
        assertEquals(Set.of(TypeOffre.STAGE_ETE, TypeOffre.PFE), typesDuCatalogue());
        refus("RG16", () -> postuler("PFE Application web de gestion RH"));
        assertTrue(offreService.recommandees(10).stream().allMatch(r -> r.offre().type() == TypeOffre.STAGE_ETE));
        connecter(SARA); // troisième année
        assertEquals(Set.of(TypeOffre.PFE), typesDuCatalogue());
        Long ete = em.createQuery("select o.id from Offre o where o.titre = 'Stage d''été Data Engineering'", Long.class).getSingleResult();
        assertThrows(ResourceNotFoundException.class, () -> offreService.detail(ete));
        refus("RG", () -> postuler("Stage d'été Data Engineering"));
    }

    // ---------- Confirmation ----------

    @Test
    void uneAcceptationNonConfirmeeNeChangeRien() {
        connecter("stages@maghrebdata-demo.ma");
        Candidature autre = candidature(SARA, "PFE Détection de fraude par Machine Learning");
        candidatureService.mettreEnExamen(autre.getId());
        candidatureService.planifierEntretien(autre.getId(), new EntretienRequest(java.time.LocalDateTime.now().plusDays(2), "Rabat", null));
        candidatureService.accepter(autre.getId());
        assertEquals(StatutCandidature.ENTRETIEN, candidature(SARA, "PFE Application web de gestion RH").getStatut());
        assertEquals(StatutCandidature.ACCEPTEE, candidature(SARA, "PFE Tableau de bord du risque de crédit").getStatut());
    }

    @Test
    void accepterSansEntretienApresLExamenDuDossier() {
        connecter("stages@maghrebdata-demo.ma");
        Candidature c = candidature(SARA, "PFE Détection de fraude par Machine Learning");
        refus("RG18", () -> candidatureService.accepter(c.getId())); // dossier pas encore examiné
        candidatureService.mettreEnExamen(c.getId());
        c.getOffre().setNombrePlaces(1); // déjà prise par un autre étudiant
        refus("RG20", () -> candidatureService.accepter(c.getId())); // le nombre de places reste vérifié
        c.getOffre().setNombrePlaces(2);
        candidatureService.accepter(c.getId());
        assertEquals(StatutCandidature.ACCEPTEE, c.getStatut());
        assertNotNull(c.getDateAcceptation(), "le délai de confirmation démarre (RG22)");
        refus("RG18", () -> candidatureService.refuser(c.getId(), "Trop tard"));
    }

    @Test
    void confirmerAnnuleToutesLesAutresEtFermeLAnnee() {
        Candidature entretien = candidature(SARA, "PFE Application web de gestion RH");
        Candidature soumise = candidature(SARA, "PFE Détection de fraude par Machine Learning");
        conventionDeSaraConfirmee();
        assertEquals(StatutCandidature.ANNULEE, entretien.getStatut(), "entretien compris");
        assertEquals(StatutCandidature.ANNULEE, soumise.getStatut());
        refus("RG23", () -> postuler("PFE Application web de gestion RH"));
        // Les entreprises ne peuvent plus rien proposer
        connecter("rh@atlasdigital-demo.ma");
        assertThrows(BusinessException.class, () -> candidatureService.accepter(entretien.getId()));
        connecter("stages@maghrebdata-demo.ma");
        assertThrows(BusinessException.class, () -> candidatureService.planifierEntretien(soumise.getId(),
                new EntretienRequest(java.time.LocalDateTime.now().plusDays(3), "Rabat", null)));
        // L'entreprise dont la candidature est annulée est prévenue
        assertTrue(em.createQuery("select count(n) from Notification n where n.type = 'CANDIDATURE_ANNULEE' and n.destinataire.email = 'rh@atlasdigital-demo.ma'",
                Long.class).getSingleResult() >= 1);
    }

    @Test
    void stageAnnuleAvantSignatureLEtudiantPeutRepostuler() {
        Candidature entretien = candidature(SARA, "PFE Application web de gestion RH");
        Convention c = conventionDeSaraConfirmee();
        connecter("coord.iid@ensa.ma");
        conventionService.annuler(c.getId(), "L'entreprise ne peut plus accueillir de stagiaire.");
        assertEquals(StatutCandidature.ANNULEE, c.getCandidature().getStatut(), "la place est libérée");
        assertEquals(StatutCandidature.ANNULEE, entretien.getStatut(), "les anciennes candidatures restent annulées");
        connecter(SARA);
        postuler("PFE Prévision de la demande par apprentissage automatique");
        refus("RG15", () -> postuler("PFE Application web de gestion RH"));
    }

    // ---------- Conventions ----------

    @Test
    void validationAvecEncadrantPuisChangementAvantSignature() {
        connecter("coord.gpee@ensa.ma");
        Convention c = convention("oumaima.saadi@usms.ac.ma");
        refus("encadrant", () -> conventionService.valider(c.getId(), null));
        var r = conventionService.valider(c.getId(), enseignant("nadia.bennani@ensa.ma"));
        assertEquals("Nadia Bennani", r.encadrant());
        byte[] premier = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertTrue(texte(premier).contains("Nadia Bennani"));
        assertTrue(texte(premier).contains("Rim Cherkaoui"), "coordinateur de la filière GPEE");

        suiviService.affecter(c.getId(), enseignant("youssef.tazi@ensa.ma"));
        byte[] second = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertTrue(texte(second).contains("Youssef Tazi"));
        assertFalse(texte(second).contains("Nadia Bennani"));
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "n.pdf", "application/pdf", second)).etat());
        assertNotEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "a.pdf", "application/pdf", premier)).etat(),
                "l'ancien PDF est marqué remplacé");
        assertTrue(c.getAvenants().isEmpty());
    }

    @Test
    void changementDEncadrantApresSignatureFaitUnAvenant() {
        connecter("coord.iid@ensa.ma");
        Convention c = convention("ilyas.ziani@usms.ac.ma");
        int avant = c.getAvenants().size();
        byte[] pdf = c.getPdf().getContenu();
        suiviService.affecter(c.getId(), enseignant("leila.lahlou@ensa.ma"));
        assertEquals(avant + 1, c.getAvenants().size());
        assertTrue(c.getAvenants().getLast().getModification().contains("Leila Lahlou"));
        assertArrayEquals(pdf, c.getPdf().getContenu(), "la convention signée ne change pas");
        assertEquals(StatutConvention.SIGNEE, c.getStatut());
    }

    @Test
    void leCoordinateurVerifieLaVersionSigneeAvantLeStatutSignee() {
        String hiba = "hiba.sbai@usms.ac.ma";
        connecter(hiba);
        Convention c = convention(hiba);
        var depose = conventionService.deposerVersionSignee(c.getId(), PDF);
        assertEquals(StatutConvention.VALIDEE, depose.statut());
        assertTrue(depose.signatureAVerifier());
        assertThrows(AccesRefuseException.class, () -> conventionService.confirmerSignature(c.getId()));

        connecter("coord.iid@ensa.ma");
        refus("motif", () -> conventionService.rejeterSignature(c.getId(), " "));
        var rejete = conventionService.rejeterSignature(c.getId(), "Signature de l'entreprise manquante.");
        assertFalse(rejete.signatureAVerifier());
        assertEquals("Signature de l'entreprise manquante.", rejete.motifRejetSignature());
        refus("à vérifier", () -> conventionService.confirmerSignature(c.getId()));

        connecter(hiba);
        conventionService.deposerVersionSignee(c.getId(), PDF);
        connecter("coord.iid@ensa.ma");
        assertEquals(StatutConvention.SIGNEE, conventionService.confirmerSignature(c.getId()).statut());
        refus("RG26", () -> conventionService.annuler(c.getId(), "trop tard"));
    }

    @Test
    void uneConventionRefuseeEstCorrigeeEtRenvoyee() {
        Convention c = convention("imad.naji@usms.ac.ma");
        connecter("coord.gind@ensa.ma");
        conventionService.refuser(c.getId(), "Missions à préciser");
        connecter("imad.naji@usms.ac.ma");
        refus("RG23", () -> postuler("PFE Transformation digitale d'un cabinet"));
        connecter("rh@jorfindustries-demo.ma");
        assertEquals(StatutConvention.BROUILLON, conventionService.corriger(c.getId()).statut());
        assertEquals(StatutConvention.A_VALIDER, conventionService.soumettre(c.getId()).statut());
    }

    // ---------- Tuteurs ----------

    @Test
    void tuteurSansDoublonModifiableEtSupprimeSelonSesStages() {
        connecter("rh@atlasdigital-demo.ma");
        var nouveau = tuteurService.ajouter(new TuteurDto(null, "Radi", "Salma", "salma.radi@atlasdigital-demo.ma", null, "Cheffe de projet"));
        refus("déjà", () -> tuteurService.ajouter(new TuteurDto(null, "Autre", "Nom", "SALMA.RADI@atlasdigital-demo.ma ", null, null)));
        refus("déjà", () -> tuteurService.ajouter(new TuteurDto(null, "radi", "salma", null, null, null)));
        var modifie = tuteurService.modifier(nouveau.id(), new TuteurDto(null, "Radi", "Salma", "s.radi@atlasdigital-demo.ma", "0600000000", "Directrice"));
        assertEquals("Directrice", modifie.fonction());
        assertEquals("SUPPRIME", tuteurService.supprimer(nouveau.id()).resultat());
        // Karima Benjelloun suit des stages en cours
        Long karima = tuteurNomme("Benjelloun");
        refus("suit encore", () -> tuteurService.supprimer(karima));
        // Une autre entreprise n'y touche pas
        connecter("rh@ocp-demo.ma");
        assertThrows(AccesRefuseException.class, () -> tuteurService.modifier(karima, modifie));
        // Rachid Ouazzani : d'anciens stages, et un stage en préparation (Oumaima) qui bloque
        Long rachid = tuteurNomme("Ouazzani");
        refus("Oumaima", () -> tuteurService.supprimer(rachid));
        convention("oumaima.saadi@usms.ac.ma").setStatut(StatutConvention.ANNULEE);
        em.flush();
        assertEquals("RETIRE", tuteurService.supprimer(rachid).resultat());
        assertTrue(tuteurService.mesTuteurs().stream().noneMatch(t -> t.id().equals(rachid)));
        assertEquals("Ouazzani", convention("omar.bennis@usms.ac.ma").getTuteur().getNom(), "l'ancien stage garde son tuteur");
    }

    private Long tuteurNomme(String nom) {
        return tuteurService.mesTuteurs().stream().filter(t -> t.nom().equals(nom)).findFirst().orElseThrow().id();
    }

    // ---------- Jury ----------

    @Test
    void notesDuJuryEtPvRestentConfidentiels() {
        Soutenance s = em.createQuery("select s from Soutenance s where s.convention.candidature.etudiant.email = 'imane.chraibi@usms.ac.ma'", Soutenance.class)
                .getSingleResult();
        String[] jury = {"nadia.bennani@ensa.ma", "enseignant@ensa.ma", "youssef.tazi@ensa.ma"};
        double[] notes = {14, 15, 16};
        for (int i = 0; i < 3; i++) {
            connecter(jury[i]);
            soutenanceService.noter(s.getId(), notes[i]);
        }
        connecter("imane.chraibi@usms.ac.ma");
        assertNull(soutenanceService.detail(s.getId()).moyenneJury(), "rien avant la validation du PV");

        connecter("rh@ocp-demo.ma");
        suiviService.evaluer(s.getConvention().getId(), new SuiviDtos.EvaluationRequest("Très bien",
                suiviService.criteres().stream().map(c -> new SuiviDtos.NoteCritereRequest(c.id(), 16)).toList()));
        connecter("coord.iid@ensa.ma");
        var vue = soutenanceService.validerPv(s.getId());
        String pv = texte(Fichiers.charger(soutenanceService.pdfPv(s.getId())).getContenu());
        assertTrue(pv.contains(utilisateurRepository.findByEmailIgnoreCase(GENERAL).orElseThrow().getNomComplet()), "le coordinateur général représente l'école");
        assertTrue(pv.contains("Coordinateur de filière Hind Alami"), "le coordinateur de la filière signe aussi");
        assertEquals(3, vue.jury().stream().filter(m -> m.note() != null).count(), "le coordinateur voit tout");
        assertTrue(vue.pvDisponible());
        assertNotNull(soutenanceService.pdfPv(s.getId()));

        connecter(jury[0]);
        var membre = soutenanceService.detail(s.getId());
        assertEquals(List.of(14.0), membre.jury().stream().map(m -> m.note()).filter(java.util.Objects::nonNull).toList(), "seulement sa note");
        assertEquals(15.0, membre.moyenneJury(), 0.001);
        assertFalse(membre.pvDisponible());
        assertThrows(AccesRefuseException.class, () -> soutenanceService.pdfPv(s.getId()));
        refus("RG43", () -> soutenanceService.noter(s.getId(), 20));

        connecter("imane.chraibi@usms.ac.ma");
        var etudiant = soutenanceService.detail(s.getId());
        assertTrue(etudiant.jury().stream().allMatch(m -> m.note() == null));
        assertEquals(15.0, etudiant.moyenneJury(), 0.001);
        assertNotNull(etudiant.noteFinale());
        assertNotNull(etudiant.mention());
        assertThrows(AccesRefuseException.class, () -> soutenanceService.pdfPv(s.getId()));
    }

    // ---------- Attestation de fin de stage ----------

    @Test
    void lAttestationEstDelivreeUneFoisApresLEvaluationEtVueParLeCoordinateur() throws Exception {
        Long id = convention("imane.chraibi@usms.ac.ma").getId(); // IID, stage terminé chez OCP
        Entreprise ocp = (Entreprise) utilisateurRepository.findByEmailIgnoreCase("rh@ocp-demo.ma").orElseThrow();
        var signature = ocp.getSignature();
        connecter("rh@ocp-demo.ma");
        refus("Évaluez d'abord", () -> attestationService.delivrer(id));
        suiviService.evaluer(id, new SuiviDtos.EvaluationRequest("Très bien",
                suiviService.criteres().stream().map(c -> new SuiviDtos.NoteCritereRequest(c.id(), 17)).toList()));
        assertTrue(conventionService.detail(id).attestationADelivrer());
        ocp.setSignature(null);
        refus("votre signature et votre cachet", () -> attestationService.delivrer(id));
        ocp.setSignature(signature);
        var vue = attestationService.delivrer(id);
        assertTrue(vue.attestation().matches("ATT-\\d{4}-\\d{4}"), vue.attestation());
        assertFalse(vue.attestationADelivrer());
        refus("déjà délivrée", () -> attestationService.delivrer(id));

        byte[] pdf = attestationService.pdf(id, false).getContenu();
        String texte = texte(pdf);
        assertTrue(texte.contains("ATTESTATION DE FIN DE STAGE") && texte.contains("Imane Chraibi") && texte.contains(vue.attestation()), texte);
        assertFalse(texte.contains("17") && texte.contains("/ 20"), "pas de note sur l'attestation");

        byte[] vierge = attestationService.pdf(id, true).getContenu(); // à imprimer : même numéro, sans signature
        assertTrue(texte(vierge).contains(vue.attestation()) && !texte(vierge).contains("Signé en ligne") && texte.contains("Signé en ligne"));
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "v.pdf", "application/pdf", vierge)).etat());

        // L'étudiante est prévenue ; aucun coordinateur ne l'est, mais celui de sa filière la voit
        List<String> prevenus = em.createQuery("select n.destinataire.email from Notification n where n.type = 'ATTESTATION_DELIVREE'", String.class).getResultList();
        assertEquals(List.of("imane.chraibi@usms.ac.ma"), prevenus);
        connecter("coord.iid@ensa.ma");
        assertEquals(vue.attestation(), conventionService.mesConventions().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow().attestation());
        assertNotNull(attestationService.pdf(id, false));
        connecter("coord.gi@ensa.ma");
        assertThrows(AccesRefuseException.class, () -> attestationService.pdf(id, false));
        connecter(SARA);
        assertThrows(AccesRefuseException.class, () -> attestationService.pdf(id, false));
        assertThrows(AccesRefuseException.class, () -> attestationService.delivrer(id));
        connecter("imane.chraibi@usms.ac.ma");
        assertArrayEquals(pdf, attestationService.pdf(id, false).getContenu());

        // L'entreprise change sa signature : l'attestation déjà délivrée garde l'ancienne
        var nouvelle = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(80, 30, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", nouvelle);
        connecter("rh@ocp-demo.ma");
        signatureService.deposer(SignatureService.Image.SIGNATURE, new MockMultipartFile("fichier", "n.png", "image/png", nouvelle.toByteArray()));
        assertArrayEquals(pdf, attestationService.pdf(id, false).getContenu());

        // QR code et fichier reconnus par la page publique, fichier modifié refusé
        String code = em.createQuery("select a.code from Attestation a where a.convention.id = :id", String.class).setParameter("id", id).getSingleResult();
        var verif = authenticiteService.verifierCode(code);
        assertEquals("AUTHENTIQUE", verif.etat());
        assertEquals("ATTESTATION", verif.type());
        assertEquals("Imane C.", verif.etudiant());
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "a.pdf", "application/pdf", pdf)).etat());
        pdf[pdf.length / 2] ^= 1;
        assertEquals("INCONNU", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "a.pdf", "application/pdf", pdf)).etat());
    }

    // ---------- Fiche d'évaluation ----------

    private static MockMultipartFile fichierPdf(byte[] octets) {
        return new MockMultipartFile("fichier", "f.pdf", "application/pdf", octets);
    }

    private SuiviDtos.EvaluationRequest evaluation(String appreciation, int premiere) {
        int[] note = {premiere};
        return new SuiviDtos.EvaluationRequest(appreciation, suiviService.criteres().stream().sorted(java.util.Comparator.comparing(SuiviDtos.CritereDto::id))
                .map(c -> new SuiviDtos.NoteCritereRequest(c.id(), note[0]--)).toList());
    }

    @Test
    void laFicheDEvaluationEstCreeeAvecLEvaluationPourLEtudiantEtSonCoordinateur() throws Exception {
        Long id = convention("imane.chraibi@usms.ac.ma").getId(); // IID, stage terminé chez OCP
        connecter("rh@ocp-demo.ma");
        assertThrows(ResourceNotFoundException.class, () -> ficheService.pdf(id, false)); // pas encore évalué
        suiviService.evaluer(id, evaluation("Travail soigné et régulier.", 19)); // 19, 18, 17, 16, 15 : moyenne 17

        byte[] pdf = ficheService.pdf(id, false).getContenu();
        String texte = texte(pdf).replaceAll("\\s+", " ");
        for (String attendu : List.of("FICHE D'ÉVALUATION DU STAGIAIRE", "Imane Chraibi", convention("imane.chraibi@usms.ac.ma").getNumero(),
                "Qualité du travail réalisé 19 / 20", "Autonomie et initiative 18 / 20", "Intégration dans l'équipe 17 / 20",
                "Assiduité et ponctualité 16 / 20", "Communication écrite et orale 15 / 20", "Moyenne 17,00 / 20",
                "Travail soigné et régulier.", "Signé en ligne")) assertTrue(texte.contains(attendu), attendu + " absent de : " + texte);
        byte[] vierge = ficheService.pdf(id, true).getContenu();
        assertTrue(texte(vierge).contains("Imane Chraibi") && !texte(vierge).contains("Signé en ligne"));

        // L'étudiante et le coordinateur de sa filière sont prévenus et la voient ; les autres non
        assertEquals(List.of("coord.iid@ensa.ma"), em.createQuery("select n.destinataire.email from Notification n where n.type = 'FICHE_EVALUATION'", String.class).getResultList());
        for (String email : List.of("imane.chraibi@usms.ac.ma", "coord.iid@ensa.ma", GENERAL)) {
            connecter(email);
            assertArrayEquals(pdf, ficheService.pdf(id, false).getContenu(), email);
        }
        for (String email : List.of("coord.gi@ensa.ma", SARA)) {
            connecter(email);
            assertThrows(AccesRefuseException.class, () -> ficheService.pdf(id, false), email);
        }

        // Page publique : code, version signée et version à imprimer reconnus, fichier modifié refusé
        String code = em.createQuery("select f.code from FicheEvaluation f where f.convention.id = :id", String.class).setParameter("id", id).getSingleResult();
        var verif = authenticiteService.verifierCode(code);
        assertEquals("AUTHENTIQUE", verif.etat());
        assertEquals("FICHE_EVALUATION", verif.type());
        assertTrue(verif.message().contains("17,00 / 20"), verif.message());
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(fichierPdf(pdf)).etat());
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(fichierPdf(vierge)).etat());
        pdf[pdf.length / 2] ^= 1;
        assertEquals("INCONNU", authenticiteService.verifierFichier(fichierPdf(pdf)).etat());
    }

    @Test
    void laFicheExisteAussiPourUneAncienneEvaluationEtSansSignature() throws Exception {
        Long id = convention("imane.chraibi@usms.ac.ma").getId();
        Entreprise ocp = (Entreprise) utilisateurRepository.findByEmailIgnoreCase("rh@ocp-demo.ma").orElseThrow();
        var cachet = ocp.getCachet();
        ocp.setCachet(null);
        connecter("rh@ocp-demo.ma");
        suiviService.evaluer(id, evaluation(null, 14));
        byte[] vierge = ficheService.pdf(id, true).getContenu();
        assertArrayEquals(vierge, ficheService.pdf(id, false).getContenu(), "sans cachet : seule la version à imprimer existe");
        assertTrue(texte(vierge).contains("Signature et cachet") && texte(vierge).contains("Aucune appréciation écrite."));
        ocp.setCachet(cachet); // ajouté ensuite : la version signée est créée, même code
        byte[] signee = ficheService.pdf(id, false).getContenu();
        assertFalse(java.util.Arrays.equals(vierge, signee));
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(fichierPdf(signee)).etat());
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(fichierPdf(vierge)).etat());

        // Évaluation enregistrée avant l'ajout de la fiche : créée à la première ouverture, puis toujours la même
        em.createQuery("delete from FicheEvaluation").executeUpdate();
        em.clear();
        connecter("imane.chraibi@usms.ac.ma");
        byte[] premiere = ficheService.pdf(id, false).getContenu();
        assertTrue(texte(premiere).contains("Imane Chraibi") && !texte(premiere).contains("Signé en ligne le"));
        assertArrayEquals(premiere, ficheService.pdf(id, false).getContenu());
        assertEquals(1L, em.createQuery("select count(f) from FicheEvaluation f", Long.class).getSingleResult());
    }

    @Test
    void signaturesEtCachetsElectroniquesSontPlacesSurLesDocuments() throws Exception {
        var image = new java.awt.image.BufferedImage(200, 90, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        var octets = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", octets);
        var png = new MockMultipartFile("fichier", "s.png", "image/png", octets.toByteArray());

        // Chacun gère ses propres images ; l'étudiant et l'enseignant n'ont pas de cachet
        connecter(SARA);
        assertThrows(AccesRefuseException.class, () -> signatureService.deposer(SignatureService.Image.CACHET, png));
        connecter("enseignant@ensa.ma");
        assertThrows(AccesRefuseException.class, () -> signatureService.deposer(SignatureService.Image.CACHET, png));
        refus("PNG et JPG", () -> signatureService.deposer(SignatureService.Image.SIGNATURE, PDF));
        refus("illisible", () -> signatureService.deposer(SignatureService.Image.SIGNATURE, new MockMultipartFile("fichier", "x.png", "image/png",
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3})));
        connecter(GENERAL);
        signatureService.deposer(SignatureService.Image.CACHET, png); // le coordinateur général représente l'école
        signatureService.deposer(SignatureService.Image.SIGNATURE, png);
        connecter("coord.iid@ensa.ma"); // un coordinateur de filière signe, mais n'a pas de cachet
        signatureService.deposer(SignatureService.Image.SIGNATURE, png);
        assertThrows(AccesRefuseException.class, () -> signatureService.deposer(SignatureService.Image.CACHET, png));

        // Convention : l'entreprise qui l'a soumise et l'école qui la valide
        Convention c = conventionDeSaraConfirmee();
        Entreprise e = c.getCandidature().getOffre().getEntreprise();
        connecter(e.getEmail());
        Long tuteur = tuteurService.mesTuteurs().get(0).id();
        conventionService.completer(c.getId(), new ma.ensa.backend.convention.dto.ConventionRequest(tuteur, null, null, null, null, null));
        conventionService.soumettre(c.getId());
        connecter("coord.iid@ensa.ma");
        conventionService.valider(c.getId(), enseignant("nadia.bennani@ensa.ma"));
        byte[] pdf = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertEquals(3, texte(pdf).split("Signé en ligne le", -1).length - 1, "entreprise, coordinateur de filière et école ; l'étudiante signe elle-même");
        String general = utilisateurRepository.findByEmailIgnoreCase(GENERAL).orElseThrow().getNomComplet();
        assertTrue(texte(pdf).contains("représentée par " + general + ", coordinateur général des stages"), texte(pdf));
        assertTrue(texte(pdf).contains("Pour l'école") && texte(pdf).split(general, -1).length - 1 == 2, "dans le texte et dans le cadre de l'école");
        assertEquals(2, texte(pdf).split("Hind Alami", -1).length - 1, "celle qui a validé signe aussi");
        assertTrue(texte(pdf).contains("Convention validée par Hind Alami, coordinateur de la filière, le"));
        try (var doc = Loader.loadPDF(pdf)) {
            assertEquals(1, doc.getNumberOfPages());
        }

        // Seconde version : même numéro, aucune signature, reconnue elle aussi comme authentique
        byte[] vierge = Fichiers.charger(conventionService.pdf(c.getId(), true)).getContenu();
        assertFalse(texte(vierge).contains("Signé en ligne"));
        assertTrue(texte(vierge).contains(c.getNumero()));
        assertEquals(2, texte(vierge).split(general, -1).length - 1, "à signer à la main par le même représentant");
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "v.pdf", "application/pdf", vierge)).etat());

        // L'étudiante signe en ligne : il faut sa signature, puis celles de l'entreprise et de l'école
        connecter(SARA);
        refus("votre signature", () -> conventionService.signerEnLigne(c.getId()));
        signatureService.deposer(SignatureService.Image.SIGNATURE, png);
        e.setCachet(null);
        assertEquals(List.of("le cachet de l'entreprise"), conventionService.detail(c.getId()).manqueSignatureEnLigne());
        refus("il manque : le cachet de l'entreprise", () -> conventionService.signerEnLigne(c.getId()));
        // L'entreprise ajoute son cachet plus tard : la convention en attente est complétée, l'étudiante est prévenue
        connecter(e.getEmail());
        signatureService.deposer(SignatureService.Image.CACHET, png);
        byte[] completee = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertFalse(java.util.Arrays.equals(pdf, completee));
        assertTrue(texte(completee).contains(c.getNumero()));
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "a.pdf", "application/pdf", pdf)).etat(),
                "la version déjà téléchargée reste valable");
        assertEquals(1, em.createQuery("select n from Notification n where n.type = 'CONVENTION_A_SIGNER' and n.destinataire.email = '" + SARA + "'").getResultList().size());
        connecter(SARA);
        var signee = conventionService.signerEnLigne(c.getId());
        assertEquals(StatutConvention.SIGNEE, signee.statut());
        assertEquals(c.getNumero(), signee.numero());
        byte[] finale = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertEquals(4, texte(finale).split("Signé en ligne le", -1).length - 1, "étudiante, entreprise, coordinateur de filière et école");
        assertEquals("INVALIDE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "a.pdf", "application/pdf", pdf)).etat(),
                "la version d'avant sa signature est remplacée");
        refus("VALIDEE", () -> conventionService.signerEnLigne(c.getId()));

        // Convention signée : un cachet ajouté ensuite ne la change plus
        e.setCachet(null);
        connecter(e.getEmail());
        signatureService.deposer(SignatureService.Image.CACHET, png);
        assertArrayEquals(finale, Fichiers.charger(conventionService.pdf(c.getId())).getContenu());
    }

    /** Sans transaction autour, comme en vrai : la réponse doit être complète. */
    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void leCoordinateurGeneralAjouteEtRetireSaSignature() throws Exception {
        var octets = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(60, 30, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", octets);
        connecter(GENERAL);
        var vue = signatureService.deposer(SignatureService.Image.SIGNATURE, new MockMultipartFile("fichier", "s.png", "image/png", octets.toByteArray()));
        assertTrue(vue.signatureDisponible());
        assertNull(vue.filiere());
        assertArrayEquals(octets.toByteArray(), signatureService.image(SignatureService.Image.SIGNATURE).getContenu());
        assertFalse(signatureService.retirer(SignatureService.Image.SIGNATURE).signatureDisponible());
    }

    @Test
    void pasDAttestationAvantLaFinDuStage() {
        var enCours = em.createQuery("select c from Convention c where c.statut = :s and c.dateFin > :d", Convention.class)
                .setParameter("s", StatutConvention.SIGNEE).setParameter("d", java.time.LocalDate.now()).setMaxResults(1).getSingleResult();
        connecter(enCours.getCandidature().getOffre().getEntreprise().getEmail());
        refus("après la fin du stage", () -> attestationService.delivrer(enCours.getId()));
    }

    // ---------- Année choisie et comptes ----------

    @Test
    void lAnneeChoisieFiltreToutesLesListes() {
        Long ancienne = em.createQuery("select a.id from AnneeUniversitaire a where a.libelle = '2025-2026'", Long.class).getSingleResult();
        connecter(GENERAL);
        assertEquals(14, suiviService.encadrement(ancienne).size());
        assertTrue(suiviService.encadrement(null).size() > 5);
        assertEquals(14, suiviService.chargeEnseignants(ancienne).stream().mapToLong(c -> c.etudiantsEncadres()).sum());
        assertEquals(10, soutenanceService.planning(ancienne).size());
        assertFalse(soutenanceService.planning(null).isEmpty());
        assertTrue(journal.journal(null, ancienne).stream().allMatch(j -> j.dateHeure().isBefore(java.time.LocalDate.of(2026, 9, 1).atStartOfDay())));
        assertEquals(16, compteService.lister(Role.ETUDIANT, ancienne).size());
        assertTrue(compteService.lister(Role.ETUDIANT, null).size() > 30);
    }

    @Test
    void unCoordinateurDeFiliereNeVoitPasLesAutresCoordinateurs() {
        connecter("coord.gi@ensa.ma");
        assertEquals(List.of("coord.gi@ensa.ma"), compteService.lister(Role.COORDINATEUR, null).stream().map(u -> u.email()).toList());
        connecter(GENERAL);
        assertTrue(compteService.lister(Role.COORDINATEUR, null).size() >= 7);
        assertNotNull(em.createQuery("select e from Enseignant e", Enseignant.class).setMaxResults(1).getSingleResult());
    }

    // ---------- Filtres ----------

    @Test
    void uneEntrepriseVoitToutesSesCandidaturesEtSeulementLesSiennes() {
        connecter("rh@ocp-demo.ma");
        var recues = candidatureService.candidaturesRecues();
        assertTrue(recues.size() > 1);
        assertTrue(recues.stream().allMatch(c -> c.offre().entreprise().equals("OCP Demo")));
    }

    /** Ouvrir l'année suivante à l'avance ne déplace pas le site dessus : elle attend son premier jour, ou la clôture de l'actuelle. */
    @Test
    void uneAnneeOuverteALAvanceAttendSonPremierJour() {
        var actuelle = anneeRepository.enCours().orElseThrow();
        var suivante = new ma.ensa.backend.referentiel.AnneeUniversitaire("2098-2099", java.time.LocalDate.now().plusMonths(8), java.time.LocalDate.now().plusMonths(18));
        em.persist(suivante);
        em.flush();
        assertEquals(actuelle.getId(), anneeRepository.enCours().orElseThrow().getId());
        actuelle.setCloturee(true);
        em.flush();
        assertEquals(suivante.getId(), anneeRepository.enCours().orElseThrow().getId());
    }

    @Test
    void leCatalogueSeFiltreParDuree() {
        connecter("bilal.rachidi@usms.ac.ma");
        // « Plus compatibles » : toutes les pages sont classées ensemble, sans perdre ni répéter une offre
        var bilal = em.createQuery("select e from Etudiant e where e.email = 'bilal.rachidi@usms.ac.ma'", ma.ensa.backend.utilisateur.Etudiant.class).getSingleResult();
        int nombre = (int) offreService.catalogue(null, null, null, null, null, null, 0, 50).totalElements();
        var ids = new java.util.LinkedHashSet<Long>();
        var taux = new java.util.ArrayList<Integer>();
        for (int p = 0; p * 2 < nombre; p++) {
            for (var o : offreService.catalogue(null, null, null, null, null, null, null, true, p, 2).contenu()) {
                ids.add(o.id());
                Integer t = ma.ensa.backend.commun.Compatibilite.taux(bilal.getCompetences(),
                        em.find(ma.ensa.backend.offre.Offre.class, o.id()).getCompetences());
                taux.add(t == null ? 0 : t);
            }
        }
        assertEquals(nombre, ids.size());
        assertEquals(taux.stream().sorted(java.util.Comparator.reverseOrder()).toList(), taux);

        int duree = offreService.catalogue(null, null, null, null, null, null, 0, 1).contenu().get(0).dureeMois();
        var filtrees = offreService.catalogue(null, null, null, null, null, duree, null, 0, 50).contenu();
        assertTrue(!filtrees.isEmpty() && filtrees.stream().allMatch(o -> o.dureeMois() == duree));
    }
}
