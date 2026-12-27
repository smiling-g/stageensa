package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.compte.AuthService;
import ma.ensa.backend.compte.MotDePasseOublieService;
import ma.ensa.backend.compte.dto.CompteDtos.ConnexionRequest;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.transversal.EmailService;

/** Mot de passe oublié, e-mails (F7.1) et filtre « entreprise » du catalogue (F2.4). */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class MotDePasseEtFiltreTest {

    @Autowired private MotDePasseOublieService motDePasseOublie;
    @Autowired private AuthService authService;
    @Autowired private OffreService offreService;
    @MockitoBean private EmailService emailService;

    private static final String SARA = "sara.alaoui@usms.ac.ma";

    private String lienEnvoyeA(String email) {
        ArgumentCaptor<String> lien = ArgumentCaptor.forClass(String.class);
        verify(emailService).envoyer(eq(email), contains("mot de passe"), anyString(), anyString(), anyString(), lien.capture());
        return lien.getValue();
    }

    @Test
    void lienDeReinitialisationAUsageUnique() {
        when(emailService.getSiteUrl()).thenReturn("http://test");
        motDePasseOublie.demander(SARA);
        String lien = lienEnvoyeA(SARA);
        assertTrue(lien.startsWith("http://test/reinitialiser-mot-de-passe?jeton="), lien);
        String jeton = lien.substring(lien.indexOf("jeton=") + 6);

        motDePasseOublie.reinitialiser(jeton, "NouveauMotDePasse1");
        assertNotNull(authService.connexion(new ConnexionRequest(SARA, "NouveauMotDePasse1", null)).token());
        // Le même lien ne sert pas deux fois
        assertThrows(BusinessException.class, () -> motDePasseOublie.reinitialiser(jeton, "EncoreUnAutre12"));
    }

    @Test
    void uneNouvelleDemandeAnnuleLAncienLien() {
        when(emailService.getSiteUrl()).thenReturn("http://test");
        motDePasseOublie.demander(SARA);
        String premier = lienEnvoyeA(SARA);
        reset(emailService);
        when(emailService.getSiteUrl()).thenReturn("http://test");
        motDePasseOublie.demander(SARA);
        String jetonAncien = premier.substring(premier.indexOf("jeton=") + 6);
        assertThrows(BusinessException.class, () -> motDePasseOublie.reinitialiser(jetonAncien, "NouveauMotDePasse1"));
    }

    @Test
    void adresseInconnueAucunEmailEtAucuneErreur() {
        assertDoesNotThrow(() -> motDePasseOublie.demander("personne@inconnu.ma"));
        verify(emailService, never()).envoyer(anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void jetonInventeRefuse() {
        assertThrows(BusinessException.class, () -> motDePasseOublie.reinitialiser("jeton-invente", "NouveauMotDePasse1"));
    }

    @Test
    void filtreEntrepriseF24() {
        var entreprises = offreService.entreprisesDuCatalogue();
        assertFalse(entreprises.isEmpty());
        var atlas = entreprises.stream().filter(e -> e.raisonSociale().equals("Atlas Digital")).findFirst().orElseThrow();
        var page = offreService.catalogue(null, null, atlas.id(), null, null, null, 0, 50);
        assertFalse(page.contenu().isEmpty());
        assertTrue(page.contenu().stream().allMatch(o -> o.entreprise().id().equals(atlas.id())));
        // Le mot-clé cherche aussi dans le nom de l'entreprise
        var parNom = offreService.catalogue(null, null, null, null, null, "atlas digital", 0, 50);
        assertEquals(page.totalElements(), parNom.totalElements());
    }

    @Test
    void emailDesactiveNEnvoieRien() {
        JavaMailSender sender = mock(JavaMailSender.class);
        new EmailService(sender, false, "Test <t@example.com>", "", "http://test")
                .envoyer("x@example.com", "Sujet", "Bonjour", "Texte", "Bouton", "http://test/lien");
        verifyNoInteractions(sender);
    }

    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED) // hors transaction : envoi immédiat
    void emailSeulementPourLesEvenementsImportants() {
        JavaMailSender sender = mock(JavaMailSender.class);
        when(sender.createMimeMessage()).thenReturn(new jakarta.mail.internet.MimeMessage((jakarta.mail.Session) null));
        EmailService service = new EmailService(sender, true, "Test <t@example.com>", "", "http://test");
        var sara = new ma.ensa.backend.utilisateur.Coordinateur("x.y@ensa.ma", "X", "Y"); // vraie adresse (pas de démo)
        service.notification(sara, "COMMENTAIRE", "Nouveau commentaire");
        verify(sender, never()).createMimeMessage();
        service.notification(sara, "CANDIDATURE_ACCEPTEE", "Acceptée");
        verify(sender).send(any(jakarta.mail.internet.MimeMessage.class));
    }

    @Test
    void celluleCsvProtegee() {
        assertEquals("'=SOMME(A1)", ma.ensa.backend.tableaudebord.ExportServiceAcces.cellule("=SOMME(A1)"));
        assertEquals("\"a;b\"", ma.ensa.backend.tableaudebord.ExportServiceAcces.cellule("a;b"));
    }
}
