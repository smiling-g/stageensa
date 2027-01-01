package ma.ensa.backend.tableaudebord;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import ma.ensa.backend.candidature.CandidatureService;
import ma.ensa.backend.candidature.StatutCandidature;
import ma.ensa.backend.compte.CompteService;
import ma.ensa.backend.convention.ConventionService;
import ma.ensa.backend.convention.StatutConvention;
import ma.ensa.backend.convention.dto.ConventionResponse;
import ma.ensa.backend.offre.OffreService;
import ma.ensa.backend.offre.StatutOffre;
import ma.ensa.backend.offre.TypeOffre;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.securite.JwtService;
import ma.ensa.backend.soutenance.SoutenanceService;
import ma.ensa.backend.suivi.SuiviService;
import ma.ensa.backend.utilisateur.*;

/**
 * Pour chaque compte de démonstration des quatre rôles : les chiffres du tableau de bord sont ceux des listes
 * ouvertes par « Voir », chaque document annoncé se télécharge, et les dates d'un stage se suivent.
 */
@SpringBootTest
@ActiveProfiles("local")
@Transactional
class CoherenceDonneesDemoTest {

    @Autowired EntityManager em;
    @Autowired JwtService jwtService;
    @Autowired TableauDeBordService tableau;
    @Autowired CandidatureService candidatures;
    @Autowired ConventionService conventions;
    @Autowired OffreService offres;
    @Autowired SuiviService suivi;
    @Autowired SoutenanceService soutenances;
    @Autowired CompteService comptes;
    @Autowired ma.ensa.backend.observatoire.ObservatoireService observatoire;
    @Autowired ma.ensa.backend.attestation.AttestationService attestations;
    @Autowired ma.ensa.backend.suivi.FicheEvaluationService fiches;

    private final List<String> ecarts = new ArrayList<>();

    private <T extends Utilisateur> List<T> tous(Class<T> type) {
        return em.createQuery("select u from " + type.getSimpleName() + " u where u.actif = true order by u.id", type).getResultList();
    }

    private void connecter(Utilisateur u) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwtService.decoder().decode(jwtService.creer(u))));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private void egal(Utilisateur u, String quoi, Object chiffre, Object liste) {
        if (!String.valueOf(chiffre).equals(String.valueOf(liste))) ecarts.add(u.getNomComplet() + ", " + quoi + " : tableau " + chiffre + ", liste " + liste);
    }

    private static <T> Map<String, Long> parStatut(List<T> liste, Function<T, Enum<?>> statut) {
        return liste.stream().collect(Collectors.groupingBy(x -> statut.apply(x).name(), java.util.TreeMap::new, Collectors.counting()));
    }

    private void verdict() {
        assertTrue(ecarts.isEmpty(), () -> ecarts.size() + " écart(s) :\n" + String.join("\n", ecarts));
    }

    /** Convention validée ou signée : les deux versions du PDF et, si elle est signée, la version signée s'ouvrent. */
    private void documents(Utilisateur u, ConventionResponse c) {
        if (c.statut() != StatutConvention.VALIDEE && c.statut() != StatutConvention.SIGNEE) return;
        if (!c.pdfDisponible()) {
            ecarts.add(u.getNomComplet() + " : convention " + c.numero() + " sans PDF");
            return;
        }
        for (boolean vierge : new boolean[] {false, true}) {
            byte[] pdf = conventions.pdf(c.id(), vierge).getContenu();
            if (pdf.length < 1000 || pdf[0] != '%') ecarts.add(u.getNomComplet() + " : PDF illisible pour " + c.numero());
        }
        if (c.statut() == StatutConvention.SIGNEE && conventions.versionSignee(c.id()).getContenu().length < 1000) ecarts.add(c.numero() + " : version signée illisible");
    }

    @Test
    void etudiants() {
        for (Etudiant e : tous(Etudiant.class)) {
            connecter(e);
            var t = tableau.etudiant();
            var mes = candidatures.mesCandidatures();
            egal(e, "candidatures", new java.util.TreeMap<>(t.candidaturesParStatut()), parStatut(mes, x -> x.statut()));
            egal(e, "à confirmer", t.candidaturesEnCours().stream().filter(x -> x.statut().equals("ACCEPTEE")).count(),
                    mes.stream().filter(x -> x.statut() == StatutCandidature.ACCEPTEE && !x.confirmee()).count());
            var liste = conventions.mesConventions();
            egal(e, "convention", t.convention() != null, !liste.isEmpty());
            egal(e, "stage confirmé et convention", mes.stream().filter(x -> x.confirmee()).count(), (long) liste.size());
            liste.forEach(c -> documents(e, c));
            assertNotNull(e.getCv(), e.getNomComplet() + " : pas de CV");
        }
        verdict();
    }

    @Test
    void entreprises() {
        for (Entreprise en : tous(Entreprise.class)) {
            if (en.getStatutCompte() != StatutCompteEntreprise.VALIDE) continue;
            connecter(en);
            var t = tableau.entreprise();
            egal(en, "offres", new java.util.TreeMap<>(t.offresParStatut()), parStatut(offres.mesOffres(), x -> x.statut()));
            egal(en, "candidatures", new java.util.TreeMap<>(t.candidaturesParStatut()), parStatut(candidatures.candidaturesRecues(), x -> x.statut()));
            var liste = conventions.mesConventions();
            egal(en, "conventions", new java.util.TreeMap<>(t.conventionsParStatut()), parStatut(liste, x -> x.statut()));
            egal(en, "évaluations à faire", t.evaluationsAFaire(), liste.stream().filter(c -> c.statut() == StatutConvention.SIGNEE
                    && c.dateFin().isBefore(java.time.LocalDate.now()) && !c.evaluee()).count());
            liste.forEach(c -> documents(en, c));
        }
        verdict();
    }

    @Test
    void enseignants() {
        String annee = em.createQuery("select a.libelle from AnneeUniversitaire a where a.cloturee = false", String.class).getSingleResult();
        for (Enseignant e : tous(Enseignant.class)) {
            connecter(e);
            var t = tableau.enseignant();
            var mes = suivi.mesEtudiants();
            egal(e, "étudiants encadrés cette année", t.etudiantsEncadres(), mes.stream().filter(c -> c.anneeUniversitaire().equals(annee)).count());
            egal(e, "rapports sans commentaire", t.rapportsSansCommentaire(), mes.stream().flatMap(c -> suivi.rapports(c.id()).stream())
                    .filter(r -> r.commentaires().stream().noneMatch(co -> co.auteur().equals(e.getNomComplet()))).count());
            var jurys = soutenances.planning(null);
            egal(e, "soutenances à venir", t.soutenancesAVenir(), jurys.stream().filter(s -> !s.dateHeure().isBefore(LocalDateTime.now())).count());
            mes.forEach(c -> documents(e, c));
        }
        verdict();
    }

    @Test
    void coordinateursPourChaqueAnnee() {
        for (Coordinateur co : tous(Coordinateur.class)) {
            connecter(co);
            for (AnneeUniversitaire a : em.createQuery("select a from AnneeUniversitaire a", AnneeUniversitaire.class).getResultList()) {
                String qui = a.getLibelle() + " ";
                var t = tableau.coordinateur(a.getId());
                long publiees = t.kpis().get("offres");
                egal(co, qui + "offres par secteur", publiees, t.repartitionSecteur().stream().mapToLong(x -> x.value()).sum());
                egal(co, qui + "offres par ville", publiees, t.repartitionVille().stream().mapToLong(x -> x.value()).sum());
                egal(co, qui + "candidatures par mois", t.kpis().get("candidatures"), t.candidaturesParMois().stream().mapToLong(x -> x.value()).sum());
                String code = co.getFiliere() == null ? null : co.getFiliere().getCode();
                egal(co, qui + "offres publiées", publiees, offres.suivi().stream().filter(x -> x.anneeUniversitaire().equals(a.getLibelle()))
                        .filter(x -> List.of("PUBLIEE", "CLOTUREE").contains(x.statut().name()))
                        .filter(x -> code == null || x.validations().stream().anyMatch(v -> v.filiere().equals(code) && v.statut().equals("VALIDEE"))).count());
                egal(co, qui + "observatoire", publiees, (long) observatoire.observatoire(a.getId(), null).offres());
                egal(co, qui + "étudiants", t.kpis().get("etudiants"), (long) comptes.lister(Role.ETUDIANT, a.getId()).size());
                var encadrement = suivi.encadrement(a.getId());
                egal(co, qui + "conventions signées et validées", t.conventionsParStatut().getOrDefault("SIGNEE", 0L) + t.conventionsParStatut().getOrDefault("VALIDEE", 0L),
                        (long) encadrement.size());
                egal(co, qui + "charge des encadrants", t.chargeEncadrants().stream().mapToLong(x -> x.charge()).sum(),
                        suivi.chargeEnseignants(a.getId()).stream().mapToLong(x -> x.etudiantsEncadres()).sum());
                if (!a.isCloturee()) {
                    egal(co, qui + "sans encadrant", t.aTraiter().get("sansEncadrant"), encadrement.stream().filter(x -> x.enseignant() == null).count());
                    egal(co, qui + "offres à valider", t.aTraiter().get("offres"), (long) offres.enAttente().size());
                }
                for (var s : soutenances.planning(a.getId())) {
                    if (s.pvDisponible() && soutenances.pdfPv(s.id(), false).getContenu().length < 1000) ecarts.add("PV illisible : " + s.id());
                }
            }
            conventions.mesConventions().forEach(c -> documents(co, c));
        }
        verdict();
    }

    private static String simple(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC).replace('\u2019', '\'').replaceAll("[\\s\u00A0\u202F]+", " ").trim();
    }

    private void contient(String document, byte[] pdf, Object... attendus) {
        String texte = simple(ma.ensa.backend.plagiat.ExtractionPdf.texte(pdf));
        for (Object a : attendus) {
            if (a != null && !texte.contains(simple(a.toString()))) ecarts.add(document + " : « " + a + " » absent du PDF");
        }
    }

    private static String note(double n) {
        return String.format(java.util.Locale.FRANCE, "%.2f", n);
    }

    private static String jour(java.time.LocalDate d) {
        return ma.ensa.backend.commun.PdfMiseEnPage.dateEnLettres(d);
    }

    /** Quatre entreprises ont deux tuteurs : chacun suit des stages, toujours dans sa propre entreprise (RG6, RG31). */
    @Test
    void plusieursTuteursSePartagentLesStages() {
        List<String> ecarts = new ArrayList<>();
        var suivis = new java.util.HashMap<Long, Integer>();
        for (var c : em.createQuery("select c from Convention c", ma.ensa.backend.convention.Convention.class).getResultList()) {
            if (c.getTuteur() == null) continue;
            suivis.merge(c.getTuteur().getId(), 1, Integer::sum);
            if (!c.getTuteur().getEntreprise().getId().equals(c.getCandidature().getOffre().getEntreprise().getId()))
                ecarts.add(c.getNumero() + " : le tuteur est d'une autre entreprise");
        }
        var parEntreprise = em.createQuery("select t from TuteurEntreprise t", ma.ensa.backend.utilisateur.TuteurEntreprise.class).getResultList().stream()
                .collect(java.util.stream.Collectors.groupingBy(x -> x.getEntreprise().getRaisonSociale()));
        var aDeux = parEntreprise.entrySet().stream().filter(x -> x.getValue().size() == 2).toList();
        aDeux.forEach(x -> x.getValue().stream().filter(y -> !suivis.containsKey(y.getId()))
                .forEach(y -> ecarts.add(x.getKey() + " : " + y.getNomComplet() + " ne suit aucun stage")));
        if (aDeux.size() != 4) ecarts.add("entreprises à deux tuteurs : " + aDeux.size());
        assertTrue(ecarts.isEmpty(), String.join("\n", ecarts));
    }

    /** Une convention « Signée » porte toujours la signature de l'étudiant, et cette signature est aussi dans son profil. */
    @Test
    void uneConventionSigneePorteLaSignatureDeLEtudiant() {
        int signees = 0;
        for (var c : em.createQuery("select c from Convention c order by c.id", ma.ensa.backend.convention.Convention.class).getResultList()) {
            Etudiant e = c.getCandidature().getEtudiant();
            Entreprise en = c.getCandidature().getOffre().getEntreprise();
            String nom = e.getNomComplet() + " " + c.getNumero();
            if (en.getResponsable().matches(".*(Responsable|Attente).*")) ecarts.add(en.getRaisonSociale() + " : le responsable n'a pas de vrai nom");
            if (c.getStatut() != StatutConvention.SIGNEE) {
                if (e.getSignature() != null) ecarts.add(nom + " : signature dans le profil avant d'avoir signé");
                continue;
            }
            signees++;
            if (e.getSignature() == null) ecarts.add(nom + " : pas de signature dans le profil de l'étudiant");
            if (c.getPdf() == null || c.getVersionSignee() == null) {
                ecarts.add(nom + " : convention signée sans document");
                continue;
            }
            Coordinateur general = tous(Coordinateur.class).stream().filter(k -> k.getFiliere() == null).findFirst().orElseThrow();
            long attendu = 1 + (en.getSignature() != null && en.getCachet() != null ? 1 : 0) + (c.getValidateur().getSignature() != null ? 1 : 0)
                    + (general.getSignature() != null && general.getCachet() != null ? 1 : 0);
            String texte = simple(ma.ensa.backend.plagiat.ExtractionPdf.texte(c.getVersionSignee().getContenu()));
            long lu = texte.split("Signé en ligne le", -1).length - 1;
            if (lu != attendu) ecarts.add(nom + " : " + lu + " signature(s) au lieu de " + attendu);
            if (!c.getVersionSignee().getDateDepot().toLocalDate().isBefore(c.getDateDebut())) ecarts.add(nom + " : signée après le début du stage");
        }
        int pvs = 0;
        for (var pv : em.createQuery("select p from ProcesVerbal p where p.valide = true", ma.ensa.backend.soutenance.ProcesVerbal.class).getResultList()) {
            pvs++;
            Coordinateur general = tous(Coordinateur.class).stream().filter(k -> k.getFiliere() == null).findFirst().orElseThrow();
            Coordinateur filiere = pv.getSoutenance().getConvention().getValidateur();
            long attendu = 3 + (filiere.getSignature() != null ? 1 : 0) + (general.getSignature() != null && general.getCachet() != null ? 1 : 0);
            long lu = simple(ma.ensa.backend.plagiat.ExtractionPdf.texte(pv.getPdf().getContenu())).split("Signé en ligne le", -1).length - 1;
            if (lu != attendu) ecarts.add("PV de " + pv.getSoutenance().getConvention().getNumero() + " : " + lu + " signature(s) au lieu de " + attendu);
        }
        assertTrue(pvs >= 10, "procès-verbaux vérifiés : " + pvs);
        assertTrue(signees > 15, "conventions signées vérifiées : " + signees);
        verdict();
    }

    /** Un même stage vu par l'étudiant, l'entreprise, l'encadrant et les coordinateurs, puis dans ses trois PDF. */
    @Test
    void unMemeStageEstIdentiqueDansTousLesComptesEtDansLesPdf() {
        Coordinateur general = tous(Coordinateur.class).stream().filter(c -> c.getFiliere() == null).findFirst().orElseThrow();
        for (var c : em.createQuery("select c from Convention c order by c.id", ma.ensa.backend.convention.Convention.class).getResultList()) {
            var cand = c.getCandidature();
            Etudiant e = cand.getEtudiant();
            Entreprise en = cand.getOffre().getEntreprise();
            Enseignant encadrant = em.createQuery("select a.enseignant from Affectation a where a.convention = :c", Enseignant.class)
                    .setParameter("c", c).getResultStream().findFirst().orElse(null);
            Coordinateur filiere = em.createQuery("select k from Coordinateur k where k.filiere = :f order by k.id", Coordinateur.class)
                    .setParameter("f", e.getFiliere()).setMaxResults(1).getSingleResult();
            String nom = e.getNomComplet() + " " + c.getNumero();

            connecter(e);
            ConventionResponse vue = conventions.detail(c.getId());
            var candidature = candidatures.mesCandidatures().stream().filter(x -> x.id().equals(cand.getId())).findFirst().orElseThrow();
            for (Utilisateur u : java.util.Arrays.asList(en, encadrant, filiere, general)) {
                if (u == null) continue;
                connecter(u);
                if (!vue.equals(conventions.detail(c.getId()))) ecarts.add(nom + " : convention différente pour " + u.getNomComplet());
            }
            connecter(en);
            var recue = candidatures.candidaturesRecues().stream().filter(x -> x.id().equals(cand.getId())).findFirst().orElseThrow();
            if (!candidature.equals(recue)) ecarts.add(nom + " : candidature différente chez l'entreprise");

            if (c.getPdf() != null) {
                String gratification = c.getGratificationMensuelle() == null ? "Aucune gratification n'est prévue"
                        : java.text.NumberFormat.getNumberInstance(java.util.Locale.FRANCE).format(c.getGratificationMensuelle()) + " MAD par mois";
                for (boolean vierge : new boolean[] {false, true}) {
                    contient("Convention de " + nom + (vierge ? " (à signer)" : ""), conventions.pdf(c.getId(), vierge).getContenu(), c.getNumero(), e.getNomComplet(),
                            e.getNumeroEtudiant(), e.getLibelleAnnee(), e.getFiliere().getNom(), en.getRaisonSociale(), vue.sujet(), c.getTuteur().getNomComplet(), vue.encadrant(),
                            jour(c.getDateDebut()), jour(c.getDateFin()), jour(c.getDateValidation()), gratification, c.getAnneeUniversitaire().getLibelle(),
                            cand.getOffre().getLieu(), filiere.getNomComplet(), general.getNomComplet());
                }
            }
            var evaluation = em.createQuery("select v from EvaluationTuteur v where v.convention = :c", ma.ensa.backend.suivi.EvaluationTuteur.class)
                    .setParameter("c", c).getResultStream().findFirst().orElse(null);
            connecter(filiere);
            var s = soutenances.planning(null).stream().filter(x -> x.conventionId().equals(c.getId())).findFirst().orElse(null);
            if (s != null && s.pvValide()) {
                double jury = s.jury().stream().mapToDouble(m -> m.note()).average().orElseThrow();
                double finale = Math.round((0.6 * Math.round(jury * 100) / 100.0 + 0.4 * evaluation.calculerMoyenne()) * 100) / 100.0;
                if (Math.abs(finale - vue.noteFinale()) > 0.011) ecarts.add(nom + " : note finale " + vue.noteFinale() + " au lieu de " + finale);
                contient("PV de " + nom, soutenances.pdfPv(s.id(), false).getContenu(), c.getNumero(), e.getNomComplet(), vue.sujet(), s.salle(),
                        jour(s.dateHeure().toLocalDate()), note(s.moyenneJury()), note(evaluation.calculerMoyenne()), note(vue.noteFinale()),
                        vue.admis() ? "ADMIS(E)" : "AJOURNÉ(E)", s.jury().get(0).enseignant(), s.jury().get(1).enseignant(), s.jury().get(2).enseignant());
                connecter(e);
                var pourEtudiant = soutenances.planning(null).getFirst();
                if (!pourEtudiant.noteFinale().equals(s.noteFinale()) || !pourEtudiant.dateHeure().equals(s.dateHeure())) ecarts.add(nom + " : soutenance différente pour l'étudiant");
            }
            if (evaluation != null) {
                connecter(e);
                contient("Fiche d'évaluation de " + nom, fiches.pdf(c.getId(), false).getContenu(), c.getNumero(), e.getNomComplet(), en.getRaisonSociale(), vue.sujet(),
                        jour(c.getDateDebut()), jour(c.getDateFin()), vue.encadrant(), e.getLibelleAnnee(), note(evaluation.calculerMoyenne()), evaluation.getAppreciation());
            }
            if (vue.attestation() != null) {
                connecter(e);
                contient("Attestation de " + nom, attestations.pdf(c.getId(), false).getContenu(), vue.attestation(), c.getNumero(), e.getNomComplet(), en.getRaisonSociale(),
                        vue.sujet(), jour(c.getDateDebut()), jour(c.getDateFin()), vue.encadrant(), e.getLibelleAnnee());
            }
        }
        verdict();
    }

    @Test
    void lesDatesDUnStageSeSuivent() {
        String[][] controles = {
                {"candidature après son acceptation", "select c.etudiant.nom from Candidature c where c.dateAcceptation < c.dateCandidature"},
                {"confirmation avant l'acceptation", "select c.etudiant.nom from Candidature c where c.dateConfirmation < c.dateAcceptation"},
                {"candidature avant la création de l'offre", "select c.offre.titre from Candidature c where c.dateCandidature < c.offre.dateCreation"},
                {"encadrant affecté après le début du stage", "select a.convention.numero from Affectation a where a.dateAffectation > a.convention.dateDebut"},
                {"convention validée après le début du stage", "select c.numero from Convention c where c.dateValidation > c.dateDebut"},
                {"rapport avant le début du stage", "select r.convention.numero from RapportAvancement r where cast(r.dateDepot as LocalDate) < r.convention.dateDebut"},
                {"soutenance avant la fin du stage", "select s.convention.numero from Soutenance s where cast(s.dateHeure as LocalDate) < s.convention.dateFin"},
                {"candidature après la date limite", "select c.etudiant.nom from Candidature c where cast(c.dateCandidature as LocalDate) > c.offre.dateLimite"},
                {"candidature dans le futur", "select c.etudiant.nom from Candidature c where c.dateCandidature > local datetime"},
                {"convention validée avant la confirmation", "select c.numero from Convention c where c.dateValidation < cast(c.candidature.dateConfirmation as LocalDate)"},
                {"numéro d'une autre année que la validation", "select c.numero from Convention c where c.numero is not null and substring(c.numero, 6, 4) <> cast(year(c.dateValidation) as String)"},
                {"évaluation avant la fin du stage", "select v.convention.numero from EvaluationTuteur v where v.dateEvaluation < v.convention.dateFin"},
                {"attestation avant la fin du stage", "select a.numero from Attestation a where cast(a.dateEmission as LocalDate) < a.convention.dateFin"},
                {"rapport final après la soutenance", "select r.convention.numero from RapportFinal r, Soutenance s where s.convention = r.convention and r.dateDepot > s.dateHeure"},
                {"soutenance sans rapport final", "select s.convention.numero from Soutenance s where not exists (select 1 from RapportFinal r where r.convention = s.convention)"},
                {"soutenance d'un stage qui n'est pas un PFE", "select s.convention.numero from Soutenance s where s.convention.candidature.offre.type <> ma.ensa.backend.offre.TypeOffre.PFE"},
                {"stage terminé sans rapport d'avancement", "select c.numero from Convention c where c.statut = ma.ensa.backend.convention.StatutConvention.SIGNEE and c.dateFin < local date and not exists (select 1 from RapportAvancement r where r.convention = c)"},
                {"stage commencé sans convention signée", "select c.candidature.etudiant.nom from Convention c where c.statut not in (ma.ensa.backend.convention.StatutConvention.SIGNEE, ma.ensa.backend.convention.StatutConvention.ANNULEE) and c.dateDebut < local date"},
                {"plus de stagiaires que de places", "select o.titre from Offre o where (select count(c) from Candidature c where c.offre = o and c.dateConfirmation is not null) > o.nombrePlaces"},
                {"offre ouverte après sa date limite", "select o.titre from Offre o where o.statut = ma.ensa.backend.offre.StatutOffre.PUBLIEE and o.dateLimite < local date"},
                {"entretien avant la candidature", "select e.candidature.etudiant.nom from Entretien e where e.dateHeure < e.candidature.dateCandidature"},
                {"entretien à venir pour une candidature décidée", "select e.candidature.etudiant.nom from Entretien e where e.dateHeure > local datetime and e.candidature.statut <> ma.ensa.backend.candidature.StatutCandidature.ENTRETIEN"},
                {"refus sans motif", "select c.etudiant.nom from Candidature c where c.statut = ma.ensa.backend.candidature.StatutCandidature.REFUSEE and c.motifRefus is null"},
                {"étudiant d'une filière que l'offre n'accepte pas", "select c.etudiant.nom from Candidature c where c.etudiant.filiere not member of c.offre.filieres"},
                {"offre sans validation de filière", "select o.titre from Offre o where o.statut <> ma.ensa.backend.offre.StatutOffre.BROUILLON and o.validations is empty"}};
        for (String[] c : controles) {
            List<String> faux = em.createQuery(c[1], String.class).getResultList();
            if (!faux.isEmpty()) ecarts.add(c[0] + " : " + faux);
        }
        verdict();
    }
}
