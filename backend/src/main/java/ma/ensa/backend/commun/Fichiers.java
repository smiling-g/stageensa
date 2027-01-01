package ma.ensa.backend.commun;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.hibernate.Hibernate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

/** Outils pour les fichiers envoyés et téléchargés (PDF, et images pour le logo des entreprises). */
public final class Fichiers {

    /** Version à imprimer d'un document : « CONV-2027-0001-a-imprimer.pdf ». */
    public static Fichier vierge(String nom, byte[] pdf) {
        return new Fichier(nom + "-a-imprimer.pdf", "application/pdf", pdf);
    }

    private Fichiers() {
    }

    /** Vérifie qu'un fichier envoyé est un PDF non vide de taille acceptable, et le convertit en entité. */
    public static Fichier pdf(MultipartFile f, String libelle, long tailleMaxOctets) {
        if (f == null || f.isEmpty()) {
            throw new BusinessException(libelle + " : fichier obligatoire");
        }
        String nom = f.getOriginalFilename() == null ? libelle + ".pdf" : f.getOriginalFilename();
        boolean estPdf = MediaType.APPLICATION_PDF_VALUE.equals(f.getContentType()) || nom.toLowerCase().endsWith(".pdf");
        if (!estPdf) {
            throw new BusinessException(libelle + " : seul le format PDF est accepté");
        }
        if (f.getSize() > tailleMaxOctets) {
            throw new BusinessException(libelle + " : fichier trop volumineux (" + (tailleMaxOctets / (1024 * 1024)) + " Mo maximum)");
        }
        byte[] octets;
        try {
            octets = f.getBytes();
        } catch (IOException e) {
            throw new BusinessException(libelle + " : lecture du fichier impossible");
        }
        if (!commenceCommeUnPdf(octets)) {
            throw new BusinessException(libelle + " : ce fichier n'est pas un vrai PDF. Exportez votre document en PDF, "
                    + "changer son extension ne suffit pas");
        }
        return new Fichier(nom, MediaType.APPLICATION_PDF_VALUE, octets);
    }

    /** Un vrai PDF porte la signature « %PDF- » dans ses premiers octets (un fichier Word renommé en .pdf ne l'a pas). */
    private static boolean commenceCommeUnPdf(byte[] octets) {
        String debut = new String(octets, 0, Math.min(octets.length, 1024), StandardCharsets.ISO_8859_1);
        return debut.contains("%PDF-");
    }

    /** Vérifie qu'un fichier envoyé est une vraie image PNG ou JPG (signature des premiers octets) de taille acceptable. */
    public static Fichier image(MultipartFile f, String libelle, long tailleMaxOctets) {
        if (f == null || f.isEmpty()) {
            throw new BusinessException(libelle + " : fichier obligatoire");
        }
        if (f.getSize() > tailleMaxOctets) {
            throw new BusinessException(libelle + " : image trop volumineuse (" + (tailleMaxOctets / 1024) + " Ko maximum)");
        }
        byte[] octets;
        try {
            octets = f.getBytes();
        } catch (IOException e) {
            throw new BusinessException(libelle + " : lecture du fichier impossible");
        }
        boolean png = octets.length > 8 && (octets[0] & 0xFF) == 0x89 && octets[1] == 'P' && octets[2] == 'N' && octets[3] == 'G';
        boolean jpg = octets.length > 3 && (octets[0] & 0xFF) == 0xFF && (octets[1] & 0xFF) == 0xD8 && (octets[2] & 0xFF) == 0xFF;
        if (!png && !jpg) {
            throw new BusinessException(libelle + " : seuls les formats PNG et JPG sont acceptés");
        }
        String type = png ? MediaType.IMAGE_PNG_VALUE : MediaType.IMAGE_JPEG_VALUE;
        String nom = f.getOriginalFilename() == null ? libelle + (png ? ".png" : ".jpg") : f.getOriginalFilename();
        return new Fichier(nom, type, octets);
    }

    /** Réponse HTTP qui affiche le fichier avec son vrai type (image, PDF...). */
    public static ResponseEntity<byte[]> afficher(Fichier f) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.getTypeMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(f.getNom()).build().toString())
                .body(f.getContenu());
    }

    /** Charge vraiment le fichier (relation LAZY) tant que la transaction est ouverte. */
    public static Fichier charger(Fichier f) {
        return (Fichier) Hibernate.unproxy(f);
    }

    /** Réponse HTTP qui affiche le PDF dans le navigateur. */
    public static ResponseEntity<byte[]> telecharger(Fichier f) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(f.getNom()).build().toString())
                .body(f.getContenu());
    }
}
