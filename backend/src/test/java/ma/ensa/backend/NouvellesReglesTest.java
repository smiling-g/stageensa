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
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.TuteurService;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;
import ma.ensa.backend.utilisateur.dto.TuteurDto;

/** Règles demandées en plus du sujet : un seul stage par an, nouvelle démarche des conventions, tuteurs, confidentialité des notes. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class NouvellesReglesTest {

    private static final String SARA = "sara.alaoui@usms.ac.ma";      // IID, 5e année
    private static final String YASSINE = "yassine.elidrissi@usms.ac.ma"; // IID, 4e année
    private static final String GENERAL = "coordinateur@ensa.ma";

    @Autowired private OffreService offreService;
    @Autowired private CandidatureService candidatureService;
    @Autowired private ConventionService conventionService;
    @Autowired private SuiviService suiviService;
    @Autowired private SoutenanceService soutenanceService;
    @Autowired private TuteurService tuteurService;
    @Autowired private CompteService compteService;
    @Autowired private JournalController journal;
    @Autowired private AuthenticiteService authenticiteService;
    @Autowired private UtilisateurRepository utilisateurRepository;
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
        connecter("bilal.rachidi@usms.ac.ma"); // 3e année
        assertEquals(Set.of(TypeOffre.STAGE_INITIATION, TypeOffre.STAGE_ETE, TypeOffre.PFE), typesDuCatalogue());
        refus("RG16", () -> postuler("Stage d'été Maintenance industrielle"));
        connecter(YASSINE); // 4e année
        assertEquals(Set.of(TypeOffre.STAGE_ETE, TypeOffre.PFE), typesDuCatalogue());
        refus("RG16", () -> postuler("PFE Application web de gestion RH"));
        assertTrue(offreService.recommandees(10).stream().allMatch(r -> r.offre().type() == TypeOffre.STAGE_ETE));
        connecter(SARA); // 5e année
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
        Long karima = tuteurService.mesTuteurs().get(0).id();
        refus("suit encore", () -> tuteurService.supprimer(karima));
        // Une autre entreprise n'y touche pas
        connecter("rh@ocp-demo.ma");
        assertThrows(AccesRefuseException.class, () -> tuteurService.modifier(karima, modifie));
        // Rachid Ouazzani : d'anciens stages, et un stage en préparation (Oumaima) qui bloque
        Long rachid = tuteurService.mesTuteurs().get(0).id();
        refus("Oumaima", () -> tuteurService.supprimer(rachid));
        convention("oumaima.saadi@usms.ac.ma").setStatut(StatutConvention.ANNULEE);
        em.flush();
        assertEquals("RETIRE", tuteurService.supprimer(rachid).resultat());
        assertTrue(tuteurService.mesTuteurs().stream().noneMatch(t -> t.id().equals(rachid)));
        assertEquals("Ouazzani", convention("omar.bennis@usms.ac.ma").getTuteur().getNom(), "l'ancien stage garde son tuteur");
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

    // ---------- Année choisie et comptes ----------

    @Test
    void lAnneeChoisieFiltreToutesLesListes() {
        Long ancienne = em.createQuery("select a.id from AnneeUniversitaire a where a.libelle = '2025-2026'", Long.class).getSingleResult();
        connecter(GENERAL);
        assertEquals(5, suiviService.encadrement(ancienne).size());
        assertTrue(suiviService.encadrement(null).size() > 5);
        assertEquals(5, suiviService.chargeEnseignants(ancienne).stream().mapToLong(c -> c.etudiantsEncadres()).sum());
        assertTrue(soutenanceService.planning(ancienne).isEmpty());
        assertFalse(soutenanceService.planning(null).isEmpty());
        assertTrue(journal.journal(null, ancienne).stream().allMatch(j -> j.dateHeure().isBefore(java.time.LocalDate.of(2026, 9, 1).atStartOfDay())));
        assertEquals(6, compteService.lister(Role.ETUDIANT, ancienne).size());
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

    @Test
    void leCatalogueSeFiltreParDuree() {
        connecter("bilal.rachidi@usms.ac.ma");
        int duree = offreService.catalogue(null, null, null, null, null, null, 0, 1).contenu().get(0).dureeMois();
        var filtrees = offreService.catalogue(null, null, null, null, null, duree, null, 0, 50).contenu();
        assertTrue(!filtrees.isEmpty() && filtrees.stream().allMatch(o -> o.dureeMois() == duree));
    }
}
