package ma.ensa.backend.attestation;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.commun.Fichier;
import ma.ensa.backend.convention.Convention;

/**
 * Ajout hors cahier des charges : attestation de fin de stage délivrée par l'entreprise, une seule par stage.
 * Comme la convention et le procès-verbal, elle porte un code secret (QR code) et son empreinte SHA-256 est gardée.
 */
@Entity
@Table(indexes = @Index(name = "idx_attestation_empreinte", columnList = "empreinte"))
@Getter @Setter @NoArgsConstructor
public class Attestation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ATT-ANNEE-NNNN
    @Column(nullable = false, unique = true)
    private String numero;

    // Code imprimé à côté du QR code (voir AuthenticiteService)
    @Column(nullable = false, unique = true, length = 12)
    private String code;

    // SHA-256 du PDF, en hexadécimal
    @Column(nullable = false, length = 64)
    private String empreinte;

    // SHA-256 de la version à imprimer (même document, même code, sans signature ni cachet)
    @Column(length = 64)
    private String empreinteVierge;

    @Column(nullable = false)
    private LocalDateTime dateEmission = LocalDateTime.now();

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(unique = true)
    private Convention convention;

    @ManyToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.ALL)
    private Fichier pdf;

    // Même document sans signature ni cachet, à imprimer pour signer et cacheter à la main
    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Fichier pdfVierge;
}
