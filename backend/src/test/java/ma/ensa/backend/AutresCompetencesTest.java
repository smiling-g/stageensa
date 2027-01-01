package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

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
import ma.ensa.backend.compte.ProfilService;
import ma.ensa.backend.compte.dto.CompteDtos.ProfilEtudiantRequest;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.offre.dto.OffreRequest;
import ma.ensa.backend.referentiel.Competence;
import ma.ensa.backend.referentiel.CompetenceRepository;
import ma.ensa.backend.referentiel.CompetenceService;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Case « Autre » des compétences (hors cahier des charges) : ajout sans doublon, et liste commune protégée. */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class AutresCompetencesTest {

    @Autowired private CompetenceService competences;
    @Autowired private CompetenceRepository competenceRepository;
    @Autowired private ProfilService profil;
    @Autowired private OffreService offres;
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

    private List<String> noms(String... ajouts) {
        return competences.choisies(null, List.of(ajouts)).stream().map(Competence::getNom).sorted().toList();
    }

    private List<String> proposees() {
        return competences.proposees().stream().map(Competence::getNom).toList();
    }

    @Test
    void nomDejaConnuRepriseSansDoublon() {
        long avant = competenceRepository.count();
        assertEquals(List.of("Cybersécurité", "Machine Learning", "Spring Boot"), noms("machine-learning", "CYBERSECURITE", " springboot ", "Spring  boot"));
        assertEquals(avant, competenceRepository.count(), "rien n'est créé");
        assertEquals(List.of("Power BI"), noms("power  BI", "PowerBI"));
        assertEquals(avant + 1, competenceRepository.count(), "une seule création");
    }

    @Test
    void nomsTechniquesAcceptesEtSaisiesAbsurdesRefusees() {
        assertEquals(List.of(".NET", "C", "C#", "C++", "CI/CD", "Node.js", "R&D"), noms("C", "C++", "C#", ".NET", "node.js", "CI/CD", "R&D"));
        for (String faux : List.of("", "   ", "123", "<b>Java</b>", "!!!", "x".repeat(41), "a\u0000b")) {
            assertThrows(BusinessException.class, () -> noms(faux), faux);
        }
        assertThrows(BusinessException.class, () -> competences.choisies(null, java.util.Collections.nCopies(11, "Go")));
    }

    @Test
    void etudiantAjouteUneCompetenceVisibleDansSonProfilSeulement() {
        connecter("sara.alaoui@usms.ac.ma");
        var avant = profil.profil();
        var apres = profil.modifierEtudiant(new ProfilEtudiantRequest(avant.competenceIds(), List.of("Kubernetes"), null));
        em.flush();
        assertEquals(avant.competences().size() + 1, apres.competences().size());
        int i = apres.competences().indexOf("Kubernetes");
        assertEquals(competenceRepository.findByNomIgnoreCase("Kubernetes").orElseThrow().getId(), apres.competenceIds().get(i), "noms et identifiants dans le même ordre");
        assertFalse(proposees().contains("Kubernetes"), "pas proposée à tous sans relecture");
        // Nouvel enregistrement avec les seuls identifiants : elle reste
        assertTrue(profil.modifierEtudiant(new ProfilEtudiantRequest(apres.competenceIds(), null, null)).competences().contains("Kubernetes"));
        // Décochée : elle part
        assertFalse(profil.modifierEtudiant(new ProfilEtudiantRequest(avant.competenceIds(), null, null)).competences().contains("Kubernetes"));
    }

    @Test
    void competenceDUneOffreProposeeATousUneFoisPubliee() {
        connecter("rh@ocp-demo.ma");
        LocalDate debut = LocalDate.now().plusMonths(2);
        Long java = competenceRepository.findByNomIgnoreCase("Java").orElseThrow().getId();
        var o = offres.creer(new OffreRequest("PFE Supervision", "Missions", TypeOffre.PFE, 4, debut, debut.plusMonths(4), "Khouribga", 1,
                debut.minusDays(10), Set.of(), Set.of(java), List.of("Grafana")));
        em.flush();
        assertEquals(Set.of("Java", "Grafana"), Set.copyOf(o.competences().stream().map(c -> c.nom()).toList()));
        assertFalse(proposees().contains("Grafana"), "brouillon : pas encore relu par un coordinateur");
        em.find(Offre.class, o.id()).setStatut(StatutOffre.PUBLIEE);
        em.flush();
        assertTrue(proposees().contains("Grafana"));
        assertEquals(proposees().size(), Set.copyOf(proposees()).size(), "sans doublon");
    }
}
