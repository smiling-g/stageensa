package ma.ensa.backend.compte;

import java.util.HashSet;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.compte.dto.CompteDtos.MotDePasseRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ProfilEntrepriseRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ProfilEtudiantRequest;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.referentiel.CompetenceRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Utilisateur;

/** F1.5 : gestion du profil de l'utilisateur connecté. */
@Service
public class ProfilService {

    private static final long TAILLE_MAX_CV = 5L * 1024 * 1024;
    private static final long TAILLE_MAX_LOGO = 1024L * 1024;

    private final UtilisateurCourant utilisateurCourant;
    private final CompetenceRepository competenceRepository;
    private final PasswordEncoder passwordEncoder;

    public ProfilService(UtilisateurCourant utilisateurCourant, CompetenceRepository competenceRepository,
            PasswordEncoder passwordEncoder) {
        this.utilisateurCourant = utilisateurCourant;
        this.competenceRepository = competenceRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public UtilisateurResponse profil() {
        return UtilisateurResponse.de(utilisateurCourant.get());
    }

    /** F1.5 : compétences et liens professionnels (numéro, filière et année viennent de l'école : non modifiables). */
    @Transactional
    public UtilisateurResponse modifierEtudiant(ProfilEtudiantRequest req) {
        Etudiant e = utilisateurCourant.etudiant();
        if (req.competenceIds() != null) {
            List<Long> ids = req.competenceIds();
            var competences = competenceRepository.findAllById(ids);
            if (competences.size() != new HashSet<>(ids).size()) throw new ResourceNotFoundException("Compétence inconnue");
            e.getCompetences().clear();
            e.getCompetences().addAll(competences);
        }
        e.setLiensProfessionnels(req.liensProfessionnels() == null ? null : req.liensProfessionnels().trim());
        return UtilisateurResponse.de(e);
    }

    /** F1.5 : dépôt du CV (PDF, 5 Mo), réutilisé pour les candidatures (F3.1). */
    @Transactional
    public UtilisateurResponse deposerCv(MultipartFile fichier) {
        Etudiant e = utilisateurCourant.etudiant();
        e.setCv(Fichiers.pdf(fichier, "CV", TAILLE_MAX_CV));
        return UtilisateurResponse.de(e);
    }

    @Transactional(readOnly = true)
    public Fichier cv() {
        Etudiant e = utilisateurCourant.etudiant();
        if (e.getCv() == null) throw new ResourceNotFoundException("Aucun CV déposé");
        return Fichiers.charger(e.getCv());
    }

    /** Logo de l'entreprise (PNG/JPG, 1 Mo max), repris sur les prochains PDF de convention. */
    @Transactional
    public UtilisateurResponse deposerLogo(MultipartFile fichier) {
        Entreprise en = utilisateurCourant.entreprise();
        en.setLogo(Fichiers.image(fichier, "Logo", TAILLE_MAX_LOGO));
        return UtilisateurResponse.de(en);
    }

    @Transactional(readOnly = true)
    public Fichier logo() {
        Entreprise en = utilisateurCourant.entreprise();
        if (en.getLogo() == null) throw new ResourceNotFoundException("Aucun logo déposé");
        return Fichiers.charger(en.getLogo());
    }

    @Transactional
    public UtilisateurResponse supprimerLogo() {
        Entreprise en = utilisateurCourant.entreprise();
        en.setLogo(null);
        return UtilisateurResponse.de(en);
    }

    @Transactional
    public UtilisateurResponse modifierEntreprise(ProfilEntrepriseRequest req) {
        Entreprise en = utilisateurCourant.entreprise();
        en.setRaisonSociale(req.raisonSociale().trim());
        en.setSecteur(req.secteur().trim());
        en.setVille(req.ville().trim());
        en.setResponsable(req.responsable().trim());
        return UtilisateurResponse.de(en);
    }

    /** RG1 : le nouveau mot de passe est haché (BCrypt). */
    @Transactional
    public void changerMotDePasse(MotDePasseRequest req) {
        Utilisateur u = utilisateurCourant.get();
        if (!passwordEncoder.matches(req.ancien(), u.getMotDePasse())) {
            throw new BusinessException("L'ancien mot de passe est incorrect");
        }
        u.setMotDePasse(passwordEncoder.encode(req.nouveau()));
    }
}
