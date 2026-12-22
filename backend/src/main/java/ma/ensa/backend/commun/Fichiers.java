package ma.ensa.backend.commun;

import java.io.IOException;

import org.hibernate.Hibernate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

/** Outils pour les fichiers PDF envoyés et téléchargés. */
public final class Fichiers {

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
        try {
            return new Fichier(nom, MediaType.APPLICATION_PDF_VALUE, f.getBytes());
        } catch (IOException e) {
            throw new BusinessException(libelle + " : lecture du fichier impossible");
        }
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
