package ma.ensa.backend.suivi;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.convention.Convention;

/**
 * Ajout hors cahier des charges : fiche d'évaluation du stagiaire en PDF, une seule par stage.
 * Elle reprend l'évaluation saisie par l'entreprise pour le tuteur (F5.4), qui ne change plus après (RG36).
 * Comme l'attestation, elle porte un code secret (QR code) et l'empreinte SHA-256 de ses deux versions est gardée.
 */
@Entity
@Table(indexes = @Index(name = "idx_fiche_evaluation_empreinte", columnList = "empreinte"))
@Getter @Setter @NoArgsConstructor
public class FicheEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Code imprimé à côté du QR code (voir AuthenticiteService)
    @Column(nullable = false, unique = true, length = 12)
    private String code;

    // SHA-256 de la version signée ; null tant que l'entreprise n'a pas ajouté sa signature et son cachet
    @Column(length = 64)
    private String empreinte;

    // SHA-256 de la version à imprimer (même document, même code, sans signature ni cachet)
    @Column(nullable = false, length = 64)
    private String empreinteVierge;

    @Column(nullable = false)
    private LocalDateTime dateEmission = LocalDateTime.now();

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Convention convention;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier pdf;

    @ManyToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.ALL)
    private Fichier pdfVierge;
}
