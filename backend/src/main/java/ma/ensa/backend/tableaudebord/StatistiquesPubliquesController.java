package ma.ensa.backend.tableaudebord;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.EntityManager;

/** Chiffres réels affichés sur la page d'accueil (publics, sans donnée personnelle). */
@RestController
public class StatistiquesPubliquesController {

    private final EntityManager em;

    public StatistiquesPubliquesController(EntityManager em) {
        this.em = em;
    }

    @GetMapping("/api/statistiques-publiques")
    @Transactional(readOnly = true)
    public Map<String, Long> statistiques() {
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("etudiants", compter("select count(e) from Etudiant e"));
        m.put("entreprises", compter("select count(e) from Entreprise e where e.statutCompte = ma.ensa.backend.utilisateur.StatutCompteEntreprise.VALIDE"));
        m.put("offres", compter("select count(o) from Offre o where o.statut in (ma.ensa.backend.offre.StatutOffre.PUBLIEE, ma.ensa.backend.offre.StatutOffre.CLOTUREE)"));
        m.put("conventions", compter("select count(c) from Convention c where c.statut in (ma.ensa.backend.convention.StatutConvention.VALIDEE, ma.ensa.backend.convention.StatutConvention.SIGNEE)"));
        return m;
    }

    private long compter(String jpql) {
        return em.createQuery(jpql, Long.class).getSingleResult();
    }
}
