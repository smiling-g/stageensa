package ma.ensa.backend.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.assistant.dto.AssistantRequest;
import ma.ensa.backend.assistant.dto.AssistantResponse;
import ma.ensa.backend.assistant.dto.Echange;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Ajout hors cahier des charges : l'assistant Nis.
 * Le vrai modèle de langage est remplacé par un faux : aucun appel réseau, aucun coût, résultats reproductibles.
 */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class AssistantTest {

    @Autowired private BaseConnaissances base;
    @Autowired private RechercheFiches recherche;
    @Autowired private ContexteUtilisateur contexte;
    @Autowired private ParametreService parametreService;
    @Autowired private UtilisateurCourant utilisateurCourant;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private JwtService jwtService;

    /** Faux modèle : garde ce qu'on lui envoie et renvoie une réponse fixe. */
    static class FauxModele implements ModeleLangage {
        boolean disponible = true;
        boolean enPanne;
        String consignes;
        String message;
        List<Echange> historique = new ArrayList<>();

        @Override
        public boolean disponible() {
            return disponible;
        }

        @Override
        public String service() {
            return "Test";
        }

        @Override
        public String repondre(String consignes, List<Echange> historique, String message) {
            this.consignes = consignes;
            this.historique = historique;
            this.message = message;
            if (enPanne) throw new AssistantIndisponibleException("limite atteinte");
            return "Réponse de test.";
        }
    }

    private final FauxModele faux = new FauxModele();

    private AssistantService service() {
        return new AssistantService(faux, recherche, contexte, parametreService, utilisateurCourant, true);
    }

    private void connecter(String email) {
        var u = utilisateurRepository.findByEmailIgnoreCase(email).orElseThrow();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwtService.decoder().decode(jwtService.creer(u))));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private List<String> titres(String question, Role role) {
        return recherche.chercher(question, role, AssistantService.FICHES_MAX).stream().map(FicheConnaissance::titre).toList();
    }

    // ---------- Base de connaissances et recherche ----------

    @Test
    void laBaseDeConnaissancesEstLueEtSesParametresExistent() {
        assertTrue(base.fiches().size() >= 30, "toutes les fiches sont lues");
        AssistantService s = service();
        for (FicheConnaissance f : base.fiches()) {
            assertFalse(f.texte().isBlank(), f.titre());
            // Une faute de frappe dans {cle} ferait échouer entier() : chaque paramètre cité doit exister
            String texte = s.parametres(f.texte());
            assertFalse(texte.contains("{"), "paramètre non remplacé dans : " + f.titre());
        }
        String postuler = base.fiches().stream().filter(f -> f.titre().equals("Postuler à une offre")).findFirst().orElseThrow().texte();
        assertTrue(s.parametres(postuler).contains(String.valueOf(parametreService.entier(ParametreService.CANDIDATURES_MAX_ACTIVES))),
                "la valeur actuelle du paramètre est donnée à Nis");
    }

    @Test
    void laRechercheRetrouveLesFichesProchesDeLaQuestion() {
        assertEquals("Postuler à une offre", titres("Combien de candidatures je peux envoyer en même temps ?", Role.ETUDIANT).get(0));
        assertTrue(titres("Comment déposer ma convention signée ?", Role.ETUDIANT).contains("Faire signer et déposer la convention"));
        assertTrue(titres("Quelle est la durée d'un PFE ?", Role.ETUDIANT).contains("Les types de stage et leur durée"));
        assertTrue(titres("J'ai oublié mon mot de passe", Role.ENTREPRISE).contains("Mot de passe oublié"));
        assertTrue(titres("Comment est calculée la note finale ?", Role.ENSEIGNANT).contains("Le calcul de la note finale et la mention"));
        assertTrue(titres("Les étudiants sans encadrant", Role.COORDINATEUR).contains("L'encadrant pédagogique"));
        assertTrue(titres("Qu'est-ce que j'ai à traiter ?", Role.COORDINATEUR).contains("Le tableau de bord du coordinateur"));
        assertFalse(titres("Qu'est-ce que j'ai à traiter ?", Role.COORDINATEUR).contains("Filière et année demandées pour postuler"),
                "le mot « qu' » ne compte pas");
    }

    /** Évaluation sur environ 80 questions courantes. Sans IA, Nis n'affiche que la première fiche ; avec IA, il en reçoit quatre. */
    @Test
    void laBonneFicheArriveEnPremierSurLesQuestionsCourantes() throws IOException {
        List<String> questions;
        try (InputStream f = getClass().getResourceAsStream("/assistant/questions.txt")) {
            questions = new String(f.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank() && !l.startsWith("#")).toList();
        }
        assertTrue(questions.size() >= 60);
        List<String> rates = new ArrayList<>();
        for (String ligne : questions) {
            String[] q = ligne.split(" \\| ");
            List<String> trouvees = titres(q[1], Role.valueOf(q[0]));
            assertTrue(trouvees.contains(q[2]), "fiche absente des quatre premières : " + ligne + " -> " + trouvees);
            if (!trouvees.get(0).equals(q[2])) rates.add(q[1] + " -> " + trouvees.get(0));
        }
        assertTrue(rates.size() <= 1, "première fiche fausse : " + rates);
    }

    @Test
    void laRechercheIgnoreLesAccentsLesMajusculesEtLePluriel() {
        assertEquals(titres("la soutenance", Role.ETUDIANT), titres("SOUTENANCES", Role.ETUDIANT));
        assertEquals(titres("évaluation du tuteur", Role.ETUDIANT), titres("evaluation tuteurs", Role.ETUDIANT));
    }

    @Test
    void laRechercheRespecteLeRoleEtNeRenvoieRienHorsSujet() {
        assertTrue(titres("l'observatoire des compétences", Role.COORDINATEUR).contains("L'observatoire des compétences"));
        assertFalse(titres("l'observatoire des compétences", Role.ETUDIANT).contains("L'observatoire des compétences"),
                "une fiche réservée au coordinateur n'est pas donnée à un étudiant");
        assertTrue(titres("recette du couscous aux légumes", Role.ETUDIANT).isEmpty());
        assertTrue(titres("", Role.ETUDIANT).isEmpty());
    }

    // ---------- Données de l'utilisateur ----------

    @Test
    void lesDonneesEnvoyeesSontCellesDeLUtilisateurSansCoordonnees() {
        connecter("sara.alaoui@usms.ac.ma");
        String d = contexte.decrire();
        assertTrue(d.contains("Sara"));
        assertTrue(d.contains("Candidatures actives"));
        assertFalse(d.contains("@"), "aucune adresse e-mail");
        assertFalse(d.contains("2201234"), "pas de numéro étudiant");
        assertFalse(d.contains("Hamza") || d.contains("Imane"), "aucune donnée d'un autre étudiant");
        assertFalse(d.contains("SOUMISE") || d.contains("EN_EXAMEN") || d.contains("A_VALIDER"), "les statuts sont écrits comme sur le site");
    }

    @Test
    void chaqueRoleObtientUnResumeDeSaSituation() {
        for (String email : List.of("rh@ocp-demo.ma", "youssef.tazi@ensa.ma", "coordinateur@ensa.ma")) {
            connecter(email);
            String d = contexte.decrire();
            assertTrue(d.startsWith("Profil :"), email);
            assertTrue(d.lines().count() > 2, "plusieurs informations pour " + email);
            assertFalse(d.contains("@"), "aucune adresse e-mail pour " + email);
        }
    }

    // ---------- Service ----------

    @Test
    void uneQuestionEstEnvoyeeAvecLesFichesEtLesDonnees() {
        connecter("sara.alaoui@usms.ac.ma");
        AssistantResponse r = service().repondre(new AssistantRequest("Combien de candidatures me reste-t-il ?", List.of()));
        assertEquals("Réponse de test.", r.reponse());
        assertTrue(r.sources().contains("Postuler à une offre"));
        assertTrue(faux.message.contains("<fiches>") && faux.message.contains("<donnees_utilisateur>"));
        assertTrue(faux.message.contains("Sara"));
        assertTrue(faux.message.endsWith("Question : Combien de candidatures me reste-t-il ?"));
        assertFalse(faux.message.contains("{candidature."), "les paramètres sont remplacés par leur valeur");
        assertTrue(faux.consignes.contains("Nis"));
    }

    @Test
    void lHistoriqueEstLimiteAuxDerniersEchanges() {
        connecter("sara.alaoui@usms.ac.ma");
        List<Echange> long_ = new ArrayList<>(IntStream.rangeClosed(1, 10).mapToObj(i -> new Echange("question " + i, "réponse " + i)).toList());
        long_.add(new Echange("", "invalide"));
        long_.add(null);
        service().repondre(new AssistantRequest("Et ensuite ?", long_));
        assertEquals(AssistantService.HISTORIQUE_MAX, faux.historique.size());
        assertEquals("question 10", faux.historique.get(faux.historique.size() - 1).question());
    }

    @Test
    void uneQuestionVideOuTropLongueEstRefusee() {
        connecter("sara.alaoui@usms.ac.ma");
        AssistantService s = service();
        assertThrows(BusinessException.class, () -> s.repondre(new AssistantRequest("   ", null)));
        assertThrows(BusinessException.class, () -> s.repondre(null));
        assertThrows(BusinessException.class, () -> s.repondre(new AssistantRequest("a".repeat(AssistantService.QUESTION_MAX + 1), null)));
        assertTrue(faux.message == null, "rien n'est envoyé au modèle");
    }

    @Test
    void sansCleOuEnPanneNisRepondSansIa() {
        connecter("sara.alaoui@usms.ac.ma");
        AssistantService s = service();
        assertEquals("Test", s.serviceIa());
        faux.enPanne = true;
        AssistantResponse panne = s.repondre(new AssistantRequest("Combien de candidatures me reste-t-il ?", null));
        assertFalse(panne.ia());
        assertTrue(panne.reponse().contains("Candidatures actives : 2 sur 5"), panne.reponse());

        // La règle affichée répond à la question actuelle, pas à la précédente
        AssistantResponse suite = s.repondre(new AssistantRequest("Comment est calculée ma note finale ?",
                List.of(new Echange("Où en est ma convention ?", "Aucune convention."))));
        assertTrue(suite.reponse().contains("Le calcul de la note finale et la mention :"), suite.reponse());

        faux.disponible = false;
        faux.message = null;
        assertEquals("", s.serviceIa());
        AssistantResponse r = s.repondre(new AssistantRequest("Où en est ma convention ?", null));
        assertFalse(r.ia());
        assertTrue(r.reponse().startsWith("Dans ton dossier :\nConventions de stage"), r.reponse());
        assertFalse(r.reponse().contains("{"), "les paramètres sont remplacés par leur valeur");
        assertTrue(faux.message == null, "rien n'est envoyé au modèle");
        assertTrue(s.repondre(new AssistantRequest("recette du couscous", null)).reponse().startsWith("Je n'ai pas trouvé"));
    }

    @Test
    void lAssistantPeutEtreDesactive() {
        connecter("sara.alaoui@usms.ac.ma");
        AssistantService s = new AssistantService(faux, recherche, contexte, parametreService, utilisateurCourant, false);
        assertFalse(s.active());
        assertThrows(AssistantIndisponibleException.class, () -> s.repondre(new AssistantRequest("Bonjour", null)));
    }

    @Test
    void leNombreDeQuestionsParJourEstLimite() {
        connecter("coordinateur@ensa.ma");
        parametreService.modifier(ParametreService.ASSISTANT_QUESTIONS_JOUR, "2");
        connecter("sara.alaoui@usms.ac.ma");
        AssistantService s = service();
        s.repondre(new AssistantRequest("Où en est ma convention ?", null));
        s.repondre(new AssistantRequest("Et mes candidatures ?", null));
        BusinessException e = assertThrows(BusinessException.class, () -> s.repondre(new AssistantRequest("Encore une ?", null)));
        assertTrue(e.getMessage().contains("2 questions"));
        // Le compteur est propre à chaque personne
        connecter("hamza.rami@usms.ac.ma");
        assertEquals("Réponse de test.", s.repondre(new AssistantRequest("Où en est ma convention ?", null)).reponse());
    }
}
