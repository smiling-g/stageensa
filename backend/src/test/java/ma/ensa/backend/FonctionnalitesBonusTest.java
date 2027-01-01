package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Compatibilite;
import ma.ensa.backend.favori.FavoriController;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.commun.Fichiers;
import org.springframework.mock.web.MockMultipartFile;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Tests des valeurs ajoutées hors cahier des charges : favoris, compatibilité, recommandations et logo d'entreprise. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class FonctionnalitesBonusTest {

    @Autowired private FavoriController favoris;
    @Autowired private OffreService offreService;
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

    private static Competence competence(long id) {
        Competence c = new Competence();
        c.setId(id);
        return c;
    }

    @Test
    void compatibiliteEstLaPartDesCompetencesDemandeesPossedees() {
        var offre = List.of(competence(1), competence(2), competence(3), competence(4));
        assertEquals(50, Compatibilite.taux(List.of(competence(1), competence(3), competence(9)), offre));
        assertEquals(100, Compatibilite.taux(List.of(competence(1), competence(2), competence(3), competence(4)), offre));
        assertEquals(0, Compatibilite.taux(List.of(), offre));
        assertEquals(33, Compatibilite.taux(List.of(competence(1)), List.of(competence(1), competence(2), competence(3))));
        assertNull(Compatibilite.taux(List.of(competence(1)), List.of()), "offre sans compétence : rien à comparer");
    }

    @Test
    void favorisAjoutSansDoublonEtRetrait() {
        connecter("sara.alaoui@usms.ac.ma");
        Long id = em.createQuery("select o.id from Offre o where o.statut = :s and o.dateLimite >= current_date and o.titre = 'PFE Application web de gestion RH'", Long.class)
                .setParameter("s", StatutOffre.PUBLIEE).setMaxResults(1).getSingleResult();
        int avant = favoris.ids().size();
        favoris.ajouter(id);
        favoris.ajouter(id); // pas de doublon
        assertEquals(avant + 1, favoris.ids().size());
        assertTrue(favoris.ids().contains(id));
        favoris.retirer(id);
        assertFalse(favoris.ids().contains(id));
    }

    @Test
    void favoriRefusePourUneOffreNonPublieeRG11() {
        connecter("sara.alaoui@usms.ac.ma");
        Offre brouillon = em.createQuery("select o from Offre o where o.statut <> :s", Offre.class)
                .setParameter("s", StatutOffre.PUBLIEE).setMaxResults(1).getSingleResult();
        BusinessException e = assertThrows(BusinessException.class, () -> favoris.ajouter(brouillon.getId()));
        assertTrue(e.getMessage().contains("RG11"));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private ma.ensa.backend.tableaudebord.StatistiquesPubliquesController statistiques;

    @Test
    void statistiquesPubliquesReelles() {
        var reponse = statistiques.statistiques(null);
        assertTrue(reponse.getHeaders().getCacheControl().contains("s-maxage"), "gardée par le réseau : l'accueil ne réveille pas le serveur");
        assertEquals("*", reponse.getHeaders().getAccessControlAllowOrigin());
        var m = reponse.getBody();
        assertEquals(java.util.List.of("etudiants", "entreprises", "offres", "conventions"), java.util.List.copyOf(m.keySet()));
        assertTrue(m.get("etudiants") >= 30);
    }

    @Test
    void recommandationsDeSaFiliereClasseesParCompatibilite() {
        connecter("sara.alaoui@usms.ac.ma");
        Etudiant sara = (Etudiant) utilisateurRepository.findByEmailIgnoreCase("sara.alaoui@usms.ac.ma").orElseThrow();
        var recos = offreService.recommandees(6);
        assertFalse(recos.isEmpty(), "Sara a des compétences : au moins une offre est recommandée");
        for (int i = 0; i < recos.size(); i++) {
            var r = recos.get(i);
            assertTrue(r.offre().filieres().stream().anyMatch(f -> f.code().equals(sara.getFiliere().getCode())), "RG16 : sa filière seulement");
            assertTrue(r.compatibilite() > 0);
            if (r.offre().type() == TypeOffre.PFE) assertTrue(sara.estEnDerniereAnnee());
            if (i > 0) assertTrue(recos.get(i - 1).compatibilite() >= r.compatibilite(), "classées par compatibilité décroissante");
        }
    }

    @Test
    void logoEntrepriseAccepteSeulementUneVraieImage() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
        assertEquals("image/png", Fichiers.image(new MockMultipartFile("fichier", "logo.png", "image/png", png), "Logo", 1024).getTypeMime());
        var faux = new MockMultipartFile("fichier", "logo.png", "image/png", "pas une image".getBytes());
        assertThrows(BusinessException.class, () -> Fichiers.image(faux, "Logo", 1024));
        var gros = new MockMultipartFile("fichier", "logo.png", "image/png", new byte[2048]);
        assertThrows(BusinessException.class, () -> Fichiers.image(gros, "Logo", 1024));
    }

    @Test
    void pdfAccepteSeulementUnVraiPdf() {
        var vrai = new MockMultipartFile("fichier", "cv.pdf", "application/pdf", "%PDF-1.4\n%%EOF\n".getBytes());
        assertEquals("application/pdf", Fichiers.pdf(vrai, "CV", 1024).getTypeMime());
        // Un document Word (archive « PK ») renommé en .pdf
        var renomme = new MockMultipartFile("fichier", "cv.pdf", "application/pdf", "PK document Word".getBytes());
        var e = assertThrows(BusinessException.class, () -> Fichiers.pdf(renomme, "CV", 1024));
        assertTrue(e.getMessage().contains("n'est pas un vrai PDF"));
    }
}
