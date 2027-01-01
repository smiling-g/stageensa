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
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.MessagesUtilisateur;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.compte.CompteService;
import ma.ensa.backend.compte.EtudiantReferenceRepository;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceRequest;
import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.dto.OffreResponse;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/**
 * Validation des offres filière par filière, catalogue limité à la filière de l'étudiant, gestion de la liste
 * de l'école un étudiant à la fois, et messages d'erreur sans numéros de règles.
 */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class ValidationParFiliereTest {

    private static final String SARA = "sara.alaoui@usms.ac.ma"; // IID, troisième année

    @Autowired private OffreService offreService;
    @Autowired private CompteService compteService;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private EtudiantReferenceRepository referenceRepository;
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

    // Offre de démonstration IID + GI validée par le coordinateur GI seulement
    private Offre offreValideePourGiSeulement() {
        return em.createQuery("select o from Offre o where o.titre like 'PFE Assistant conversationnel%'", Offre.class).getSingleResult();
    }

    private String etudiantGiDeDerniereAnnee() {
        return em.createQuery("select e from Etudiant e where e.filiere.code = 'GI' and e.actif = true", Etudiant.class)
                .getResultList().stream().filter(Etudiant::estEnDerniereAnnee).findFirst().orElseThrow().getEmail();
    }

    private List<Long> catalogue() {
        return offreService.catalogue(null, null, null, null, null, null, 0, 50).contenu().stream().map(OffreResponse::id).toList();
    }

    @Test
    void unEtudiantNeVoitQueLesOffresDeSaFiliere() {
        connecter(SARA);
        var offres = offreService.catalogue(null, null, null, null, null, null, 0, 50).contenu();
        assertFalse(offres.isEmpty());
        assertTrue(offres.stream().allMatch(o -> o.filieres().stream().anyMatch(f -> f.code().equals("IID"))), "seulement IID");
        // En troisième année, seulement des PFE (RG16 renforcée)
        assertTrue(offres.stream().allMatch(o -> o.type() == ma.ensa.backend.offre.TypeOffre.PFE));
        // Le filtre « filière » envoyé par le navigateur est ignoré pour un étudiant
        Long gi = em.createQuery("select f.id from Filiere f where f.code = 'GI'", Long.class).getSingleResult();
        assertTrue(offreService.catalogue(null, null, null, null, gi, null, 0, 50).contenu().stream()
                .allMatch(o -> o.filieres().stream().anyMatch(f -> f.code().equals("IID"))));
    }

    @Test
    void offreValideeParGiVisiblePourGiSeulementJusquALaDecisionIid() {
        Offre offre = offreValideePourGiSeulement();
        assertEquals(StatutOffre.PUBLIEE, offre.getStatut());

        connecter(etudiantGiDeDerniereAnnee());
        assertTrue(catalogue().contains(offre.getId()), "visible pour GI");

        connecter(SARA);
        assertFalse(catalogue().contains(offre.getId()), "pas encore pour IID");
        assertThrows(ResourceNotFoundException.class, () -> offreService.detail(offre.getId()));

        // Le coordinateur IID refuse : l'offre reste publiée pour GI, toujours invisible pour IID
        connecter("coord.iid@ensa.ma");
        assertTrue(offreService.enAttente().stream().anyMatch(o -> o.id().equals(offre.getId())));
        offreService.refuser(offre.getId(), "Sujet trop éloigné de la filière");
        assertEquals(StatutOffre.PUBLIEE, offre.getStatut());
        assertThrows(BusinessException.class, () -> offreService.valider(offre.getId()), "décision déjà prise");
        connecter(SARA);
        assertFalse(catalogue().contains(offre.getId()));
        connecter(etudiantGiDeDerniereAnnee());
        assertTrue(catalogue().contains(offre.getId()));
    }

    @Test
    void validationIidRendLOffreVisiblePourIid() {
        Offre offre = offreValideePourGiSeulement();
        connecter("coord.iid@ensa.ma");
        offreService.valider(offre.getId());
        connecter(SARA);
        assertTrue(catalogue().contains(offre.getId()));
        assertNotNull(offreService.detail(offre.getId()));
    }

    @Test
    void offreRefuseeSeulementQuandToutesSesFilieresLaRefusent() {
        Offre offre = em.createQuery("select o from Offre o where o.titre = 'Stage d''été Cybersécurité'", Offre.class).getSingleResult();
        assertEquals(StatutOffre.EN_ATTENTE, offre.getStatut());
        connecter("coord.iric@ensa.ma");
        offreService.refuser(offre.getId(), "Missions à préciser");
        assertEquals(StatutOffre.EN_ATTENTE, offre.getStatut(), "GI doit encore décider");
        connecter("coord.gi@ensa.ma");
        offreService.refuser(offre.getId(), "Encadrement non précisé");
        assertEquals(StatutOffre.REFUSEE, offre.getStatut());
        assertTrue(offre.getMotifRefus().contains("IRIC") && offre.getMotifRefus().contains("GI"));
    }

    @Test
    void leCoordinateurGeneralNeValidePasLesOffres() {
        Offre offre = offreValideePourGiSeulement();
        connecter("coordinateur@ensa.ma");
        assertTrue(offreService.enAttente().stream().anyMatch(o -> o.id().equals(offre.getId())), "il consulte");
        assertThrows(AccesRefuseException.class, () -> offreService.valider(offre.getId()));
        // Un coordinateur d'une autre filière non plus
        connecter("coord.gind@ensa.ma");
        assertThrows(AccesRefuseException.class, () -> offreService.valider(offre.getId()));
    }

    @Test
    void ajouterCorrigerEtRetirerUnEtudiantDeLaListe() {
        connecter("coord.iid@ensa.ma");
        var ajoute = compteService.ajouterALaListe(new ReferenceRequest("D999001", "Retard", "Inscrit", "inscrit.retard@example.com", "IID", 1));
        assertFalse(ajoute.compteCree());
        assertThrows(BusinessException.class,
                () -> compteService.ajouterALaListe(new ReferenceRequest("D999001", "X", "Y", "x@example.com", "IID", 1)), "numéro en double");
        assertThrows(BusinessException.class,
                () -> compteService.ajouterALaListe(new ReferenceRequest("D999002", "X", "Y", "y@example.com", "GI", 1)), "hors de sa filière");

        var corrige = compteService.modifierDansLaListe(ajoute.id(), new ReferenceRequest("D999001", "Retard", "Inscrite", "inscrite.retard@example.com", "IID", 2));
        assertEquals("Inscrite", corrige.prenom());
        assertEquals(2, corrige.anneeEtude());
        assertEquals("deuxième année du cycle ingénieur", corrige.derniereAnnee() ? "" : referenceRepository.findByNumeroEtudiant("D999001")
                .map(r -> r.getFiliere().libelleAnnee(r.getAnneeEtude())).orElseThrow());
        assertThrows(BusinessException.class, () -> compteService.modifierDansLaListe(ajoute.id(),
                new ReferenceRequest("D999001", "Retard", "Inscrite", "inscrite.retard@example.com", "IID", 4)), "le cycle ingénieur dure 3 ans");

        compteService.retirerDeLaListe(ajoute.id());
        assertTrue(referenceRepository.findByNumeroEtudiant("D999001").isEmpty());
    }

    @Test
    void corrigerUnEtudiantInscritCorrigeAussiSonCompteEtLeRetirerLeDesactive() {
        Etudiant sara = (Etudiant) utilisateurRepository.findByEmailIgnoreCase(SARA).orElseThrow();
        var ligne = referenceRepository.findByNumeroEtudiant(sara.getNumeroEtudiant()).orElseThrow();
        connecter("coord.iid@ensa.ma");
        compteService.modifierDansLaListe(ligne.getId(), new ReferenceRequest(ligne.getNumeroEtudiant(), "Alaoui-Bennani",
                ligne.getPrenom(), ligne.getEmail(), "IID", 3));
        assertEquals("Alaoui-Bennani", sara.getNom());
        assertTrue(sara.estEnDerniereAnnee(), "troisième année du cycle : toujours en dernière année");

        compteService.retirerDeLaListe(ligne.getId());
        assertFalse(sara.isActif(), "compte désactivé, historique conservé");
        assertTrue(utilisateurRepository.findById(sara.getId()).isPresent());
    }

    @Test
    void lesMessagesNAffichentPasLesNumerosDeRegles() {
        assertEquals("Vous avez déjà postulé à cette offre", MessagesUtilisateur.sansRepere("Vous avez déjà postulé à cette offre (RG15)"));
        assertEquals("Convention créée.", MessagesUtilisateur.sansRepere("Convention créée (RG22, RG24)."));
        assertEquals("Seuls les étudiants de cette liste peuvent créer leur compte.",
                MessagesUtilisateur.sansRepere("Seuls les étudiants de cette liste peuvent créer leur compte (F1.1)."));
        assertEquals("Hors de votre périmètre : filière GI", MessagesUtilisateur.sansRepere("Hors de votre périmètre (RG6) : filière GI"), "espace avant « : » gardé");
        assertEquals("Durée (en mois) refusée", MessagesUtilisateur.sansRepere("Durée (en mois) refusée"), "les autres parenthèses restent");
    }
}
