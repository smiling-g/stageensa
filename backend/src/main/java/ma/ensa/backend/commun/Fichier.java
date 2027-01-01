package ma.ensa.backend.commun;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Fichier stocké dans la base (CV, lettre, PDF de convention, rapports).
 * Choix : Vercel n'a pas de disque permanent, donc les fichiers vont en base (colonne bytea).
 * Remplace les attributs "chemin..." du diagramme de classes.
 */
@Entity
@org.hibernate.annotations.BatchSize(size = 1) // jamais par lots : chaque ligne contient un fichier entier
@Getter @Setter @NoArgsConstructor
public class Fichier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    private String typeMime;

    private long taille;

    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false, columnDefinition = "bytea") // bytea : type binaire de PostgreSQL
    private byte[] contenu;

    private LocalDateTime dateDepot = LocalDateTime.now();

    public Fichier(String nom, String typeMime, byte[] contenu) {
        this.nom = nom;
        this.typeMime = typeMime;
        this.contenu = contenu;
        this.taille = contenu.length;
    }
}
