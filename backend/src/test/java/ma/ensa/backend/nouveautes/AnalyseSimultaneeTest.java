package ma.ensa.backend.nouveautes;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.plagiat.AnalysePlagiatRepository;
import ma.ensa.backend.plagiat.PlagiatService;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Plusieurs résultats anti-plagiat demandés en même temps (pastilles d'une liste, double chargement d'une page) :
 * aucune erreur, et une seule analyse enregistrée par rapport.
 */
@SpringBootTest
@ActiveProfiles("local")
class AnalyseSimultaneeTest {

    @Autowired private PlagiatService plagiatService;
    @Autowired private AnalysePlagiatRepository analyseRepository;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JwtService jwtService;
    @Autowired private EntityManager em;

    @Test
    void desDemandesSimultaneesNeCreentPasDeDoublon() throws Exception {
        analyseRepository.deleteAll(); // comme juste après un dépôt : rien n'est encore analysé
        var coord = utilisateurRepository.findByEmailIgnoreCase("coordinateur@ensa.ma").orElseThrow();
        var jeton = new JwtAuthenticationToken(jwtService.decoder().decode(jwtService.creer(coord)));
        List<Long> conventions = em.createQuery("select r.convention.id from RapportFinal r", Long.class).getResultList();
        assertTrue(conventions.size() >= 2);

        ExecutorService pool = Executors.newFixedThreadPool(6);
        CountDownLatch depart = new CountDownLatch(1);
        List<Future<?>> taches = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Long id = conventions.get(i % conventions.size());
            boolean tableau = i == 5;
            taches.add(pool.submit(() -> {
                SecurityContextHolder.getContext().setAuthentication(jeton);
                try {
                    depart.await();
                    return tableau ? plagiatService.tableau(null) : plagiatService.consulter(id);
                } finally {
                    SecurityContextHolder.clearContext();
                }
            }));
        }
        depart.countDown();
        for (Future<?> t : taches) assertNotNull(t.get()); // une erreur ferait échouer get()
        pool.shutdown();
        assertEquals(conventions.size(), analyseRepository.count(), "une seule analyse par rapport");
    }
}
