package ma.ensa.backend.utilisateur;

import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.ConventionRepository;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.utilisateur.dto.TuteurDto;

/** Tuteurs de l'entreprise connectée : ajout sans doublon, modification, suppression ou retrait. */
@Service
public class TuteurService {

    /** Résultat d'une suppression : SUPPRIME (jamais utilisé) ou RETIRE (gardé pour ses anciens stages). */
    public record SuppressionResponse(String resultat) {
    }

    private final TuteurEntrepriseRepository tuteurRepository;
    private final ConventionRepository conventionRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final EntityManager em;

    public TuteurService(TuteurEntrepriseRepository tuteurRepository, ConventionRepository conventionRepository,
            UtilisateurCourant utilisateurCourant, EntityManager em) {
        this.tuteurRepository = tuteurRepository;
        this.conventionRepository = conventionRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public List<TuteurDto> mesTuteurs() {
        return tuteurRepository.findByEntrepriseIdOrderByNom(utilisateurCourant.entreprise().getId()).stream()
                .filter(t -> !t.estArchive()).map(TuteurDto::de).toList();
    }

    /** Un tuteur retiré puis ajouté de nouveau est remis dans la liste : on ne crée pas de double. */
    @Transactional
    public TuteurDto ajouter(TuteurDto req) {
        Entreprise entreprise = entrepriseVerrouillee();
        TuteurEntreprise t = semblable(entreprise, req, null);
        if (t != null && !t.estArchive()) throw doublon(t);
        if (t == null) {
            t = new TuteurEntreprise();
            t.setEntreprise(entreprise);
        }
        t.setArchive(false);
        remplir(t, req);
        return TuteurDto.de(tuteurRepository.save(t));
    }

    @Transactional
    public TuteurDto modifier(Long id, TuteurDto req) {
        Entreprise entreprise = entrepriseVerrouillee();
        TuteurEntreprise t = monTuteur(entreprise, id);
        TuteurEntreprise autre = semblable(entreprise, req, id);
        if (autre != null) throw doublon(autre);
        remplir(t, req);
        return TuteurDto.de(t);
    }

    /**
     * Jamais utilisé : supprimé. Seulement d'anciens stages : retiré de la liste, ses conventions gardent son nom.
     * Un stage en préparation ou en cours : refusé (RG31, chaque stage a son tuteur).
     */
    @Transactional
    public SuppressionResponse supprimer(Long id) {
        TuteurEntreprise t = monTuteur(entrepriseVerrouillee(), id);
        List<Convention> conventions = conventionRepository.findByTuteurId(id);
        if (conventions.isEmpty()) {
            tuteurRepository.delete(t);
            return new SuppressionResponse("SUPPRIME");
        }
        List<String> enCours = conventions.stream().filter(c -> !stageTermine(c))
                .map(c -> c.getCandidature().getEtudiant().getNomComplet()).distinct().toList();
        if (!enCours.isEmpty()) {
            throw new BusinessException(t.getNomComplet() + " suit encore " + String.join(", ", enCours)
                    + " : ce tuteur ne peut pas être supprimé avant la fin du stage");
        }
        t.setArchive(true);
        return new SuppressionResponse("RETIRE");
    }

    private static boolean stageTermine(Convention c) {
        return c.getStatut() == StatutConvention.ANNULEE || c.getAnneeUniversitaire().isCloturee()
                || (c.getStatut() == StatutConvention.SIGNEE && c.getDateFin() != null && c.getDateFin().isBefore(LocalDate.now()));
    }

    /** Le verrou fait passer les demandes une par une : un double clic ne crée pas deux tuteurs. */
    private Entreprise entrepriseVerrouillee() {
        Entreprise e = utilisateurCourant.entreprise();
        em.lock(e, LockModeType.PESSIMISTIC_WRITE);
        return e;
    }

    private TuteurEntreprise monTuteur(Entreprise entreprise, Long id) {
        TuteurEntreprise t = tuteurRepository.findById(id).filter(x -> !x.estArchive())
                .orElseThrow(() -> new ResourceNotFoundException("Tuteur introuvable"));
        if (!t.getEntreprise().getId().equals(entreprise.getId())) {
            throw new AccesRefuseException("Ce tuteur n'appartient pas à votre entreprise (RG6)");
        }
        return t;
    }

    /** Même e-mail, ou même nom et prénom quand l'un des deux n'a pas d'e-mail. Les tuteurs actifs passent en premier. */
    private TuteurEntreprise semblable(Entreprise entreprise, TuteurDto req, Long sauf) {
        String email = net(req.email()), nom = net(req.nom()) + "|" + net(req.prenom());
        return tuteurRepository.findByEntrepriseIdOrderByNom(entreprise.getId()).stream()
                .filter(t -> !t.getId().equals(sauf))
                .filter(t -> {
                    String e = net(t.getEmail());
                    if (!email.isEmpty() && !e.isEmpty()) return email.equals(e);
                    return nom.equals(net(t.getNom()) + "|" + net(t.getPrenom()));
                })
                .min(java.util.Comparator.comparing(TuteurEntreprise::estArchive)).orElse(null);
    }

    private static BusinessException doublon(TuteurEntreprise t) {
        return new BusinessException(t.getNomComplet() + " est déjà dans votre liste de tuteurs");
    }

    private static void remplir(TuteurEntreprise t, TuteurDto req) {
        t.setNom(req.nom().trim());
        t.setPrenom(propre(req.prenom()));
        t.setEmail(propre(req.email()));
        t.setTelephone(propre(req.telephone()));
        t.setFonction(propre(req.fonction()));
    }

    private static String propre(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String net(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
    }
}
