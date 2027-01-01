package ma.ensa.backend.tableaudebord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.convention.Convention;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.referentiel.FiliereRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.tableaudebord.TableauDeBordDtos.*;
import ma.ensa.backend.transversal.JournalActionRepository;
import ma.ensa.backend.transversal.NotificationRepository;
import ma.ensa.backend.transversal.ParametreService;
import ma.ensa.backend.utilisateur.*;

/**
 * F7.2, F7.3 : tableaux de bord. Les chiffres viennent de requêtes d'agrégation (COUNT ... GROUP BY)
 * exécutées par la base, et non de boucles Java sur toutes les lignes.
 */
@Service
public class TableauDeBordService {

    private static final List<StatutCandidature> ACTIVES =
            List.of(StatutCandidature.SOUMISE, StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN);

    private final EntityManager em;
    private final UtilisateurCourant utilisateurCourant;
    private final AnneeUniversitaireRepository anneeRepository;
    private final FiliereRepository filiereRepository;
    private final ParametreService parametreService;
    private final NotificationRepository notificationRepository;
    private final JournalActionRepository journalRepository;
    private final UtilisateurRepository utilisateurRepository;

    public TableauDeBordService(EntityManager em, UtilisateurCourant utilisateurCourant,
            AnneeUniversitaireRepository anneeRepository, FiliereRepository filiereRepository,
            ParametreService parametreService, NotificationRepository notificationRepository,
            JournalActionRepository journalRepository, UtilisateurRepository utilisateurRepository) {
        this.em = em;
        this.utilisateurCourant = utilisateurCourant;
        this.anneeRepository = anneeRepository;
        this.filiereRepository = filiereRepository;
        this.parametreService = parametreService;
        this.notificationRepository = notificationRepository;
        this.journalRepository = journalRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    // ============================ F7.2 : étudiant ============================

    @Transactional(readOnly = true)
    public TableauEtudiant etudiant() {
        Etudiant e = utilisateurCourant.etudiant();
        Map<String, Long> parStatut = groupes("""
                select c.statut, count(c) from Candidature c where c.etudiant.id = :id group by c.statut""",
                Map.of("id", e.getId()));
        long actives = ACTIVES.stream().mapToLong(s -> parStatut.getOrDefault(s.name(), 0L)).sum();

        List<Element> enCours = em.createQuery("""
                select c.id, o.titre, en.raisonSociale, c.statut, c.dateCandidature from Candidature c
                join c.offre o join o.entreprise en
                where c.etudiant.id = :id and (c.statut in :actives or (c.statut = :acc and c.dateConfirmation is null))
                order by c.dateCandidature desc""", Object[].class)
                .setParameter("id", e.getId()).setParameter("actives", ACTIVES)
                .setParameter("acc", StatutCandidature.ACCEPTEE).getResultList().stream()
                .map(r -> new Element((Long) r[0], (String) r[1], (String) r[2], r[3].toString(),
                        ((LocalDateTime) r[4]).toLocalDate())).toList();

        List<Echeance> echeances = new ArrayList<>();
        LocalDate aujourdhui = LocalDate.now();
        // Entretiens à venir (RG21)
        em.createQuery("""
                select en.dateHeure, o.titre from Entretien en join en.candidature c join c.offre o
                where c.etudiant.id = :id and en.dateHeure >= :maintenant and c.statut = :statut""", Object[].class)
                .setParameter("id", e.getId()).setParameter("maintenant", LocalDateTime.now())
                .setParameter("statut", StatutCandidature.ENTRETIEN).getResultList()
                .forEach(r -> echeances.add(new Echeance(((LocalDateTime) r[0]).toLocalDate(),
                        "Entretien : " + r[1] + " à " + ((LocalDateTime) r[0]).toLocalTime(), "ENTRETIEN")));
        // Délai de confirmation des acceptations (RG22)
        int delai = parametreService.entier(ParametreService.DELAI_CONFIRMATION_JOURS);
        em.createQuery("""
                select c.dateAcceptation, o.titre from Candidature c join c.offre o
                where c.etudiant.id = :id and c.statut = :acc and c.dateConfirmation is null""", Object[].class)
                .setParameter("id", e.getId()).setParameter("acc", StatutCandidature.ACCEPTEE).getResultList()
                .forEach(r -> echeances.add(new Echeance(((LocalDateTime) r[0]).toLocalDate().plusDays(delai),
                        "Dernier jour pour confirmer : " + r[1] + " (RG22)", "CONFIRMATION")));

        // Convention la plus récente
        List<Convention> conventions = em.createQuery("""
                select c from Convention c where c.candidature.etudiant.id = :id order by c.id desc""", Convention.class)
                .setParameter("id", e.getId()).setMaxResults(1).getResultList();
        Element convention = null;
        String encadrant = null;
        if (!conventions.isEmpty()) {
            Convention c = conventions.get(0);
            convention = new Element(c.getId(), c.getNumero() != null ? c.getNumero() : c.getCandidature().getOffre().getTitre(),
                    c.getCandidature().getOffre().getEntreprise().getRaisonSociale(), c.getStatut().name(), c.getDateDebut());
            encadrant = em.createQuery("select a.enseignant from Affectation a where a.convention.id = :id", Enseignant.class)
                    .setParameter("id", c.getId()).getResultList().stream().findFirst().map(Enseignant::getNomComplet).orElse(null);
            echeancesConvention(c, aujourdhui, echeances);
        }
        echeances.removeIf(x -> x.date() == null || x.date().isBefore(aujourdhui));
        echeances.sort(Comparator.comparing(Echeance::date));

        return new TableauEtudiant(actives, parametreService.entier(ParametreService.CANDIDATURES_MAX_ACTIVES), parStatut,
                enCours, convention, encadrant, echeances, notificationRepository.countByDestinataireIdAndLueFalse(e.getId()));
    }

    private void echeancesConvention(Convention c, LocalDate aujourdhui, List<Echeance> echeances) {
        StatutConvention st = c.getStatut();
        if (st == StatutConvention.VALIDEE && c.getVersionSignee() == null) {
            echeances.add(new Echeance(c.getDateDebut().minusDays(1), "Déposer la convention signée avant le début du stage (RG27)", "CONVENTION"));
        }
        if (st != StatutConvention.SIGNEE) return;
        if (c.getDateDebut().isAfter(aujourdhui)) {
            echeances.add(new Echeance(c.getDateDebut(), "Début du stage", "STAGE"));
        }
        int frequence = parametreService.entier(ParametreService.FREQUENCE_RAPPORT_JOURS);
        if (!c.getDateFin().isBefore(aujourdhui)) {
            LocalDate dernier = em.createQuery("""
                    select max(r.dateDepot) from RapportAvancement r where r.convention.id = :id""", LocalDateTime.class)
                    .setParameter("id", c.getId()).getSingleResult() instanceof LocalDateTime d ? d.toLocalDate() : c.getDateDebut();
            LocalDate prochain = dernier.plusDays(frequence);
            echeances.add(new Echeance(prochain.isBefore(aujourdhui) ? aujourdhui : prochain,
                    prochain.isBefore(aujourdhui) ? "Rapport d'avancement EN RETARD (RG33)" : "Prochain rapport d'avancement (RG33)", "RAPPORT"));
            echeances.add(new Echeance(c.getDateFin(), "Fin du stage", "STAGE"));
        }
        if (c.getCandidature().getOffre().getType() == TypeOffre.PFE) {
            em.createQuery("select s.dateHeure, s.salle.nom from Soutenance s where s.convention.id = :id", Object[].class)
                    .setParameter("id", c.getId()).getResultList()
                    .forEach(r -> echeances.add(new Echeance(((LocalDateTime) r[0]).toLocalDate(),
                            "Soutenance à " + ((LocalDateTime) r[0]).toLocalTime() + ", salle " + r[1], "SOUTENANCE")));
        }
    }

    // ============================ F7.3 : coordinateur ============================

    @Transactional(readOnly = true)
    public TableauCoordinateur coordinateur(Long anneeId) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        AnneeUniversitaire annee = anneeId != null
                ? anneeRepository.findById(anneeId).orElseThrow(() -> new ResourceNotFoundException("Année " + anneeId + " introuvable"))
                : anneeRepository.enCours().orElse(null);
        long a = annee == null ? -1L : annee.getId();
        // RG6 : un coordinateur de filière ne voit que sa filière ; -1 = coordinateur général (toutes)
        long f = coord.getFiliere() == null ? -1L : coord.getFiliere().getId();
        Map<String, Object> p = Map.of("a", a, "f", f);

        // RG47 : taux de placement = étudiants avec convention SIGNEE / étudiants de la filière, pour l'année choisie
        Map<String, Long> totaux = groupes("""
                select fi.code, count(e) from Etudiant e join e.filiere fi
                where e.anneeUniversitaire.id = :a and (:f = -1 or fi.id = :f) group by fi.code""", p);
        Map<String, Long> signees = groupes("""
                select fi.code, count(distinct e.id) from Convention c join c.candidature ca join ca.etudiant e join e.filiere fi
                where c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE and c.anneeUniversitaire.id = :a
                and (:f = -1 or fi.id = :f) group by fi.code""", p);
        List<PlacementFiliere> placement = filiereRepository.findAll().stream()
                .filter(fi -> f == -1 || fi.getId() == f)
                .map(fi -> {
                    long t = totaux.getOrDefault(fi.getCode(), 0L), s = signees.getOrDefault(fi.getCode(), 0L);
                    return new PlacementFiliere(fi.getCode(), fi.getNom(), s, t, taux(s, t));
                })
                .sorted(Comparator.comparingDouble(PlacementFiliere::taux).reversed()).toList();
        long totalEtudiants = totaux.values().stream().mapToLong(Long::longValue).sum();
        long totalSignees = signees.values().stream().mapToLong(Long::longValue).sum();

        String filtreOffre = " and (:f = -1 or exists (select 1 from Offre o2 join o2.filieres ff where o2 = o and ff.id = :f))";
        Map<String, Long> offres = groupes("select o.statut, count(o) from Offre o where o.anneeUniversitaire.id = :a"
                + filtreOffre + " group by o.statut", p);
        // Publiée pour une filière : son coordinateur l'a validée (F2.3)
        String publiees = " and o.statut in (ma.ensa.backend.offre.StatutOffre.PUBLIEE, ma.ensa.backend.offre.StatutOffre.CLOTUREE)"
                + " and (:f = -1 or exists (select 1 from ValidationFiliere vf where vf.offre = o and vf.filiere.id = :f"
                + " and vf.statut = ma.ensa.backend.offre.StatutValidationFiliere.VALIDEE))";
        List<Libelle> secteurs = libelles("select en.secteur, count(o) from Offre o join o.entreprise en where o.anneeUniversitaire.id = :a"
                + publiees + " group by en.secteur order by count(o) desc", p);
        List<Libelle> villes = libelles("select o.lieu, count(o) from Offre o where o.anneeUniversitaire.id = :a"
                + publiees + " group by o.lieu order by count(o) desc", p);

        String filtreConv = " and (:f = -1 or c.candidature.etudiant.filiere.id = :f)";
        Map<String, Long> conventions = groupes("select c.statut, count(c) from Convention c where c.anneeUniversitaire.id = :a"
                + filtreConv + " group by c.statut", p);
        List<Element> enAttente = em.createQuery("""
                select c.id, e.nom, e.prenom, en.raisonSociale, c.dateDebut from Convention c join c.candidature ca
                join ca.etudiant e join ca.offre o join o.entreprise en
                where c.statut = ma.ensa.backend.convention.StatutConvention.A_VALIDER and c.anneeUniversitaire.id = :a
                and (:f = -1 or e.filiere.id = :f) order by c.dateDebut""", Object[].class)
                .setParameter("a", a).setParameter("f", f).setMaxResults(5).getResultList().stream()
                .map(r -> new Element((Long) r[0], r[2] + " " + r[1], (String) r[3], "A_VALIDER", (LocalDate) r[4])).toList();

        // F5.1, RG32 : charge des encadrants pour l'année
        int max = parametreService.entier(ParametreService.MAX_ETUDIANTS_ENCADRANT);
        Map<Long, Long> charges = new HashMap<>();
        em.createQuery("""
                select a.enseignant.id, count(a) from Affectation a where a.convention.anneeUniversitaire.id = :a
                and a.convention.statut <> ma.ensa.backend.convention.StatutConvention.ANNULEE
                group by a.enseignant.id""", Object[].class).setParameter("a", a).getResultList()
                .forEach(r -> charges.put((Long) r[0], (Long) r[1]));
        List<ChargeEncadrant> chargeEncadrants = utilisateurRepository.findByRole(Role.ENSEIGNANT).stream()
                .map(u -> new ChargeEncadrant(u.getId(), u.getNomComplet(), charges.getOrDefault(u.getId(), 0L), max))
                .sorted(Comparator.comparingLong(ChargeEncadrant::charge).reversed()).toList();

        Map<String, Long> aTraiter = new LinkedHashMap<>();
        // Comptes entreprises : à traiter seulement par le coordinateur général (F1.6)
        aTraiter.put("comptes", coord.getFiliere() != null || annee == null || annee.isCloturee() ? 0L : compter("""
                select count(en) from Entreprise en where en.statutCompte = ma.ensa.backend.utilisateur.StatutCompteEntreprise.EN_ATTENTE""",
                Map.of()));
        // F2.3 : même compte que l'écran « Offres à valider » : une offre déjà publiée pour une filière peut attendre la décision d'une autre
        aTraiter.put("offres", compter("""
                select count(distinct o) from Offre o join o.validations v where o.anneeUniversitaire.id = :a
                and o.statut in (ma.ensa.backend.offre.StatutOffre.EN_ATTENTE, ma.ensa.backend.offre.StatutOffre.PUBLIEE)
                and v.statut = ma.ensa.backend.offre.StatutValidationFiliere.EN_ATTENTE and (:f = -1 or v.filiere.id = :f)""", p));
        aTraiter.put("conventions", conventions.getOrDefault("A_VALIDER", 0L));
        aTraiter.put("signatures", compter("""
                select count(c) from Convention c where c.anneeUniversitaire.id = :a
                and c.statut = ma.ensa.backend.convention.StatutConvention.VALIDEE and c.versionSignee is not null""" + filtreConv, p));
        aTraiter.put("sansEncadrant", compter("""
                select count(c) from Convention c where c.anneeUniversitaire.id = :a
                and c.statut in (ma.ensa.backend.convention.StatutConvention.VALIDEE, ma.ensa.backend.convention.StatutConvention.SIGNEE)
                and not exists (select 1 from Affectation af where af.convention = c)""" + filtreConv, p));
        // RG38 : PFE signé, sans soutenance, stage terminé ou rapport final déposé
        aTraiter.put("soutenances", compter("""
                select count(c) from Convention c where c.anneeUniversitaire.id = :a
                and c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE
                and c.candidature.offre.type = ma.ensa.backend.offre.TypeOffre.PFE
                and not exists (select 1 from Soutenance s where s.convention = c)
                and (c.dateFin <= :aujourdhui or exists (select 1 from RapportFinal rf where rf.convention = c))""" + filtreConv,
                Map.of("a", a, "f", f, "aujourdhui", LocalDate.now())));
        // PV validable : les trois notes du jury sont saisies (F6.5) ; sinon on attend le jury, pas le coordinateur
        aTraiter.put("pv", compter("""
                select count(s) from Soutenance s where s.convention.anneeUniversitaire.id = :a and s.dateHeure < :maintenant
                and not exists (select 1 from ProcesVerbal pv where pv.soutenance = s and pv.valide = true)
                and exists (select 1 from MembreJury m where m.jury = s.jury)
                and not exists (select 1 from MembreJury m where m.jury = s.jury and m.note is null)
                and (:f = -1 or s.convention.candidature.etudiant.filiere.id = :f)""",
                Map.of("a", a, "f", f, "maintenant", LocalDateTime.now())));

        if (annee != null && annee.isCloturee()) aTraiter.replaceAll((k, v) -> 0L); // RG48 : plus rien à faire dans une année archivée

        Map<String, Long> kpis = new LinkedHashMap<>();
        kpis.put("etudiants", totalEtudiants);
        kpis.put("entreprises", compter("""
                select count(en) from Entreprise en where en.statutCompte = ma.ensa.backend.utilisateur.StatutCompteEntreprise.VALIDE""", Map.of()));
        // Même total que « Offres par secteur », « Offres par ville » et l'Observatoire : publiées, clôturées comprises
        kpis.put("offres", secteurs.stream().mapToLong(Libelle::value).sum());
        kpis.put("candidatures", compter("select count(c) from Candidature c where c.offre.anneeUniversitaire.id = :a"
                + " and (:f = -1 or c.etudiant.filiere.id = :f)", p));
        kpis.put("conventions", conventions.values().stream().mapToLong(Long::longValue).sum());
        kpis.put("signees", totalSignees);

        List<Libelle> parMois = new ArrayList<>();
        java.time.YearMonth[] suivant = {null};
        em.createQuery("""
                select year(c.dateCandidature), month(c.dateCandidature), count(c) from Candidature c
                where c.offre.anneeUniversitaire.id = :a and (:f = -1 or c.etudiant.filiere.id = :f)
                group by year(c.dateCandidature), month(c.dateCandidature)
                order by year(c.dateCandidature), month(c.dateCandidature)""", Object[].class)
                .setParameter("a", a).setParameter("f", f).getResultList()
                .forEach(r -> {
                    // Un mois sans candidature compte 0 : la courbe ne saute aucun mois
                    java.time.YearMonth mois = java.time.YearMonth.of(((Number) r[0]).intValue(), ((Number) r[1]).intValue());
                    while (suivant[0] != null && suivant[0].isBefore(mois)) {
                        parMois.add(new Libelle(nomMois(suivant[0]), 0L));
                        suivant[0] = suivant[0].plusMonths(1);
                    }
                    parMois.add(new Libelle(nomMois(mois), ((Number) r[2]).longValue()));
                    suivant[0] = mois.plusMonths(1);
                });

        return new TableauCoordinateur(annee == null ? null : annee.getId(), annee == null ? null : annee.getLibelle(),
                annee != null && annee.isCloturee(), coord.getFiliere() == null ? "Toutes les filières" : coord.getFiliere().getNom(),
                aTraiter, kpis, taux(totalSignees, totalEtudiants), placement, offres, secteurs, villes, conventions,
                enAttente, chargeEncadrants, parMois, alertes(a, f), activite(annee));
    }

    private static String nomMois(java.time.YearMonth m) {
        return m.getMonth().getDisplayName(TextStyle.SHORT, Locale.FRENCH);
    }

    /** RG28 et RG33 : conventions non signées proches du début, rapports d'avancement en retard. */
    private List<Alerte> alertes(long a, long f) {
        List<Alerte> alertes = new ArrayList<>();
        LocalDate aujourdhui = LocalDate.now();
        int jours = parametreService.entier(ParametreService.ALERTE_CONVENTION_JOURS);
        em.createQuery("""
                select e.prenom, e.nom, en.raisonSociale, c.dateDebut from Convention c join c.candidature ca
                join ca.etudiant e join ca.offre o join o.entreprise en
                where c.anneeUniversitaire.id = :a and (:f = -1 or e.filiere.id = :f)
                and c.statut in (ma.ensa.backend.convention.StatutConvention.BROUILLON,
                    ma.ensa.backend.convention.StatutConvention.A_VALIDER, ma.ensa.backend.convention.StatutConvention.VALIDEE)
                and c.dateDebut between :aujourdhui and :limite order by c.dateDebut""", Object[].class)
                .setParameter("a", a).setParameter("f", f).setParameter("aujourdhui", aujourdhui)
                .setParameter("limite", aujourdhui.plusDays(jours)).getResultList()
                .forEach(r -> alertes.add(new Alerte("convention", "Convention non signée : " + r[0] + " " + r[1] + " chez " + r[2],
                        "Début le " + ((LocalDate) r[3]).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " (RG28)")));
        int frequence = parametreService.entier(ParametreService.FREQUENCE_RAPPORT_JOURS);
        LocalDateTime seuil = aujourdhui.minusDays(frequence).atStartOfDay();
        em.createQuery("""
                select e.prenom, e.nom from Convention c join c.candidature ca join ca.etudiant e
                where c.anneeUniversitaire.id = :a and (:f = -1 or e.filiere.id = :f)
                and c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE
                and c.dateDebut <= :debutMax and c.dateFin >= :aujourdhui
                and not exists (select 1 from RapportAvancement r where r.convention = c and r.dateDepot >= :seuil)""", Object[].class)
                .setParameter("a", a).setParameter("f", f).setParameter("debutMax", aujourdhui.minusDays(frequence))
                .setParameter("aujourdhui", aujourdhui).setParameter("seuil", seuil).getResultList()
                .forEach(r -> alertes.add(new Alerte("rapport", "Rapport d'avancement en retard : " + r[0] + " " + r[1],
                        "Aucun dépôt depuis plus de " + frequence + " jours (RG33)")));
        return alertes;
    }

    private List<Activite> activite(AnneeUniversitaire annee) {
        if (annee == null) return List.of();
        var p = anneeRepository.periode(annee.getId());
        return journalRepository.findTop6ByDateHeureGreaterThanEqualAndDateHeureLessThanOrderByDateHeureDesc(p.debut(), p.fin()).stream()
                .map(j -> new Activite(j.getAction() + " : " + j.getDetails(), j.getAuteur(), j.getDateHeure())).toList();
    }

    // ============================ Entreprise et enseignant ============================

    @Transactional(readOnly = true)
    public TableauEntreprise entreprise() {
        Entreprise en = utilisateurCourant.entreprise();
        Map<String, Object> p = Map.of("id", en.getId());
        Map<String, Long> offres = groupes("select o.statut, count(o) from Offre o where o.entreprise.id = :id group by o.statut", p);
        Map<String, Long> candidatures = groupes("""
                select c.statut, count(c) from Candidature c where c.offre.entreprise.id = :id group by c.statut""", p);
        Map<String, Long> conventions = groupes("""
                select c.statut, count(c) from Convention c where c.candidature.offre.entreprise.id = :id group by c.statut""", p);
        long evaluations = compter("""
                select count(c) from Convention c where c.candidature.offre.entreprise.id = :id
                and c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE and c.dateFin < :aujourdhui
                and c.anneeUniversitaire.cloturee = false
                and not exists (select 1 from EvaluationTuteur ev where ev.convention = c)""",
                Map.of("id", en.getId(), "aujourdhui", LocalDate.now()));
        List<Echeance> echeances = new ArrayList<>();
        em.createQuery("""
                select en2.dateHeure, e.prenom, e.nom from Entretien en2 join en2.candidature c join c.etudiant e
                where c.offre.entreprise.id = :id and en2.dateHeure >= :maintenant order by en2.dateHeure""", Object[].class)
                .setParameter("id", en.getId()).setParameter("maintenant", LocalDateTime.now()).getResultList()
                .forEach(r -> echeances.add(new Echeance(((LocalDateTime) r[0]).toLocalDate(),
                        "Entretien avec " + r[1] + " " + r[2] + " à " + ((LocalDateTime) r[0]).toLocalTime(), "ENTRETIEN")));
        em.createQuery("""
                select o.dateLimite, o.titre from Offre o where o.entreprise.id = :id
                and o.statut = ma.ensa.backend.offre.StatutOffre.PUBLIEE and o.dateLimite >= :aujourdhui""", Object[].class)
                .setParameter("id", en.getId()).setParameter("aujourdhui", LocalDate.now()).getResultList()
                .forEach(r -> echeances.add(new Echeance((LocalDate) r[0], "Date limite de l'offre « " + r[1] + " »", "OFFRE")));
        echeances.sort(Comparator.comparing(Echeance::date));
        return new TableauEntreprise(en.getStatutCompte().name(), offres, candidatures,
                candidatures.getOrDefault("SOUMISE", 0L), conventions, evaluations, echeances);
    }

    @Transactional(readOnly = true)
    public TableauEnseignant enseignant() {
        Enseignant e = utilisateurCourant.enseignant();
        Long anneeId = anneeRepository.enCours().map(AnneeUniversitaire::getId).orElse(-1L);
        long encadres = compter("""
                select count(a) from Affectation a where a.enseignant.id = :id and a.convention.anneeUniversitaire.id = :a
                and a.convention.statut <> ma.ensa.backend.convention.StatutConvention.ANNULEE""",
                Map.of("id", e.getId(), "a", anneeId));
        long sansCommentaire = compter("""
                select count(r) from RapportAvancement r where exists (select 1 from Affectation a
                    where a.convention = r.convention and a.enseignant.id = :id)
                and not exists (select 1 from Commentaire co where co.rapport = r and co.auteur.id = :id)""", Map.of("id", e.getId()));
        Map<String, Object> pj = Map.of("id", e.getId(), "maintenant", LocalDateTime.now());
        long aVenir = compter("""
                select count(s) from Soutenance s join s.jury j join j.membres m
                where m.enseignant.id = :id and s.dateHeure >= :maintenant""", pj);
        long notes = compter("""
                select count(s) from Soutenance s join s.jury j join j.membres m
                where m.enseignant.id = :id and m.note is null and s.dateHeure <= :maintenant""", pj);
        List<Echeance> echeances = new ArrayList<>();
        em.createQuery("""
                select s.dateHeure, e2.prenom, e2.nom, s.salle.nom from Soutenance s join s.jury j join j.membres m
                join s.convention c join c.candidature ca join ca.etudiant e2
                where m.enseignant.id = :id and s.dateHeure >= :maintenant order by s.dateHeure""", Object[].class)
                .setParameter("id", e.getId()).setParameter("maintenant", LocalDateTime.now()).getResultList()
                .forEach(r -> echeances.add(new Echeance(((LocalDateTime) r[0]).toLocalDate(),
                        "Soutenance de " + r[1] + " " + r[2] + " à " + ((LocalDateTime) r[0]).toLocalTime() + ", " + r[3], "SOUTENANCE")));
        return new TableauEnseignant(encadres, parametreService.entier(ParametreService.MAX_ETUDIANTS_ENCADRANT),
                sansCommentaire, aVenir, notes, echeances);
    }

    // ============================ Outils ============================

    private static double taux(long signees, long total) {
        return total == 0 ? 0 : Math.round(1000.0 * signees / total) / 10.0;
    }

    private Map<String, Long> groupes(String jpql, Map<String, Object> params) {
        var q = em.createQuery(jpql, Object[].class);
        params.forEach(q::setParameter);
        Map<String, Long> m = new LinkedHashMap<>();
        for (Object[] r : q.getResultList()) m.put(String.valueOf(r[0]), ((Number) r[1]).longValue());
        return m;
    }

    private List<Libelle> libelles(String jpql, Map<String, Object> params) {
        return groupes(jpql, params).entrySet().stream().map(x -> new Libelle(x.getKey(), x.getValue())).toList();
    }

    private long compter(String jpql, Map<String, Object> params) {
        var q = em.createQuery(jpql, Long.class);
        params.forEach(q::setParameter);
        return q.getSingleResult();
    }
}
