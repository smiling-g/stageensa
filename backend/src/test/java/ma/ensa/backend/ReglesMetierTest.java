package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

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
import ma.ensa.backend.candidature.CandidatureService;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.NonAuthentifieException;
import ma.ensa.backend.compte.AuthService;
import ma.ensa.backend.compte.CompteService;
import ma.ensa.backend.compte.dto.CompteDtos.ConnexionRequest;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.tableaudebord.ExportService;
import ma.ensa.backend.tableaudebord.TableauDeBordService;
import ma.ensa.backend.transversal.JournalController;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Tests d'intégration sur le jeu de démonstration (profil local, base H2 en mémoire).
 * Chaque test est annulé à la fin (@Transactional) : la base reste identique pour le test suivant.
 */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class ReglesMetierTest {

    @Autowired private CandidatureService candidatureService;
    @Autowired private TableauDeBordService tableauDeBord;
    @Autowired private JournalController journal;
    @Autowired private ParametreService parametres;
    @Autowired private AuthService authService;
    @Autowired private CompteService compteService;
    @Autowired private ExportService exportService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JwtService jwtService;
    @Autowired private EntityManager em;

    private static final MockMultipartFile CV = new MockMultipartFile("cv", "cv.pdf", "application/pdf", "%PDF-1.4\n%%EOF\n".getBytes());
    private static final MockMultipartFile LETTRE = new MockMultipartFile("lettre", "lettre.pdf", "application/pdf", "%PDF-1.4\n%%EOF\n".getBytes());

    /** Simule la connexion : même jeton JWT que l'application (F1.4). */
    private void connecter(String email) {
        Utilisateur u = utilisateurRepository.findByEmailIgnoreCase(email).orElseThrow();
        var jwt = jwtService.decoder().decode(jwtService.creer(u));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private Long offre(String titre) {
        return em.createQuery("select o.id from Offre o where o.titre = :t", Long.class).setParameter("t", titre).getSingleResult();
    }

    private void postuler(String titre) {
        candidatureService.postuler(offre(titre), "Motivation", CV, LETTRE);
    }

    private static void refusAvecRegle(String regle, Runnable action) {
        BusinessException e = assertThrows(BusinessException.class, action::run);
        assertTrue(e.getMessage().contains(regle), e.getMessage());
    }

    @Test
    void rg15_uneSeuleCandidatureParOffre() {
        connecter("sara.alaoui@usms.ac.ma");
        refusAvecRegle("RG15", () -> postuler("PFE Détection de fraude par Machine Learning"));
    }

    @Test
    void rg16_pfeReserveALaDerniereAnnee_etALaFiliere() {
        connecter("yassine.elidrissi@usms.ac.ma"); // IID, deuxième année
        refusAvecRegle("RG16", () -> postuler("PFE Application web de gestion RH"));
        refusAvecRegle("RG16", () -> postuler("Stage d'été Administration réseaux")); // offre IRIC
    }

    @Test
    void rg17_auPlusCinqCandidaturesActives() {
        assertEquals(5, parametres.entier(ParametreService.CANDIDATURES_MAX_ACTIVES), "valeur du sujet");
        connecter("yassine.elidrissi@usms.ac.ma"); // 2 candidatures actives au départ
        parametres.modifier(ParametreService.CANDIDATURES_MAX_ACTIVES, "2");
        refusAvecRegle("RG17", () -> postuler("Stage d'été Développement d'un intranet"));
        parametres.modifier(ParametreService.CANDIDATURES_MAX_ACTIVES, "3");
        postuler("Stage d'été Développement d'un intranet");
    }

    @Test
    void rg48_anneeClotureeEnLectureSeule() {
        connecter("sara.alaoui@usms.ac.ma");
        refusAvecRegle("RG48", () -> postuler("PFE Portail de suivi des commandes")); // offre de 2025-2026
        Offre archivee = em.find(Offre.class, offre("PFE Portail de suivi des commandes"));
        assertTrue(archivee.getAnneeUniversitaire().isCloturee());
    }

    @Test
    void rg47_tauxDePlacement_signeesSurEtudiantsDeLaFiliere() {
        connecter("coordinateur@ensa.ma");
        var tableau = tableauDeBord.coordinateur(null);
        assertEquals(7, tableau.placementParFiliere().size()); // les 7 filières réelles de l'ENSA Khouribga
        for (var f : tableau.placementParFiliere()) {
            long signees = em.createQuery("""
                    select count(distinct c.candidature.etudiant.id) from Convention c
                    where c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE
                    and c.anneeUniversitaire.id = :a and c.candidature.etudiant.filiere.code = :f""", Long.class)
                    .setParameter("a", tableau.anneeId()).setParameter("f", f.code()).getSingleResult();
            long total = em.createQuery("select count(e) from Etudiant e where e.anneeUniversitaire.id = :a and e.filiere.code = :f", Long.class)
                    .setParameter("a", tableau.anneeId()).setParameter("f", f.code()).getSingleResult();
            assertEquals(signees, f.signees(), f.code());
            assertEquals(total, f.total(), f.code());
            assertEquals(total == 0 ? 0 : Math.round(1000.0 * signees / total) / 10.0, f.taux(), 0.001, f.code());
        }
    }

    @Test
    void rg6_coordinateurDeFiliereNeVoitQueSaFiliere() {
        connecter("coord.gi@ensa.ma");
        var tableau = tableauDeBord.coordinateur(null);
        assertEquals(List.of("GI"), tableau.placementParFiliere().stream().map(f -> f.code()).toList());
    }

    @Test
    void rg6_etudiantSansAccesAuJournalNiAuTableauCoordinateur() {
        connecter("sara.alaoui@usms.ac.ma");
        assertThrows(AccesRefuseException.class, () -> journal.journal(null, null));
        assertThrows(AccesRefuseException.class, () -> tableauDeBord.coordinateur(null));
    }

    @Test
    void f75_lesActionsImportantesSontJournalisees() {
        connecter("yassine.elidrissi@usms.ac.ma");
        postuler("Stage d'été Développement d'un intranet");
        connecter("coordinateur@ensa.ma");
        var lignes = journal.journal("intranet", null);
        assertTrue(lignes.stream().anyMatch(l -> l.action().equals("Candidature") && l.auteur().equals("Yassine El Idrissi")));
    }

    @Test
    void rg1_motDePasseHacheEtIdentifiantsIncorrectsRefuses() {
        Utilisateur u = utilisateurRepository.findByEmailIgnoreCase("sara.alaoui@usms.ac.ma").orElseThrow();
        assertTrue(u.getMotDePasse().startsWith("$2"), "BCrypt");
        assertThrows(NonAuthentifieException.class, () -> authService.connexion(new ConnexionRequest("sara.alaoui@usms.ac.ma", "mauvais", null)));
    }

    @Test
    void coordinateurDeFiliereNeGerePasLesCoordinateurs() {
        Long general = utilisateurRepository.findByEmailIgnoreCase("coordinateur@ensa.ma").orElseThrow().getId();
        connecter("coord.gi@ensa.ma");
        assertThrows(AccesRefuseException.class, () -> compteService.supprimer(general));
        assertThrows(AccesRefuseException.class, () -> compteService.changerActivation(general, false));
    }

    @Test
    void coordinateurGeneralPrincipalJamaisSupprimeNiDesactive() {
        Long principal = utilisateurRepository.findByEmailIgnoreCase("coordinateur@ensa.ma").orElseThrow().getId();
        // Un second coordinateur général tente de retirer le premier
        var second = new ma.ensa.backend.utilisateur.Coordinateur("coord.second@ensa.ma", "Second", "Coordinateur");
        second.setMotDePasse("x");
        utilisateurRepository.save(second);
        connecter("coord.second@ensa.ma");
        refusAvecRegle("principal", () -> compteService.supprimer(principal));
        refusAvecRegle("principal", () -> compteService.changerActivation(principal, false));
    }

    @Test
    void validationDesEntreprisesReserveeAuCoordinateurGeneral() {
        Long attente = utilisateurRepository.findByEmailIgnoreCase("contact@attente-demo.ma").orElseThrow().getId();
        connecter("coord.gi@ensa.ma");
        assertThrows(AccesRefuseException.class, () -> compteService.validerEntreprise(attente));
        assertThrows(AccesRefuseException.class, () -> compteService.refuserEntreprise(attente, "motif"));
        connecter("coordinateur@ensa.ma");
        assertEquals("VALIDE", compteService.validerEntreprise(attente).statutCompte().toString());
    }

    @Test
    void seulLeCoordinateurGeneralCreeDesCoordinateurs() {
        connecter("coord.gi@ensa.ma");
        var req = new ma.ensa.backend.compte.dto.CompteDtos.CompteRequest("pirate@ensa.ma", "Pirate", "Coord", "MotDePasse123", null);
        assertThrows(AccesRefuseException.class, () -> compteService.creerCoordinateur(req));
        connecter("coordinateur@ensa.ma");
        assertNotNull(compteService.creerCoordinateur(req).id());
    }

    @Test
    void rg46UneValeurAbsurdeEstRefusee() {
        for (String[] p : List.of(
                new String[] {ParametreService.CANDIDATURES_MAX_ACTIVES, "-3"}, new String[] {ParametreService.CANDIDATURES_MAX_ACTIVES, "0"},
                new String[] {ParametreService.CANDIDATURES_MAX_ACTIVES, "beaucoup"}, new String[] {ParametreService.NOTE_ADMISSION, "30"},
                new String[] {ParametreService.PLAGIAT_SEUIL_ALERTE, "101"}, new String[] {ParametreService.PONDERATION_JURY, "120"},
                new String[] {"offre.duree_min.PFE", "7"}, new String[] {"offre.duree_max.STAGE_ETE", "1"},
                new String[] {ParametreService.MENTION_BIEN, "17"}, new String[] {ParametreService.MENTION_BIEN, "11"})) {
            int avant = parametres.entier(p[0]);
            assertThrows(BusinessException.class, () -> parametres.modifier(p[0], p[1]), p[0] + " = " + p[1]);
            assertEquals(avant, parametres.entier(p[0]), "la valeur ne change pas");
        }
        parametres.modifier(ParametreService.DELAI_RAPPORT_APRES_FIN_JOURS, "0"); // aucun dépôt après la fin : permis
        assertEquals(0, parametres.entier(ParametreService.DELAI_RAPPORT_APRES_FIN_JOURS));
    }

    @Test
    void rg41LesDeuxPoidsDeLaNoteFontToujoursCent() {
        parametres.modifier(ParametreService.PONDERATION_JURY, "70");
        assertEquals(30, parametres.entier(ParametreService.PONDERATION_TUTEUR));
        parametres.modifier(ParametreService.PONDERATION_TUTEUR, "45");
        assertEquals(55, parametres.entier(ParametreService.PONDERATION_JURY));
    }

    @Test
    void exportsCsvF74RespectentLaFiliere() {
        connecter("coordinateur@ensa.ma");
        String general = new String(exportService.conventions(null).contenu(), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(general.startsWith("\uFEFFN° convention;Statut;"), general.substring(0, 40));
        connecter("coord.gi@ensa.ma");
        var gi = exportService.conventions(null);
        String texte = new String(gi.contenu(), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(gi.nom().startsWith("conventions-GI-"), gi.nom());
        // RG6 : chaque ligne de données concerne la filière GI
        texte.lines().skip(1).forEach(l -> assertEquals("GI", l.split(";")[4], l));
        assertTrue(general.lines().count() >= texte.lines().count());
        String sansStage = new String(exportService.etudiantsSansStage(null).contenu(), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(sansStage.contains("N° étudiant;Nom;Prénom"));
        assertNotNull(exportService.soutenances(null));
    }
}
