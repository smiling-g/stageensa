package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ma.ensa.backend.candidature.Candidature;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.soutenance.*;
import ma.ensa.backend.suivi.EvaluationTuteur;
import ma.ensa.backend.transversal.ParametreService;

/** Test unitaire avec Mockito : RG41 (60 % jury, 40 % tuteur), RG42 (admission, mentions), RG46 (paramètres). */
class NoteFinaleServiceTest {

    private static final Map<String, Integer> PARAMETRES = Map.of(
            ParametreService.PONDERATION_JURY, 60, ParametreService.PONDERATION_TUTEUR, 40,
            ParametreService.NOTE_ADMISSION, 10, ParametreService.MENTION_ASSEZ_BIEN, 12,
            ParametreService.MENTION_BIEN, 14, ParametreService.MENTION_TRES_BIEN, 16);

    private NoteFinaleService service;

    @BeforeEach
    void preparer() {
        // Mockito remplace la table de paramètres : pas besoin de base de données
        ParametreService parametres = mock(ParametreService.class);
        when(parametres.entier(anyString())).thenAnswer(i -> PARAMETRES.get(i.<String>getArgument(0)));
        service = new NoteFinaleService(parametres);
    }

    private static Convention convention(TypeOffre type) {
        Offre o = new Offre();
        o.setType(type);
        Candidature c = new Candidature();
        c.setOffre(o);
        Convention conv = new Convention();
        conv.setCandidature(c);
        return conv;
    }

    private static EvaluationTuteur evaluation(double moyenne) {
        EvaluationTuteur e = mock(EvaluationTuteur.class);
        when(e.calculerMoyenne()).thenReturn(moyenne);
        return e;
    }

    private static Soutenance soutenance(Double... notes) {
        Jury jury = new Jury();
        for (Double n : notes) {
            MembreJury m = new MembreJury();
            m.setNote(n);
            jury.getMembres().add(m);
        }
        Soutenance s = new Soutenance();
        s.setJury(jury);
        return s;
    }

    @Test
    void pfe_60pourcentJury_40pourcentTuteur() {
        Convention c = convention(TypeOffre.PFE);
        service.calculer(c, evaluation(12), soutenance(15.0, 14.0, 16.0));
        assertEquals(13.8, c.getNoteFinale(), 0.001); // 0,6 x 15 + 0,4 x 12
        assertTrue(c.getAdmis());
        assertEquals(Mention.ASSEZ_BIEN, c.getMention());
    }

    @Test
    void autreStage_noteFinaleEgaleEvaluationTuteur() {
        Convention c = convention(TypeOffre.STAGE_ETE);
        service.calculer(c, evaluation(14.5), null);
        assertEquals(14.5, c.getNoteFinale(), 0.001);
        assertEquals(Mention.BIEN, c.getMention());
    }

    @Test
    void sousDix_nonAdmis_sansMention() {
        Convention c = convention(TypeOffre.STAGE_INITIATION);
        service.calculer(c, evaluation(9.99), null);
        assertFalse(c.getAdmis());
        assertNull(c.getMention());
    }

    @Test
    void seuilsDeMention_bornesIncluses() {
        Convention dix = convention(TypeOffre.STAGE_ETE);
        service.calculer(dix, evaluation(10), null);
        assertEquals(Mention.PASSABLE, dix.getMention());
        Convention seize = convention(TypeOffre.STAGE_ETE);
        service.calculer(seize, evaluation(16), null);
        assertEquals(Mention.TRES_BIEN, seize.getMention());
    }

    @Test
    void pfe_sansLesTroisNotesDuJury_pasDeNoteFinale() {
        Convention c = convention(TypeOffre.PFE);
        service.calculer(c, evaluation(15), soutenance(15.0, null, 12.0));
        assertNull(c.getNoteFinale());
    }
}
