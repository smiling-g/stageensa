package ma.ensa.backend.authenticite;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import ma.ensa.backend.convention.Convention;

/**
 * Ajout hors cahier des charges : registre des PDF officiels émis (convention, procès-verbal).
 * Chaque PDF a un code secret imprimé avec son QR code, et son empreinte SHA-256 : si un seul octet du fichier
 * change, l'empreinte change, donc un PDF modifié n'est plus reconnu.
 */
@Entity
@Table(indexes = @Index(name = "idx_document_officiel_empreinte", columnList = "empreinte"))
@Getter @Setter @NoArgsConstructor
public class DocumentOfficiel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 12 caractères tirés au hasard (59 bits) : impossible à deviner, donc seul celui qui a le document le connaît
    @Column(nullable = false, unique = true, length = 12)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeDocument type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Convention convention;

    // SHA-256 du fichier PDF, en hexadécimal
    @Column(nullable = false, length = 64)
    private String empreinte;

    // SHA-256 de la version à imprimer (même document, même code, sans signature ni cachet)
    @Column(length = 64)
    private String empreinteVierge;

    @Column(nullable = false)
    private LocalDateTime dateEmission = LocalDateTime.now();

    // Un PV régénéré après un déverrouillage des notes remplace le précédent
    private boolean remplace;

    private LocalDateTime dateRemplacement;
}
