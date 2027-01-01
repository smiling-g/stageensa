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
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.transversal.HistoriqueService;

/**
 * Ajout hors cahier des charges : signature et cachet électroniques.
 * Chacun dépose une seule fois ses images dans son profil ; le site les place sur les PDF au moment où cette personne
 * agit (l'entreprise délivre l'attestation, l'étudiant signe sa convention...). Sur la convention et le procès-verbal, le
 * coordinateur de la filière signe (sans cachet) et le coordinateur général signe au nom de l'école, avec son cachet. Une image n'est visible que par son propriétaire.
 * Ce n'est pas une signature certifiée : c'est le QR code du document qui prouve son authenticité.
 */
@Service
public class SignatureService {

    private static final long TAILLE_MAX = 1024L * 1024;
    private static final String TITRE_FILIERE = "Coordinateur de filière";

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

    /**
     * La signature est celle d'une personne ; le cachet est celui de l'entreprise ou de l'école (coordinateur général).
     * Un coordinateur de filière signe, mais n'a pas de cachet propre.
     */
    private Utilisateur proprietaire(Image type) {
        Utilisateur u = utilisateurCourant.get();
        if (type == Image.CACHET && u instanceof Coordinateur c && c.getFiliere() != null) {
            throw new AccesRefuseException("Le cachet de l'école est ajouté par le coordinateur général");
        }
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

    /** Le représentant de l'école sur tous les documents : le coordinateur général principal (null s'il n'existe pas). */
    public Coordinateur representantEcole() {
        return utilisateurRepository.coordinateursGeneraux().stream().findFirst().orElse(null);
    }

    /** L'école : nom et signature du coordinateur général, cachet de l'école. Une image absente s'ajoute à la main. */
    public Signataire ecole(String titre, LocalDate date) {
        Coordinateur c = representantEcole();
        if (c == null) return Signataire.aLaMain(titre, "ENSA Khouribga", true);
        return new Signataire(titre, c.getNomComplet(), true, octets(c.getSignature()), octets(c.getCachet()), date);
    }

    /** Le même cadre sans aucune image, pour la version à imprimer. */
    public Signataire ecoleALaMain(String titre) {
        Coordinateur c = representantEcole();
        return Signataire.aLaMain(titre, c == null ? "ENSA Khouribga" : c.getNomComplet(), true);
    }

    /** Le coordinateur qui a validé ; à défaut, celui de la filière de l'étudiant (null s'il n'y en a pas). */
    public Coordinateur coordinateurFiliere(Coordinateur validateur, Filiere filiere) {
        if (validateur != null && validateur.getFiliere() != null) return validateur;
        return utilisateurRepository.coordinateursDeLaFiliere(filiere.getId()).stream().findFirst().orElse(null);
    }

    /** Le coordinateur de la filière : sa signature, sans cachet. */
    public Signataire filiere(Coordinateur c, LocalDate date) {
        if (c == null) return filiereALaMain(null);
        return new Signataire(TITRE_FILIERE, c.getNomComplet(), false, octets(c.getSignature()), null, date);
    }

    public Signataire filiereALaMain(Coordinateur c) {
        return Signataire.aLaMain(TITRE_FILIERE, c == null ? "" : c.getNomComplet(), false);
    }

    public Signataire etudiant(String titre, Etudiant e, LocalDate date) {
        return new Signataire(titre, e.getNomComplet(), false, octets(e.getSignature()), null, date);
    }

    /** Ce qui manque à l'entreprise et à l'école pour qu'une convention soit entièrement signée en ligne (vide : rien). */
    public List<String> manquePourLaConvention(Entreprise e, Coordinateur filiere) {
        return manquePourLaConvention(e, filiere, representantEcole());
    }

    /** Même contrôle quand le représentant de l'école est déjà connu (une liste de conventions ne le cherche qu'une fois). */
    public List<String> manquePourLaConvention(Entreprise e, Coordinateur filiere, Coordinateur ecole) {
        List<String> manque = new ArrayList<>();
        if (e.getSignature() == null) manque.add("la signature de l'entreprise");
        if (e.getCachet() == null) manque.add("le cachet de l'entreprise");
        if (filiere == null || filiere.getSignature() == null) manque.add("la signature du coordinateur de la filière");
        if (ecole == null || ecole.getSignature() == null) manque.add("la signature du coordinateur général");
        if (ecole == null || ecole.getCachet() == null) manque.add("le cachet de l'école");
        return manque;
    }

    public Signataire enseignant(String titre, Enseignant e, LocalDate date) {
        return new Signataire(titre, e.getNomComplet(), false, octets(e.getSignature()), null, date);
    }

    private static byte[] octets(Fichier f) {
        return f == null ? null : Fichiers.charger(f).getContenu();
    }
}
