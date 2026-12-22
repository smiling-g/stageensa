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
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Tests des valeurs ajoutées hors cahier des charges : favoris et taux de compatibilité. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class FonctionnalitesBonusTest {

    @Autowired private FavoriController favoris;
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
        Long id = em.createQuery("select o.id from Offre o where o.statut = :s and o.dateLimite >= current_date", Long.class)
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
        var m = statistiques.statistiques();
        assertEquals(java.util.List.of("etudiants", "entreprises", "offres", "conventions"), java.util.List.copyOf(m.keySet()));
        assertTrue(m.get("etudiants") >= 30);
    }
}
