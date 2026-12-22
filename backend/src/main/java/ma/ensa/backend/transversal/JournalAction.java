package ma.ensa.backend.transversal;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * F7.5 : journal des actions importantes, consultable par le coordinateur.
 * L'auteur est recopié en texte (pas de clé étrangère) : supprimer un compte non lié (RG5)
 * ne casse pas le journal, et le journal garde la trace de qui a agi.
 */
@Entity
@Getter @Setter @NoArgsConstructor
public class JournalAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime dateHeure = LocalDateTime.now();

    // "Système" pour les tâches planifiées
    @Column(nullable = false)
    private String auteur;

    private String roleAuteur;

    @Column(nullable = false)
    private String action;

    @Column(columnDefinition = "TEXT")
    private String details;
}
