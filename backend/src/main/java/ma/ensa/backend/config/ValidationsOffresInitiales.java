package ma.ensa.backend.config;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.StatutValidationFiliere;
import ma.ensa.backend.offre.ValidationFiliere;

/**
 * F2.3 : la validation se fait désormais filière par filière. Les offres déjà soumises avant ce changement n'ont
 * pas encore de lignes de validation : on les crée une seule fois, d'après leur statut. Une offre déjà publiée
 * (ou clôturée) reste visible pour toutes ses filières, une offre en attente attend la décision de chaque filière,
 * une offre refusée reste refusée. Ne supprime rien et ne touche pas aux offres qui ont déjà leurs lignes.
 */
@Component
@org.springframework.core.annotation.Order(20)
public class ValidationsOffresInitiales implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ValidationsOffresInitiales.class);

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Offre> sansLignes = em.createQuery(
                "select o from Offre o where o.statut <> :brouillon and o.validations is empty", Offre.class)
                .setParameter("brouillon", StatutOffre.BROUILLON).getResultList();
        for (Offre o : sansLignes) {
            StatutValidationFiliere statut = switch (o.getStatut()) {
                case PUBLIEE, CLOTUREE -> StatutValidationFiliere.VALIDEE;
                case REFUSEE -> StatutValidationFiliere.REFUSEE;
                default -> StatutValidationFiliere.EN_ATTENTE;
            };
            o.getFilieres().forEach(f -> {
                ValidationFiliere v = new ValidationFiliere(o, f, statut);
                if (statut == StatutValidationFiliere.REFUSEE) v.setMotif(o.getMotifRefus());
                o.getValidations().add(v);
            });
        }
        if (!sansLignes.isEmpty()) LOG.info("Validation par filière : {} offre(s) existante(s) mises à jour", sansLignes.size());
    }
}
