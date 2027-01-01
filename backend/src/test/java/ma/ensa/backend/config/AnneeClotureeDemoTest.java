package ma.ensa.backend.config;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.soutenance.Soutenance;

/** L'année clôturée de la démonstration est complète, respecte les règles, et n'est jamais ajoutée deux fois. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class AnneeClotureeDemoTest {

    @Autowired
    AnneeClotureeDemo demo;
    @Autowired
    EntityManager em;

    private long compter(String requete) {
        return em.createQuery(requete, Long.class).getSingleResult();
    }

    @Test
    void lAnneeClotureeEstCompleteEtRespecteLesRegles() {
        List<Convention> conventions = em.createQuery("select c from Convention c where c.anneeUniversitaire.libelle = '2025-2026'", Convention.class).getResultList();
        assertEquals(14, conventions.size());
        for (Convention c : conventions) {
            assertNotNull(c.getPdf(), c.getNumero());
            assertNotNull(c.getNoteFinale(), c.getNumero());
            assertFalse(c.getDateFin().isAfter(c.getAnneeUniversitaire().getDateFin()), c.getNumero());
        }
        List<Soutenance> soutenances = em.createQuery("select s from Soutenance s where s.convention.anneeUniversitaire.libelle = '2025-2026'", Soutenance.class).getResultList();
        assertEquals(10, soutenances.size());
        for (Soutenance s : soutenances) {
            assertEquals(3, s.getJury().getMembres().stream().map(m -> m.getEnseignant().getId()).distinct().count(), "trois membres différents (RG38)");
            long encadrant = compter("select a.enseignant.id from Affectation a where a.convention.id = " + s.getConvention().getId());
            assertTrue(s.getJury().getMembres().stream().anyMatch(m -> m.getEnseignant().getId() == encadrant), "l'encadrant est dans le jury");
        }
        assertEquals(10, compter("select count(p) from ProcesVerbal p where p.valide = true and p.soutenance.convention.anneeUniversitaire.libelle = '2025-2026'"));
        assertEquals(14, compter("select count(a) from Attestation a where a.convention.anneeUniversitaire.libelle = '2025-2026'"));
        assertEquals(1, conventions.stream().filter(c -> !c.getAdmis()).count());
        // Les notes déjà annoncées n'ont pas changé
        assertEquals(List.of(15.2, 13.4, 16.8, 11.9, 14.5), conventions.stream().sorted(java.util.Comparator.comparing(Convention::getNumero))
                .limit(5).map(Convention::getNoteFinale).toList());
    }

    /** Hamza, Imane et Omar : leur convention signée n'avait pas de PDF, donc aucun bouton de téléchargement. */
    @Test
    void touteConventionSigneeAUnPdfATelecharger() {
        assertEquals(0, compter("select count(c) from Convention c where c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE"
                + " and (c.pdf is null or c.pdfVierge is null or c.versionSignee is null)"));
    }

    @Test
    void unSecondLancementNAjouteRien() {
        long etudiants = compter("select count(e) from Etudiant e"), journal = compter("select count(j) from JournalAction j"),
                fichiers = compter("select count(f) from Fichier f");
        demo.run();
        assertEquals(etudiants, compter("select count(e) from Etudiant e"));
        assertEquals(journal, compter("select count(j) from JournalAction j"));
        assertEquals(fichiers, compter("select count(f) from Fichier f"));
    }
}
