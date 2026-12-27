package ma.ensa.backend.nouveautes;

import static org.junit.jupiter.api.Assertions.*;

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
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.observatoire.ObservatoireService;
import ma.ensa.backend.plagiat.PlagiatService;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Ajouts hors cahier des charges : rattrapage du QR code, droits de l'anti-plagiat, observatoire des compétences. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class NouveautesTest {

    @Autowired private ConventionService conventionService;
    @Autowired private AuthenticiteService authenticiteService;
    @Autowired private PlagiatService plagiatService;
    @Autowired private ObservatoireService observatoireService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JwtService jwtService;
    @Autowired private EntityManager em;

    private void connecter(String email) {
        var u = utilisateurRepository.findByEmailIgnoreCase(email).orElseThrow();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwtService.decoder().decode(jwtService.creer(u))));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private Long conventionDe(String email) {
        return em.createQuery("select c.id from Convention c where c.candidature.etudiant.email = :e", Long.class)
                .setParameter("e", email).setMaxResults(1).getSingleResult();
    }

    @Test
    void uneAncienneConventionSansQrCodeEstRattrapeeUneSeuleFois() {
        connecter("coordinateur@ensa.ma");
        Convention c = em.createQuery("select c from Convention c where c.statut = :s and c.pdf is not null", Convention.class)
                .setParameter("s", StatutConvention.SIGNEE).setMaxResults(1).getSingleResult();
        byte[] ancien = Fichiers.charger(c.getPdf()).getContenu();
        // Comme en ligne avant l'ajout : le PDF existe mais n'est pas dans le registre des documents
        em.createQuery("delete from DocumentOfficiel d where d.convention = :c").setParameter("c", c).executeUpdate();
        assertFalse(authenticiteService.estEnregistre(ancien));

        byte[] nouveau = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertFalse(java.util.Arrays.equals(ancien, nouveau), "le PDF est régénéré avec le QR code");
        assertTrue(authenticiteService.estEnregistre(nouveau));
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "ancien.pdf", "application/pdf", ancien)).etat(),
                "les copies déjà téléchargées restent reconnues");
        assertEquals("AUTHENTIQUE", authenticiteService.verifierFichier(new MockMultipartFile("fichier", "nouveau.pdf", "application/pdf", nouveau)).etat());
        byte[] encore = Fichiers.charger(conventionService.pdf(c.getId())).getContenu();
        assertArrayEquals(nouveau, encore, "pas de nouvelle régénération au téléchargement suivant");
    }

    @Test
    void lAntiPlagiatDetecteLaCopieEtResteReserveAuxEnseignantsEtCoordinateurs() {
        Long hamza = conventionDe("hamza.rami@usms.ac.ma");
        connecter("youssef.tazi@ensa.ma"); // encadrant de Hamza
        var a = plagiatService.consulter(hamza);
        assertEquals("ANALYSE", a.statut());
        assertTrue(a.taux() >= 25, "copie partielle de la démo : " + a.taux());
        assertEquals("ELEVE", a.niveau());
        assertTrue(a.sources().stream().anyMatch(s -> s.etudiant().startsWith("Imane")), "source trouvée");

        connecter("coordinateur@ensa.ma");
        assertEquals(a.taux(), plagiatService.consulter(hamza).taux());

        connecter("hamza.rami@usms.ac.ma");
        assertThrows(AccesRefuseException.class, () -> plagiatService.consulter(hamza));
        connecter("rh@ocp-demo.ma");
        assertThrows(AccesRefuseException.class, () -> plagiatService.consulter(hamza));
    }

    @Test
    void leCentreAntiPlagiatListeLesRapportsDuPlusSuspectAuMoinsSuspect() {
        connecter("coordinateur@ensa.ma");
        var t = plagiatService.tableau(null);
        assertTrue(t.rapports().size() >= 2, "rapports de Hamza et d'Imane");
        assertTrue(t.rapports().getFirst().etudiant().startsWith("Hamza"), "le plus suspect en premier");
        assertEquals("ELEVE", t.rapports().getFirst().niveau());
        assertTrue(t.eleves() >= 1);
        assertNull(t.rapports().getFirst().role());
        var imane = t.rapports().stream().filter(l -> l.etudiant().startsWith("Imane")).findFirst().orElseThrow();
        assertEquals("FAIBLE", imane.niveau(), "l'original, déposé avant la copie, n'est pas mis en cause");
        assertEquals(0.0, imane.taux());

        connecter("youssef.tazi@ensa.ma"); // encadrant de Hamza, examinateur du jury d'Imane
        var tazi = plagiatService.tableau(null);
        assertTrue(tazi.rapports().stream().anyMatch(l -> l.etudiant().startsWith("Hamza") && "ENCADRANT".equals(l.role())));
        assertTrue(tazi.rapports().stream().anyMatch(l -> l.etudiant().startsWith("Imane") && "JURY".equals(l.role())));

        connecter("sara.alaoui@usms.ac.ma");
        assertThrows(AccesRefuseException.class, () -> plagiatService.tableau(null));
    }

    @Test
    void lObservatoireRespecteLePerimetreDuCoordinateur() {
        connecter("coordinateur@ensa.ma");
        var general = observatoireService.observatoire(null, null);
        assertFalse(general.filiereImposee());
        assertFalse(general.filieres().isEmpty());
        assertTrue(general.offres() > 0);
        assertFalse(general.demandees().isEmpty());
        general.demandees().forEach(d -> assertTrue(d.part() > 0 && d.part() <= 100, d.toString()));
        general.manquantes().forEach(m -> assertEquals(m.partOffres() - m.partEtudiants(), m.ecart()));

        connecter("coord.iid@ensa.ma");
        var iid = observatoireService.observatoire(null, 999L); // un autre choix de filière est ignoré
        assertTrue(iid.filiereImposee());
        assertTrue(iid.filieres().isEmpty());
        assertNotEquals("Toutes les filières", iid.filiere());
        assertTrue(iid.offres() <= general.offres());
    }
}
