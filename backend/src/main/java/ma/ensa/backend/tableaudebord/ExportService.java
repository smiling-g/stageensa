package ma.ensa.backend.tableaudebord;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.Soutenance;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Etudiant;

/**
 * F7.4 : exportation de listes au format CSV, lisible directement par Excel
 * (séparateur « ; », encodage UTF-8 avec BOM pour les accents). RG6 : un coordinateur de filière n'exporte que sa filière.
 */
@Service
public class ExportService {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    public record FichierCsv(String nom, byte[] contenu) {
    }

    private final EntityManager em;
    private final UtilisateurCourant utilisateurCourant;
    private final AnneeUniversitaireRepository anneeRepository;

    public ExportService(EntityManager em, UtilisateurCourant utilisateurCourant, AnneeUniversitaireRepository anneeRepository) {
        this.em = em;
        this.utilisateurCourant = utilisateurCourant;
        this.anneeRepository = anneeRepository;
    }

    /** Étudiants de l'année sans stage : aucune convention en cours ou signée (les conventions refusées ou annulées ne comptent pas). */
    @Transactional(readOnly = true)
    public FichierCsv etudiantsSansStage(Long anneeId) {
        Contexte c = contexte(anneeId);
        List<Etudiant> liste = em.createQuery("""
                select e from Etudiant e where e.anneeUniversitaire.id = :a and (:f = -1 or e.filiere.id = :f)
                and not exists (select 1 from Convention c where c.candidature.etudiant = e
                    and c.statut not in (ma.ensa.backend.convention.StatutConvention.REFUSEE, ma.ensa.backend.convention.StatutConvention.ANNULEE))
                order by e.filiere.code, e.nom, e.prenom""", Etudiant.class)
                .setParameter("a", c.annee).setParameter("f", c.filiere).getResultList();
        StringBuilder sb = entete("N° étudiant", "Nom", "Prénom", "E-mail", "Filière", "Année d'étude", "Candidatures déposées");
        for (Etudiant e : liste) {
            long candidatures = em.createQuery("select count(ca) from Candidature ca where ca.etudiant = :e", Long.class)
                    .setParameter("e", e).getSingleResult();
            ligne(sb, e.getNumeroEtudiant(), e.getNom(), e.getPrenom(), e.getEmail(), e.getFiliere().getCode(),
                    e.getAnneeEtude() + "e année", candidatures);
        }
        return fichier("etudiants-sans-stage", c, sb);
    }

    @Transactional(readOnly = true)
    public FichierCsv conventions(Long anneeId) {
        Contexte c = contexte(anneeId);
        List<Convention> liste = em.createQuery("""
                select c from Convention c join c.candidature ca join ca.etudiant e
                where c.anneeUniversitaire.id = :a and (:f = -1 or e.filiere.id = :f)
                order by c.numero""", Convention.class)
                .setParameter("a", c.annee).setParameter("f", c.filiere).getResultList();
        StringBuilder sb = entete("N° convention", "Statut", "N° étudiant", "Étudiant", "Filière", "Entreprise", "Offre", "Sujet",
                "Tuteur", "Début", "Fin", "Gratification mensuelle (MAD)", "Note finale", "Mention");
        for (Convention v : liste) {
            var e = v.getCandidature().getEtudiant();
            var o = v.getCandidature().getOffre();
            ligne(sb, v.getNumero(), v.getStatut(), e.getNumeroEtudiant(), e.getPrenom() + " " + e.getNom(), e.getFiliere().getCode(),
                    o.getEntreprise().getRaisonSociale(), o.getTitre(), v.getSujet(),
                    v.getTuteur() == null ? "" : v.getTuteur().getPrenom() + " " + v.getTuteur().getNom(),
                    jour(v.getDateDebut()), jour(v.getDateFin()), v.getGratificationMensuelle(), v.getNoteFinale(), v.getMention());
        }
        return fichier("conventions", c, sb);
    }

    @Transactional(readOnly = true)
    public FichierCsv soutenances(Long anneeId) {
        Contexte c = contexte(anneeId);
        List<Soutenance> liste = em.createQuery("""
                select s from Soutenance s join s.convention c join c.candidature ca join ca.etudiant e
                where c.anneeUniversitaire.id = :a and (:f = -1 or e.filiere.id = :f)
                order by s.dateHeure""", Soutenance.class)
                .setParameter("a", c.annee).setParameter("f", c.filiere).getResultList();
        StringBuilder sb = entete("Date", "Heure", "Durée (min)", "Salle", "Étudiant", "Filière", "Entreprise", "Sujet", "Jury",
                "Note finale", "Mention");
        for (Soutenance s : liste) {
            var v = s.getConvention();
            var e = v.getCandidature().getEtudiant();
            String jury = s.getJury() == null ? "" : s.getJury().getMembres().stream()
                    .sorted(Comparator.comparing(m -> m.getRole().ordinal()))
                    .map(m -> m.getEnseignant().getNomComplet() + " (" + m.getRole().name().toLowerCase() + ")")
                    .collect(Collectors.joining(", "));
            ligne(sb, s.getDateHeure().format(JOUR), s.getDateHeure().format(HEURE), s.getDureeMinutes(),
                    s.getSalle() == null ? "" : s.getSalle().getNom(), e.getPrenom() + " " + e.getNom(), e.getFiliere().getCode(),
                    v.getCandidature().getOffre().getEntreprise().getRaisonSociale(), v.getSujet(), jury, v.getNoteFinale(), v.getMention());
        }
        return fichier("soutenances", c, sb);
    }

    // ===================== Outils =====================

    private record Contexte(long annee, long filiere, String libelle, String codeFiliere) {
    }

    private Contexte contexte(Long anneeId) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        AnneeUniversitaire annee = anneeId != null
                ? anneeRepository.findById(anneeId).orElseThrow(() -> new ResourceNotFoundException("Année " + anneeId + " introuvable"))
                : anneeRepository.findFirstByClotureeFalseOrderByDateDebutDesc().orElse(null);
        return new Contexte(annee == null ? -1L : annee.getId(), coord.getFiliere() == null ? -1L : coord.getFiliere().getId(),
                annee == null ? "aucune-annee" : annee.getLibelle(), coord.getFiliere() == null ? null : coord.getFiliere().getCode());
    }

    private static StringBuilder entete(String... colonnes) {
        StringBuilder sb = new StringBuilder("\uFEFF"); // BOM : Excel lit correctement les accents
        ligne(sb, (Object[]) colonnes);
        return sb;
    }

    private static void ligne(StringBuilder sb, Object... valeurs) {
        for (int i = 0; i < valeurs.length; i++) {
            if (i > 0) sb.append(';');
            sb.append(cellule(valeurs[i]));
        }
        sb.append("\r\n");
    }

    /** Guillemets si besoin ; une valeur commençant par = + - @ est neutralisée (injection de formule dans Excel). */
    static String cellule(Object v) {
        if (v == null) return "";
        String s = v instanceof Double d ? String.format(java.util.Locale.FRANCE, "%.2f", d) : v.toString();
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) s = "\"" + s.replace("\"", "\"\"") + "\"";
        return s;
    }

    private static String jour(java.time.LocalDate d) {
        return d == null ? "" : d.format(JOUR);
    }

    private static FichierCsv fichier(String base, Contexte c, StringBuilder sb) {
        String nom = base + (c.codeFiliere == null ? "" : "-" + c.codeFiliere) + "-" + c.libelle.replace('/', '-') + ".csv";
        return new FichierCsv(nom, sb.toString().getBytes(StandardCharsets.UTF_8));
    }
}
