package ma.ensa.backend.utilisateur;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.commun.Fichiers;
import ma.ensa.backend.commun.PdfMiseEnPage.Signataire;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.transversal.HistoriqueService;

/**
 * Ajout hors cahier des charges : signature et cachet électroniques.
 * Chacun dépose une seule fois ses images dans son profil ; le site les place sur les PDF au moment où cette personne
 * agit (l'entreprise délivre l'attestation, le coordinateur valide, l'étudiant signe sa convention...). Une image n'est visible que par son propriétaire.
 * Ce n'est pas une signature certifiée : c'est le QR code du document qui prouve son authenticité.
 */
@Service
public class SignatureService {

    private static final long TAILLE_MAX = 1024L * 1024;

    private final UtilisateurCourant utilisateurCourant;
    private final UtilisateurRepository utilisateurRepository;
    private final HistoriqueService historiqueService;
    private final ApplicationEventPublisher evenements;

    public SignatureService(UtilisateurCourant utilisateurCourant, UtilisateurRepository utilisateurRepository,
            HistoriqueService historiqueService, ApplicationEventPublisher evenements) {
        this.evenements = evenements;
        this.utilisateurCourant = utilisateurCourant;
        this.utilisateurRepository = utilisateurRepository;
        this.historiqueService = historiqueService;
    }

    public enum Image { SIGNATURE, CACHET }

    /** Une signature ou un cachet qui manquait vient d'être ajouté : les conventions en attente peuvent être complétées. */
    public record ImageAjoutee(Utilisateur auteur) {
    }

    // ===================== Profil =====================

    @Transactional
    public UtilisateurResponse deposer(Image type, MultipartFile fichier) {
        Utilisateur u = proprietaire(type);
        Fichier f = Fichiers.image(fichier, libelle(type), TAILLE_MAX);
        if (!lisible(f.getContenu())) throw new BusinessException(libelle(type) + " : cette image est illisible, essayez un autre fichier PNG ou JPG");
        boolean manquait = (type == Image.SIGNATURE ? u.getSignature() : u.getCachet()) == null;
        enregistrer(u, type, f);
        historiqueService.tracer(u, libelle(type) + " électronique", "Image ajoutée au profil");
        if (manquait) evenements.publishEvent(new ImageAjoutee(u));
        return UtilisateurResponse.de(u);
    }

    @Transactional
    public UtilisateurResponse retirer(Image type) {
        Utilisateur u = proprietaire(type);
        enregistrer(u, type, null);
        historiqueService.tracer(u, libelle(type) + " électronique", "Image retirée du profil");
        return UtilisateurResponse.de(u);
    }

    @Transactional(readOnly = true)
    public Fichier image(Image type) {
        Utilisateur u = proprietaire(type);
        Fichier f = type == Image.SIGNATURE ? u.getSignature() : u.getCachet();
        if (f == null) throw new ResourceNotFoundException(libelle(type) + " : aucune image dans votre profil");
        return Fichiers.charger(f);
    }

    /** La signature est celle d'une personne ; le cachet est celui de l'entreprise ou de l'école (coordinateurs). */
    private Utilisateur proprietaire(Image type) {
        Utilisateur u = utilisateurCourant.get();
        boolean ok = u instanceof Entreprise || u instanceof Coordinateur
                || (type == Image.SIGNATURE && (u instanceof Enseignant || u instanceof Etudiant));
        if (!ok) throw new AccesRefuseException("Votre rôle ne signe aucun document avec cette image");
        return u;
    }

    private static void enregistrer(Utilisateur u, Image type, Fichier f) {
        if (type == Image.SIGNATURE) u.setSignature(f);
        else u.setCachet(f);
    }

    private static String libelle(Image type) {
        return type == Image.SIGNATURE ? "Signature" : "Cachet";
    }

    private static boolean lisible(byte[] octets) {
        try {
            return ImageIO.read(new ByteArrayInputStream(octets)) != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    // ===================== Cadres des PDF =====================

    public Signataire entreprise(String titre, Entreprise e, LocalDate date) {
        boolean responsable = e.getResponsable() != null && !e.getResponsable().isBlank();
        return new Signataire(titre, responsable ? e.getResponsable() : e.getRaisonSociale(), true,
                octets(e.getSignature()), octets(e.getCachet()), date);
    }

    /** L'école : signature du coordinateur qui valide, et son cachet (sinon celui du coordinateur général). */
    public Signataire ecole(String titre, Coordinateur c, LocalDate date) {
        Fichier cachet = c.getCachet() != null ? c.getCachet()
                : utilisateurRepository.coordinateursGenerauxAvecCachet().stream().findFirst().map(Utilisateur::getCachet).orElse(null);
        return new Signataire(titre, c.getNomComplet(), true, octets(c.getSignature()), octets(cachet), date);
    }

    public Signataire etudiant(String titre, Etudiant e, LocalDate date) {
        return new Signataire(titre, e.getNomComplet(), false, octets(e.getSignature()), null, date);
    }

    /** Ce qui manque à l'entreprise et à l'école pour qu'une convention soit entièrement signée en ligne (vide : rien). */
    public List<String> manquePourLaConvention(Entreprise e, Coordinateur validateur) {
        List<String> manque = new ArrayList<>();
        if (e.getSignature() == null) manque.add("la signature de l'entreprise");
        if (e.getCachet() == null) manque.add("le cachet de l'entreprise");
        if (validateur == null || validateur.getSignature() == null) manque.add("la signature du coordinateur");
        if ((validateur == null || validateur.getCachet() == null) && utilisateurRepository.coordinateursGenerauxAvecCachet().isEmpty()) {
            manque.add("le cachet de l'école");
        }
        return manque;
    }

    public Signataire enseignant(String titre, Enseignant e, LocalDate date) {
        return new Signataire(titre, e.getNomComplet(), false, octets(e.getSignature()), null, date);
    }

    private static byte[] octets(Fichier f) {
        return f == null ? null : Fichiers.charger(f).getContenu();
    }
}
