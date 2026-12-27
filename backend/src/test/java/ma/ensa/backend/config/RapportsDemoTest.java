package ma.ensa.backend.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import ma.ensa.backend.plagiat.ComparaisonTextes;
import ma.ensa.backend.plagiat.ComparaisonTextes.Resultat;
import ma.ensa.backend.plagiat.ComparaisonTextes.Texte;
import ma.ensa.backend.plagiat.ExtractionPdf;

/** Les rapports de démonstration montrent bien une copie partielle (trois paragraphes repris). */
class RapportsDemoTest {

    @Test
    void laCopiePartielleEstDetectee() throws Exception {
        byte[] original = RapportsDemo.original("Étudiante A", "Informatique et Ingénierie des Données", "2026-2027");
        byte[] copie = RapportsDemo.copiePartielle("Étudiant B", "Informatique et Ingénierie des Données", "2026-2027");
        Files.write(Path.of("target/rapport-demo-original.pdf"), original);
        Files.write(Path.of("target/rapport-demo-copie.pdf"), copie);
        Texte t = Texte.de(ExtractionPdf.texte(copie));
        Resultat r = ComparaisonTextes.comparer(t, Texte.de(ExtractionPdf.texte(original)));
        double taux = r.motsCommuns() * 100.0 / t.nombreMots();
        System.out.println("DEMO taux=" + taux + " passages=" + r.passages().size() + " mots=" + t.nombreMots());
        assertTrue(taux > 25 && taux < 50, "taux " + taux);
        assertEquals(1, r.passages().size(), "les trois paragraphes qui se suivent forment un seul passage");
    }
}
