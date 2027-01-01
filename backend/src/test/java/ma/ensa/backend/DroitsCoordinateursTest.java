package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.compte.CompteService;
import ma.ensa.backend.compte.dto.CompteDtos.CompteRequest;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.referentiel.AnneeController;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.soutenance.SoutenanceService;
import ma.ensa.backend.soutenance.dto.SoutenanceDtos.SoutenanceRequest;
import ma.ensa.backend.suivi.SuiviService;
import ma.ensa.backend.tableaudebord.TableauDeBordService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.transversal.ParametreController;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Partage des droits : chaque filière décide pour ses étudiants, le coordinateur général gère ce qui est commun à l'école. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class DroitsCoordinateursTest {

    private static final String GENERAL = "coordinateur@ensa.ma";
    private static final String IID = "coord.iid@ensa.ma";
    private static final String GIND = "coord.gind@ensa.ma";

    @Autowired private ConventionService conventionService;
    @Autowired private SuiviService suiviService;
    @Autowired private SoutenanceService soutenanceService;
    @Autowired private CompteService compteService;
    @Autowired private ParametreController parametres;
    @Autowired private AnneeController annees;
    @Autowired private NotificationService notificationService;
    @Autowired private TableauDeBordService tableauDeBordService;
    @Autowired private ma.ensa.backend.utilisateur.SignatureService signatureService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JwtService jwtService;
    @Autowired private EntityManager em;

    private void connecter(String email) {
        var jwt = jwtService.decoder().decode(jwtService.creer(utilisateur(email)));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private Utilisateur utilisateur(String email) {
        return utilisateurRepository.findByEmailIgnoreCase(email).orElseThrow();
    }

    private Convention convention(String email) {
        return em.createQuery("select c from Convention c where c.candidature.etudiant.email = :e order by c.id desc", Convention.class)
                .setParameter("e", email).setMaxResults(1).getSingleResult();
    }

    private static void interdit(String extrait, Executable action) {
        AccesRefuseException e = assertThrows(AccesRefuseException.class, action);
        assertTrue(e.getMessage().contains(extrait), e.getMessage());
    }

    private long recues(String email, String type) {
        return em.createQuery("select count(n) from Notification n where n.destinataire.email = :e and n.type = :t", Long.class)
                .setParameter("e", email).setParameter("t", type).getSingleResult();
    }

    @Test
    void leGeneralConsulteLesConventionsSansDecider() {
        connecter(GENERAL);
        Long id = convention("imad.naji@usms.ac.ma").getId();
        Long tazi = utilisateur("youssef.tazi@ensa.ma").getId();
        assertEquals(StatutConvention.A_VALIDER, conventionService.detail(id).statut(), "il la voit");
        interdit("coordinateur de la filière", () -> conventionService.valider(id, tazi));
        interdit("coordinateur de la filière", () -> conventionService.refuser(id, "Motif"));
        interdit("coordinateur de la filière", () -> conventionService.annuler(id, "Motif"));
        interdit("coordinateur de la filière", () -> conventionService.confirmerSignature(id));
        interdit("coordinateur de la filière", () -> conventionService.rejeterSignature(id, "Motif"));
        interdit("coordinateur de la filière", () -> suiviService.affecter(convention("ilyas.ziani@usms.ac.ma").getId(), tazi));
        assertFalse(suiviService.encadrement(null).isEmpty(), "il suit l'encadrement de toutes les filières");

        connecter(GIND); // le coordinateur de la filière, lui, peut décider
        assertEquals(StatutConvention.VALIDEE, conventionService.valider(id, tazi).statut());
    }

    @Test
    void leGeneralSuitLesSoutenancesSansLesPlanifier() {
        connecter(GENERAL);
        Long hamza = convention("hamza.rami@usms.ac.ma").getId();
        Long salle = em.createQuery("select min(s.id) from Salle s", Long.class).getSingleResult();
        var demande = new SoutenanceRequest(hamza, LocalDateTime.now().plusDays(10), salle,
                utilisateur("nadia.bennani@ensa.ma").getId(), utilisateur("leila.lahlou@ensa.ma").getId());
        Long imane = em.createQuery("select s.id from Soutenance s where s.convention.candidature.etudiant.email = 'imane.chraibi@usms.ac.ma'", Long.class)
                .getSingleResult();
        interdit("coordinateur de la filière", () -> soutenanceService.planifier(demande));
        interdit("coordinateur de la filière", () -> soutenanceService.validerPv(imane));
        interdit("coordinateur de la filière", () -> soutenanceService.deverrouiller(imane, "Motif"));
        assertNotNull(soutenanceService.detail(imane));
        connecter(IID);
        assertNotNull(soutenanceService.planifier(demande));
    }

    @Test
    void lesReglagesDeLEcoleReviennentAuGeneral() {
        var annee = new AnneeController.AnneeRequest("2098-2099", LocalDate.of(2098, 9, 1), LocalDate.of(2099, 7, 31));
        connecter(IID);
        var p = parametres.lister().getFirst();
        var meme = new ma.ensa.backend.compte.dto.CompteDtos.ParametreRequest(p.valeur());
        interdit("coordinateur général", () -> parametres.modifier(p.cle(), meme));
        interdit("coordinateur général", () -> annees.creer(annee));
        connecter(GENERAL);
        assertEquals(p.valeur(), parametres.modifier(p.cle(), meme).valeur());
        assertEquals("2098-2099", annees.creer(annee).libelle());
    }

    @Test
    void chaqueFiliereGereSeulementLesComptesDeSesEtudiants() {
        var nouveau = new CompteRequest("nouvel.enseignant@ensa.ma", "Essai", "Prof", java.util.UUID.randomUUID().toString(), null);
        Long prof = utilisateur("nadia.bennani@ensa.ma").getId();
        Long ocp = utilisateur("rh@ocp-demo.ma").getId();
        connecter(IID);
        interdit("coordinateur général", () -> compteService.creerEnseignant(nouveau));
        interdit("coordinateur général", () -> compteService.changerActivation(prof, false));
        interdit("coordinateur général", () -> compteService.changerActivation(ocp, false));
        interdit("coordinateur général", () -> compteService.supprimer(ocp));
        assertFalse(compteService.changerActivation(utilisateur("sara.alaoui@usms.ac.ma").getId(), false).actif(), "étudiante de sa filière");
        connecter(GENERAL);
        assertNotNull(compteService.creerEnseignant(nouveau));
        assertFalse(compteService.changerActivation(prof, false).actif());
    }

    @Test
    void lesNotificationsVontACeluiQuiDecide() {
        var gind = ((ma.ensa.backend.utilisateur.Coordinateur) utilisateur(GIND)).getFiliere();
        long general = recues(GENERAL, "CONVENTION_A_VALIDER");
        long filiere = recues(GIND, "CONVENTION_A_VALIDER");
        notificationService.notifierCoordinateurs(gind, "CONVENTION_A_VALIDER", "Essai.");
        assertEquals(filiere + 1, recues(GIND, "CONVENTION_A_VALIDER"));
        assertEquals(general, recues(GENERAL, "CONVENTION_A_VALIDER"), "le général n'a rien à faire");
        // Filière sans coordinateur actif : le général est prévenu, rien ne se perd
        utilisateur(GIND).setActif(false);
        notificationService.notifierCoordinateurs(gind, "CONVENTION_A_VALIDER", "Essai.");
        assertEquals(general + 1, recues(GENERAL, "CONVENTION_A_VALIDER"));
    }

    @Test
    void lesEvaluationsDeDemonstrationOntUneNoteParCritere() {
        long criteres = em.createQuery("select count(k) from CritereEvaluation k", Long.class).getSingleResult();
        var evaluations = em.createQuery("select e from EvaluationTuteur e", ma.ensa.backend.suivi.EvaluationTuteur.class).getResultList();
        assertFalse(evaluations.isEmpty());
        for (var e : evaluations) assertEquals(criteres, e.getNotes().size());
    }

    private ma.ensa.backend.compte.dto.CompteDtos.ImportResponse importer(String lignes) {
        return compteService.importerListe(new org.springframework.mock.web.MockMultipartFile("fichier", "liste.csv", "text/csv",
                ("numero;nom;prenom;email;filiere;annee\n" + lignes).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    private long dansLaListe(String email) {
        return em.createQuery("select count(r) from EtudiantReference r where r.email = :e", Long.class).setParameter("e", email).getSingleResult();
    }

    @Test
    void importerDeuxFoisLeMemeFichierNeDoublePasLesEtudiants() {
        connecter(IID);
        String lignes = "X900;Essai;Un;un.essai@usms.ac.ma;IID;2\nX901;Essai;Deux;deux.essai@usms.ac.ma;IID;3\n";
        var premier = importer(lignes);
        assertEquals(2, premier.ajoutes());
        var second = importer(lignes);
        assertEquals(0, second.ajoutes());
        assertEquals(2, second.misAJour());
        assertTrue(second.erreurs().isEmpty());
        assertEquals(1, dansLaListe("un.essai@usms.ac.ma"));
    }

    @Test
    void unEmailDejaPrisEstRefuseSansBloquerLeReste() {
        connecter(IID);
        importer("X900;Essai;Un;un.essai@usms.ac.ma;IID;2\n");
        // Ligne 2 : même e-mail, autre numéro ; lignes 3 et 4 : doublon à l'intérieur du fichier
        var r = importer("X902;Essai;Un;UN.essai@usms.ac.ma;IID;2\nX903;Essai;Trois;trois.essai@usms.ac.ma;IID;2\nX904;Essai;Trois;trois.essai@usms.ac.ma;IID;2\n");
        assertEquals(1, r.ajoutes());
        assertEquals(2, r.erreurs().size());
        assertTrue(r.erreurs().getFirst().startsWith("Ligne 2") && r.erreurs().getFirst().contains("autre étudiant"), r.erreurs().toString());
        assertEquals(1, dansLaListe("un.essai@usms.ac.ma"));
        assertEquals(1, dansLaListe("trois.essai@usms.ac.ma"));
        // Même contrôle pour l'ajout et la correction à la main
        var ajout = new ma.ensa.backend.compte.dto.CompteDtos.ReferenceRequest("X905", "Essai", "Un", "un.essai@usms.ac.ma", "IID", 2);
        assertThrows(ma.ensa.backend.commun.BusinessException.class, () -> compteService.ajouterALaListe(ajout));
        Long un = em.createQuery("select r.id from EtudiantReference r where r.numeroEtudiant = 'X900'", Long.class).getSingleResult();
        var memeEmail = new ma.ensa.backend.compte.dto.CompteDtos.ReferenceRequest("X900", "Essai", "Corrigé", "un.essai@usms.ac.ma", "IID", 3);
        assertEquals("Corrigé", compteService.modifierDansLaListe(un, memeEmail).prenom(), "garder son propre e-mail reste possible");
    }

    @Test
    void lImportNePrendPasUnEtudiantDUneAutreFiliere() {
        var gi = em.createQuery("select r from EtudiantReference r where r.filiere.code = 'GI'", ma.ensa.backend.compte.EtudiantReference.class)
                .setMaxResults(1).getSingleResult();
        String ligne = gi.getNumeroEtudiant() + ";" + gi.getNom() + ";" + gi.getPrenom() + ";" + gi.getEmail() + ";IID;2\n";
        connecter(IID);
        var refuse = importer(ligne);
        assertEquals(0, refuse.misAJour());
        assertTrue(refuse.erreurs().getFirst().contains("autre filière"));
        assertEquals("GI", gi.getFiliere().getCode());
        connecter(GENERAL); // lui peut changer un étudiant de filière
        assertEquals(1, importer(ligne).misAJour());
        assertEquals("IID", gi.getFiliere().getCode());
    }

    @Test
    void unPvEstAValiderSeulementQuandLeJuryANote() {
        connecter(IID);
        long avant = tableauDeBordService.coordinateur(null).aTraiter().get("pv");
        var s = em.createQuery("select s from Soutenance s where s.convention.candidature.etudiant.email = 'imane.chraibi@usms.ac.ma'",
                ma.ensa.backend.soutenance.Soutenance.class).getSingleResult();
        var membres = s.getJury().getMembres();
        membres.forEach(m -> m.setNote(null));
        membres.getFirst().setNote(14.0);
        assertEquals(avant, tableauDeBordService.coordinateur(null).aTraiter().get("pv"), "il manque des notes");
        membres.forEach(m -> m.setNote(14.0));
        assertEquals(avant + 1, tableauDeBordService.coordinateur(null).aTraiter().get("pv"));
    }

    /** Les coordinateurs ajoutent leurs images plus tard : les conventions validées les reçoivent, sans changer de numéro. */
    @Test
    void lesImagesAjouteesPlusTardCompletentLesConventionsValidees() throws Exception {
        connecter(GIND);
        Convention c = convention("imad.naji@usms.ac.ma");
        conventionService.valider(c.getId(), utilisateur("youssef.tazi@ensa.ma").getId());
        var ecole = List.of("la signature du coordinateur de la filière", "la signature du coordinateur général", "le cachet de l'école");
        assertEquals(ecole, conventionService.detail(c.getId()).manqueSignatureEnLigne());
        String numero = c.getNumero();
        var octets = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(60, 30, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", octets);
        var png = new org.springframework.mock.web.MockMultipartFile("fichier", "s.png", "image/png", octets.toByteArray());
        signatureService.deposer(ma.ensa.backend.utilisateur.SignatureService.Image.SIGNATURE, png);
        interdit("coordinateur général", () -> signatureService.deposer(ma.ensa.backend.utilisateur.SignatureService.Image.CACHET, png));
        connecter(GENERAL);
        signatureService.deposer(ma.ensa.backend.utilisateur.SignatureService.Image.SIGNATURE, png);
        signatureService.deposer(ma.ensa.backend.utilisateur.SignatureService.Image.CACHET, png);
        assertEquals(List.of(), conventionService.detail(c.getId()).manqueSignatureEnLigne());
        assertEquals(numero, c.getNumero());
        assertEquals(1, recues("imad.naji@usms.ac.ma", "CONVENTION_A_SIGNER"), "l'étudiant est prévenu une fois, quand tout est là");
    }

    @Test
    void leTableauDeBordDuGeneralCouvreToutesLesFilieres() {
        connecter(GENERAL);
        var ecole = tableauDeBordService.coordinateur(null);
        connecter(GIND);
        var filiere = tableauDeBordService.coordinateur(null);
        assertTrue(ecole.aTraiter().get("comptes") > 0);
        assertEquals(0L, filiere.aTraiter().get("comptes"));
        assertTrue(ecole.aTraiter().get("conventions") >= filiere.aTraiter().get("conventions"));
    }
}
