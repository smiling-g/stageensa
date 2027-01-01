package ma.ensa.backend.assistant;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import ma.ensa.backend.candidature.CandidatureService;
import ma.ensa.backend.candidature.dto.CandidatureResponse;
import ma.ensa.backend.commun.MessagesUtilisateur;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.dto.OffreResponse;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.suivi.SuiviService;
import ma.ensa.backend.tableaudebord.TableauDeBordDtos.Echeance;
import ma.ensa.backend.tableaudebord.TableauDeBordService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * Ajout hors cahier des charges (assistant Nis) : résumé des données de l'utilisateur connecté, envoyé avec la question.
 * - Seulement ses propres données : on passe par les services des pages, qui appliquent déjà RG6.
 * - Minimisation : seuls les champs écrits ici sont envoyés (jamais d'e-mail, de téléphone, de numéro étudiant
 *   ni de fichier).
 * - Les statuts sont écrits avec les mots affichés sur le site.
 */
@Service
public class ContexteUtilisateur {

    static final int LISTE_MAX = 15;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    /** Mêmes libellés que l'interface (frontend/src/pages/espace/ui.jsx). */
    private static final Map<String, String> LIBELLES = Map.ofEntries(
            Map.entry("BROUILLON", "Brouillon"), Map.entry("EN_ATTENTE", "En attente"), Map.entry("PUBLIEE", "Publiée"),
            Map.entry("CLOTUREE", "Clôturée"), Map.entry("REFUSEE", "Refusée"), Map.entry("SOUMISE", "Soumise"),
            Map.entry("EN_EXAMEN", "En examen"), Map.entry("ENTRETIEN", "Entretien"), Map.entry("ACCEPTEE", "Acceptée"),
            Map.entry("RETIREE", "Retirée"), Map.entry("ANNULEE", "Annulée"), Map.entry("EXPIREE", "Expirée"),
            Map.entry("A_VALIDER", "À valider"), Map.entry("VALIDEE", "Validée"), Map.entry("SIGNEE", "Signée"),
            Map.entry("VALIDE", "Validé"), Map.entry("REFUSE", "Refusé"),
            Map.entry("STAGE_INITIATION", "stage d'initiation"), Map.entry("STAGE_ETE", "stage d'été"), Map.entry("PFE", "PFE"),
            Map.entry("ASSEZ_BIEN", "assez bien"), Map.entry("BIEN", "bien"), Map.entry("TRES_BIEN", "très bien"),
            Map.entry("PASSABLE", "passable"));

    private final UtilisateurCourant utilisateurCourant;
    private final TableauDeBordService tableauDeBordService;
    private final CandidatureService candidatureService;
    private final ConventionService conventionService;
    private final OffreService offreService;
    private final SuiviService suiviService;
    private final TransactionTemplate lecture;

    public ContexteUtilisateur(UtilisateurCourant utilisateurCourant, TableauDeBordService tableauDeBordService,
            CandidatureService candidatureService, ConventionService conventionService, OffreService offreService,
            SuiviService suiviService, PlatformTransactionManager transactions) {
        this.utilisateurCourant = utilisateurCourant;
        this.tableauDeBordService = tableauDeBordService;
        this.candidatureService = candidatureService;
        this.conventionService = conventionService;
        this.offreService = offreService;
        this.suiviService = suiviService;
        this.lecture = new TransactionTemplate(transactions);
        this.lecture.setReadOnly(true);
    }

    /**
     * Texte décrivant la situation de l'utilisateur connecté (lecture seule, aucune modification).
     * Pas de transaction globale : chaque section passe par un service qui a la sienne, et une section en échec
     * (ex. aucune année ouverte) n'empêche pas les autres. Seul le profil (champs chargés à la demande) est lu
     * dans une courte transaction en lecture seule.
     */
    public String decrire() {
        StringBuilder s = new StringBuilder();
        Utilisateur u = lecture.execute(statut -> {
            Utilisateur x = utilisateurCourant.get();
            s.append(profil(x));
            return x;
        });
        if (u instanceof Etudiant) etudiant(s);
        else if (u instanceof Entreprise) entreprise(s);
        else if (u instanceof Enseignant) enseignant(s);
        else if (u instanceof Coordinateur) coordinateur(s);
        return s.toString().trim();
    }

    private static String profil(Utilisateur u) {
        if (u instanceof Etudiant e) {
            return "Profil : étudiant(e) " + e.getPrenom() + ", filière " + e.getFiliere().getNom()
                    + ", " + e.getLibelleAnnee()
                    + (e.estEnDerniereAnnee() ? " (dernière année)" : "")
                    + ", peut postuler seulement aux offres de type " + libelle(e.typeDeStage())
                    + ", CV dans le profil : " + (e.getCv() != null ? "oui" : "non")
                    + ", compétences cochées : " + e.getCompetences().size() + ".\n";
        }
        if (u instanceof Entreprise en) {
            return "Profil : entreprise " + en.getRaisonSociale() + ", compte " + libelle(en.getStatutCompte()) + ".\n";
        }
        if (u instanceof Enseignant en) {
            return "Profil : enseignant(e) " + en.getPrenom() + " " + en.getNom() + ".\n";
        }
        if (u instanceof Coordinateur c) {
            return "Profil : coordinateur " + (c.getFiliere() != null ? "de la filière " + c.getFiliere().getNom() : "général (toutes les filières)") + ".\n";
        }
        return "";
    }

    // ---------- Étudiant ----------

    private void etudiant(StringBuilder s) {
        section(s, () -> {
            var t = tableauDeBordService.etudiant();
            StringBuilder b = new StringBuilder();
            b.append("Candidatures actives : ").append(t.candidaturesActives()).append(" sur ").append(t.maxActives()).append(" au maximum.\n");
            b.append("Encadrant pédagogique : ").append(t.encadrant() != null ? t.encadrant() : "pas encore affecté").append(".\n");
            b.append("Notifications non lues : ").append(t.notificationsNonLues()).append(".\n");
            b.append(echeances(t.echeances()));
            return b.toString();
        });
        section(s, () -> {
            List<CandidatureResponse> liste = candidatureService.mesCandidatures();
            if (liste.isEmpty()) return "Candidatures : aucune pour l'instant.\n";
            StringBuilder b = new StringBuilder("Candidatures (les plus récentes d'abord) :\n");
            liste.stream().limit(LISTE_MAX).forEach(c -> b.append(candidature(c)));
            return b.toString();
        });
        section(s, () -> conventions("Conventions de stage", conventionService.mesConventions(), false));
    }

    private static String candidature(CandidatureResponse c) {
        StringBuilder b = new StringBuilder("- « ").append(c.offre().titre()).append(" » (")
                .append(libelle(c.offre().type())).append(", ").append(c.offre().entreprise()).append(") : ");
        b.append(c.confirmee() ? "Acceptée et confirmée" : libelle(c.statut()));
        b.append(", envoyée le ").append(jour(c.dateCandidature()));
        if (c.motifRefus() != null && !c.motifRefus().isBlank()) b.append(", motif du refus : « ").append(c.motifRefus()).append(" »");
        if (!c.confirmee() && c.dateLimiteConfirmation() != null && "ACCEPTEE".equals(String.valueOf(c.statut()))) {
            b.append(", à confirmer avant le ").append(heure(c.dateLimiteConfirmation()));
        }
        if (c.entretiens() != null) {
            c.entretiens().forEach(en -> b.append(", entretien le ").append(heure(en.dateHeure()))
                    .append(en.lieu() != null && !en.lieu().isBlank() ? " (" + en.lieu() + ")" : ""));
        }
        if (c.compatibilite() != null) b.append(", compatibilité ").append(c.compatibilite()).append(" %");
        return b.append(".\n").toString();
    }

    // ---------- Entreprise ----------

    private void entreprise(StringBuilder s) {
        section(s, () -> {
            var t = tableauDeBordService.entreprise();
            return "Candidatures reçues par statut : " + compteurs(t.candidaturesParStatut()) + ".\n"
                    + "Candidatures nouvelles à examiner : " + t.candidaturesANouveau() + ".\n"
                    + "Conventions par statut : " + compteurs(t.conventionsParStatut()) + ".\n"
                    + "Évaluations de stagiaires à faire : " + t.evaluationsAFaire() + ".\n"
                    + echeances(t.echeances());
        });
        section(s, () -> {
            List<OffreResponse> offres = offreService.mesOffres();
            if (offres.isEmpty()) return "Offres : aucune pour l'instant.\n";
            StringBuilder b = new StringBuilder("Offres :\n");
            offres.stream().limit(LISTE_MAX).forEach(o -> {
                b.append("- « ").append(o.titre()).append(" » (").append(libelle(o.type())).append(", ")
                        .append(o.nombrePlaces()).append(o.nombrePlaces() > 1 ? " places" : " place")
                        .append(", date limite ").append(jour(o.dateLimite())).append(") : ").append(libelle(o.statut()));
                if (o.validations() != null && !o.validations().isEmpty()) {
                    b.append(" ; validation par filière : ").append(o.validations().stream()
                            .map(v -> v.filiere() + " " + libelle(v.statut()) + (v.motif() != null && !v.motif().isBlank() ? " (motif : " + v.motif() + ")" : ""))
                            .collect(Collectors.joining(", ")));
                }
                b.append(".\n");
            });
            return b.toString();
        });
        section(s, () -> conventions("Conventions de stage", conventionService.mesConventions(), true));
    }

    // ---------- Enseignant ----------

    private void enseignant(StringBuilder s) {
        section(s, () -> {
            var t = tableauDeBordService.enseignant();
            return "Étudiants encadrés : " + t.etudiantsEncadres() + " sur " + t.maxEncadres() + " au maximum.\n"
                    + "Rapports d'avancement sans commentaire : " + t.rapportsSansCommentaire() + ".\n"
                    + "Soutenances à venir : " + t.soutenancesAVenir() + ".\n"
                    + "Notes à saisir : " + t.notesASaisir() + ".\n"
                    + echeances(t.echeances());
        });
        section(s, () -> conventions("Stages suivis", suiviService.mesEtudiants(), true));
    }

    // ---------- Coordinateur ----------

    private void coordinateur(StringBuilder s) {
        section(s, () -> {
            var t = tableauDeBordService.coordinateur(null);
            StringBuilder b = new StringBuilder();
            b.append("Année universitaire affichée : ").append(t.annee()).append(t.anneeCloturee() ? " (clôturée, lecture seule)" : "").append(".\n");
            b.append("À traiter : ").append(aTraiter(t.aTraiter())).append(".\n");
            b.append("Taux de placement : ").append(String.format(java.util.Locale.FRENCH, "%.1f", t.tauxPlacement())).append(" %.\n");
            b.append("Offres par statut : ").append(compteurs(t.offresParStatut())).append(".\n");
            b.append("Conventions par statut : ").append(compteurs(t.conventionsParStatut())).append(".\n");
            if (t.alertes() != null && !t.alertes().isEmpty()) {
                b.append("Alertes :\n");
                t.alertes().stream().limit(LISTE_MAX).forEach(a -> b.append("- ").append(MessagesUtilisateur.sansRepere(a.texte()))
                        .append(a.detail() != null && !a.detail().isBlank() ? " (" + MessagesUtilisateur.sansRepere(a.detail()) + ")" : "").append(".\n"));
            }
            return b.toString();
        });
    }

    private static String aTraiter(Map<String, Long> m) {
        Map<String, String> noms = Map.of("comptes", "comptes entreprise à valider", "offres", "offres en attente de validation",
                "conventions", "conventions à valider", "signatures", "conventions signées à vérifier", "sansEncadrant", "stages sans encadrant",
                "soutenances", "soutenances à planifier", "pv", "procès-verbaux à valider");
        return m.entrySet().stream().map(e -> e.getValue() + " " + noms.getOrDefault(e.getKey(), e.getKey()))
                .collect(Collectors.joining(", "));
    }

    // ---------- Commun ----------

    private static String conventions(String titre, List<ConventionResponse> liste, boolean avecEtudiant) {
        if (liste.isEmpty()) return titre + " : aucune pour l'instant.\n";
        StringBuilder b = new StringBuilder(titre).append(" :\n");
        liste.stream().limit(LISTE_MAX).forEach(c -> {
            b.append("- ").append(c.numero() != null ? c.numero() + " " : "").append("(")
                    .append(libelle(c.type())).append(" « ").append(c.offre()).append(" », ").append(c.entreprise());
            if (avecEtudiant) b.append(", étudiant(e) ").append(c.etudiant());
            b.append(") : ").append(libelle(c.statut()));
            if (c.dateDebut() != null) b.append(", du ").append(jour(c.dateDebut())).append(" au ").append(jour(c.dateFin()));
            if (c.motifRefus() != null && !c.motifRefus().isBlank()) b.append(", motif du refus : « ").append(c.motifRefus()).append(" »");
            b.append(", PDF ").append(c.pdfDisponible() ? "disponible" : "pas encore généré");
            b.append(", version signée ").append(c.signatureAVerifier() ? "déposée, à vérifier par le coordinateur" : c.versionSigneeDisponible() ? "déposée" : "non déposée");
            if (c.motifRejetSignature() != null) b.append(", dernier fichier signé rejeté : « ").append(c.motifRejetSignature()).append(" »");
            if (c.encadrant() != null) b.append(", encadrant ").append(c.encadrant());
            if (c.evaluee()) b.append(", fiche d'évaluation du tuteur disponible");
            if (c.attestation() != null) b.append(", attestation de fin de stage ").append(c.attestation()).append(" délivrée");
            if (c.noteFinale() != null) {
                b.append(", note finale ").append(String.format(java.util.Locale.FRENCH, "%.2f", c.noteFinale())).append("/20");
                if (c.admis() != null) b.append(c.admis() ? ", admis(e)" : ", ajourné(e)");
                if (c.mention() != null) b.append(", mention ").append(libelle(c.mention()));
            }
            b.append(".\n");
        });
        return b.toString();
    }

    private static String echeances(List<Echeance> liste) {
        if (liste == null || liste.isEmpty()) return "Prochaines échéances : aucune.\n";
        StringBuilder b = new StringBuilder("Prochaines échéances :\n");
        liste.stream().limit(8).forEach(e -> b.append("- ").append(jour(e.date())).append(" : ")
                .append(MessagesUtilisateur.sansRepere(e.libelle())).append(".\n"));
        return b.toString();
    }

    private static String compteurs(Map<String, Long> m) {
        if (m == null || m.isEmpty()) return "aucune";
        return m.entrySet().stream().map(e -> libelle(e.getKey()) + " " + e.getValue()).collect(Collectors.joining(", "));
    }

    /** Une section ne doit jamais empêcher Nis de répondre (ex. aucune année ouverte) : elle est alors ignorée. */
    private static void section(StringBuilder s, Supplier<String> contenu) {
        try {
            s.append(contenu.get());
        } catch (RuntimeException e) {
            // section indisponible pour ce compte : on continue sans elle
        }
    }

    static String libelle(Object valeur) {
        if (valeur == null) return "";
        String v = String.valueOf(valeur);
        return LIBELLES.getOrDefault(v, v);
    }

    private static String jour(LocalDate d) {
        return d == null ? "?" : d.format(JOUR);
    }

    private static String jour(LocalDateTime d) {
        return d == null ? "?" : d.format(JOUR);
    }

    private static String heure(LocalDateTime d) {
        return d == null ? "?" : d.format(HEURE);
    }
}
