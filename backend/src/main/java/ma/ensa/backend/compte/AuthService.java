package ma.ensa.backend.compte;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.NonAuthentifieException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.compte.dto.CompteDtos.ConnexionRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ConnexionResponse;
import ma.ensa.backend.compte.dto.CompteDtos.InscriptionEntrepriseRequest;
import ma.ensa.backend.compte.dto.CompteDtos.InscriptionEtudiantRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceResponse;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Module 1 : inscription (F1.1, F1.2) et connexion (F1.4). */
@Service
public class AuthService {

    private static final String IDENTIFIANTS_INCORRECTS = "E-mail ou mot de passe incorrect";

    private final UtilisateurRepository utilisateurRepository;
    private final EtudiantReferenceRepository referenceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final NotificationService notificationService;

    private final ma.ensa.backend.transversal.HistoriqueService historiqueService;

    public AuthService(UtilisateurRepository utilisateurRepository, EtudiantReferenceRepository referenceRepository,
            AnneeUniversitaireRepository anneeRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
            NotificationService notificationService,
            ma.ensa.backend.transversal.HistoriqueService historiqueService) {
        this.historiqueService = historiqueService;
        this.utilisateurRepository = utilisateurRepository;
        this.referenceRepository = referenceRepository;
        this.anneeRepository = anneeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.notificationService = notificationService;
    }

    /** F1.4, RG1, RG5 : vérifie le mot de passe haché et l'état du compte, puis délivre un jeton JWT. */
    @Transactional(readOnly = true)
    public ConnexionResponse connexion(ConnexionRequest req) {
        Utilisateur u = utilisateurRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new NonAuthentifieException(IDENTIFIANTS_INCORRECTS));
        if (u.getMotDePasse() == null || !passwordEncoder.matches(req.motDePasse(), u.getMotDePasse())) {
            throw new NonAuthentifieException(IDENTIFIANTS_INCORRECTS);
        }
        if (!u.isActif()) throw new AccesRefuseException("Ce compte est désactivé (RG5)");
        // RG2 : un seul rôle par compte ; l'onglet choisi dans le formulaire doit correspondre
        if (req.role() != null && req.role() != u.getRole()) {
            throw new NonAuthentifieException("Ce compte n'est pas un compte " + req.role() + " : choisissez le bon profil");
        }
        // RG3 : une entreprise non validée peut se connecter (elle ne pourra pas publier)
        return new ConnexionResponse(jwtService.creer(u), jwtService.dureeSecondes(), UtilisateurResponse.de(u));
    }

    /** F1.1 : vérifie qu'un étudiant figure dans la liste de l'école (numéro + e-mail). */
    @Transactional(readOnly = true)
    public ReferenceResponse verifierEtudiant(String numero, String email) {
        EtudiantReference r = reference(numero, email);
        return ReferenceResponse.de(r, utilisateurRepository.numeroEtudiantExiste(r.getNumeroEtudiant()));
    }

    /** F1.1, RG1, RG4 : crée le compte étudiant ; filière et année viennent de la liste de l'école. */
    @Transactional
    public UtilisateurResponse inscrireEtudiant(InscriptionEtudiantRequest req) {
        EtudiantReference r = reference(req.numeroEtudiant(), req.email());
        if (utilisateurRepository.numeroEtudiantExiste(r.getNumeroEtudiant())) {
            throw new BusinessException("Un compte existe déjà pour ce numéro étudiant (RG4)");
        }
        verifierEmailLibre(r.getEmail());
        Etudiant e = new Etudiant(r.getEmail().toLowerCase(), r.getNumeroEtudiant(), r.getNom(), r.getPrenom(),
                r.getAnneeEtude(), r.getFiliere());
        e.setAnneeUniversitaire(r.getAnneeUniversitaire() != null ? r.getAnneeUniversitaire()
                : anneeRepository.findFirstByClotureeFalseOrderByDateDebutDesc().orElse(null));
        e.setMotDePasse(passwordEncoder.encode(req.motDePasse()));
        historiqueService.tracer(e, "Inscription étudiant", e.getNomComplet() + " (" + e.getNumeroEtudiant() + ")");
        return UtilisateurResponse.de(utilisateurRepository.save(e));
    }

    /** F1.2, RG3 : le compte entreprise est créé EN_ATTENTE de validation par le coordinateur. */
    @Transactional
    public UtilisateurResponse inscrireEntreprise(InscriptionEntrepriseRequest req) {
        String email = req.email().trim().toLowerCase();
        verifierEmailLibre(email);
        Entreprise en = new Entreprise(email, req.raisonSociale().trim(), req.secteur().trim(), req.ville().trim(),
                req.responsable().trim());
        en.setMotDePasse(passwordEncoder.encode(req.motDePasse()));
        utilisateurRepository.save(en);
        notificationService.notifierCoordinateurGeneral("ENTREPRISE_A_VALIDER",
                "Nouvelle entreprise à valider : " + en.getRaisonSociale() + " (" + en.getVille() + ").");
        historiqueService.tracer(en, "Inscription entreprise", en.getRaisonSociale() + " : en attente de validation (RG3)");
        return UtilisateurResponse.de(en);
    }

    private EtudiantReference reference(String numero, String email) {
        return referenceRepository.findByNumeroEtudiant(numero.trim())
                .filter(r -> r.getEmail().equalsIgnoreCase(email.trim()))
                .orElseThrow(() -> new ResourceNotFoundException("Numéro étudiant ou e-mail non reconnu dans la liste de l'école"));
    }

    private void verifierEmailLibre(String email) {
        if (utilisateurRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("Cette adresse e-mail est déjà utilisée (RG1)");
        }
    }
}
