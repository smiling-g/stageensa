package ma.ensa.backend.observatoire;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.observatoire.ObservatoireResponse.Demande;
import ma.ensa.backend.observatoire.ObservatoireResponse.Ecart;
import ma.ensa.backend.observatoire.ObservatoireResponse.Option;
import ma.ensa.backend.observatoire.ObservatoireResponse.Recruteur;
import ma.ensa.backend.observatoire.ObservatoireResponse.Tendance;
import ma.ensa.backend.referentiel.AnneeUniversitaire;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.referentiel.FiliereRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.utilisateur.Coordinateur;

/**
 * Ajout hors cahier des charges : observatoire des compétences.
 * Compare ce que demandent les offres (validées ou en attente) à ce que déclarent les étudiants,
 * par année universitaire et par filière, pour aider l'école à adapter ses enseignements.
 */
@Service
public class ObservatoireService {

    static final int DEMANDEES_MAX = 12;
    static final int MANQUANTES_MAX = 8;
    static final int TENDANCES_MAX = 8;
    static final int ENTREPRISES_MAX = 8;
    /** Nombre minimal d'offres (avec compétences) l'année précédente pour parler d'évolution. */
    static final int TENDANCE_OFFRES_MIN = 3;

    // Offres prises en compte : publiées, clôturées comprises (même total que le tableau de bord)
    private static final String OFFRES = " o.anneeUniversitaire.id = :a"
            + " and o.statut in (ma.ensa.backend.offre.StatutOffre.PUBLIEE,"
            + " ma.ensa.backend.offre.StatutOffre.CLOTUREE)"
            + " and (:f = -1 or exists (select 1 from ValidationFiliere vf where vf.offre = o and vf.filiere.id = :f"
            + " and vf.statut = ma.ensa.backend.offre.StatutValidationFiliere.VALIDEE))";
    private static final String ETUDIANTS = " e.anneeUniversitaire.id = :a and (:f = -1 or e.filiere.id = :f)";

    @PersistenceContext
    private EntityManager em;

    private final UtilisateurCourant utilisateurCourant;
    private final AnneeUniversitaireRepository anneeRepository;
    private final FiliereRepository filiereRepository;

    public ObservatoireService(UtilisateurCourant utilisateurCourant, AnneeUniversitaireRepository anneeRepository,
            FiliereRepository filiereRepository) {
        this.utilisateurCourant = utilisateurCourant;
        this.anneeRepository = anneeRepository;
        this.filiereRepository = filiereRepository;
    }

    @Transactional(readOnly = true)
    public ObservatoireResponse observatoire(Long anneeId, Long filiereId) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        List<AnneeUniversitaire> annees = anneeRepository.findAll().stream()
                .sorted(Comparator.comparing(AnneeUniversitaire::getDateDebut)).toList();
        AnneeUniversitaire annee = anneeId != null
                ? annees.stream().filter(x -> x.getId().equals(anneeId)).findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("Année " + anneeId + " introuvable"))
                : anneeRepository.enCours().orElse(annees.isEmpty() ? null : annees.getLast());
        if (annee == null) throw new ResourceNotFoundException("Aucune année universitaire");
        AnneeUniversitaire precedente = null;
        for (AnneeUniversitaire x : annees) if (x.getDateDebut().isBefore(annee.getDateDebut())) precedente = x;

        // RG6 : un coordinateur de filière ne voit que sa filière ; le coordinateur général choisit (ou toutes)
        Filiere filiere = coord.getFiliere() != null ? coord.getFiliere()
                : filiereId == null ? null : filiereRepository.findById(filiereId)
                        .orElseThrow(() -> new ResourceNotFoundException("Filière " + filiereId + " introuvable"));
        long f = filiere == null ? -1L : filiere.getId();

        Map<String, Object> p = Map.of("a", annee.getId(), "f", f);
        int nbOffres = compter("select count(o) from Offre o where" + OFFRES, p);
        int nbEtudiants = compter("select count(e) from Etudiant e where" + ETUDIANTS, p);
        int nbAvecCompetences = compter("select count(distinct e.id) from Etudiant e join e.competences c where" + ETUDIANTS, p);
        Map<String, Integer> demande = parCompetence("select c.nom, count(distinct o.id) from Offre o join o.competences c where"
                + OFFRES + " group by c.nom", p);
        Map<String, Integer> maitrise = parCompetence("select c.nom, count(distinct e.id) from Etudiant e join e.competences c where"
                + ETUDIANTS + " group by c.nom", p);

        // 1. Compétences les plus demandées
        List<Demande> demandees = demande.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(DEMANDEES_MAX).map(e -> new Demande(e.getKey(), e.getValue(), part(e.getValue(), nbOffres))).toList();

        // 2. Compétences qui manquent : part des offres qui la demandent - part des étudiants qui la déclarent
        // (on compare aux étudiants qui ont rempli leurs compétences, pour ne pas compter les profils vides comme des lacunes)
        List<Ecart> manquantes = new ArrayList<>();
        for (var e : demande.entrySet()) {
            int po = part(e.getValue(), nbOffres);
            int pe = part(maitrise.getOrDefault(e.getKey(), 0), nbAvecCompetences);
            if (po - pe > 0) manquantes.add(new Ecart(e.getKey(), po, pe, po - pe));
        }
        manquantes.sort(Comparator.comparingInt(Ecart::ecart).reversed().thenComparing(Ecart::competence));

        // 3. Évolution par rapport à l'année précédente
        List<Tendance> tendances = new ArrayList<>();
        if (precedente != null) {
            Map<String, Object> pp = Map.of("a", precedente.getId(), "f", f);
            int offresAvant = compter("select count(o) from Offre o where" + OFFRES, pp);
            // Il faut assez d'offres qui précisent leurs compétences l'an dernier, sinon tout paraîtrait « en hausse »
            int avecCompetencesAvant = compter("select count(distinct o.id) from Offre o join o.competences c where" + OFFRES, pp);
            Map<String, Integer> demandeAvant = parCompetence("select c.nom, count(distinct o.id) from Offre o join o.competences c where"
                    + OFFRES + " group by c.nom", pp);
            if (avecCompetencesAvant >= TENDANCE_OFFRES_MIN && nbOffres > 0) {
                Map<String, Tendance> toutes = new LinkedHashMap<>();
                for (String c : union(demande, demandeAvant)) {
                    int avant = part(demandeAvant.getOrDefault(c, 0), offresAvant);
                    int maintenant = part(demande.getOrDefault(c, 0), nbOffres);
                    if (avant != maintenant) toutes.put(c, new Tendance(c, avant, maintenant, maintenant - avant));
                }
                tendances.addAll(toutes.values());
                tendances.sort(Comparator.comparingInt((Tendance t) -> Math.abs(t.evolution())).reversed()
                        .thenComparing(Tendance::competence));
            }
        }

        // 4. Entreprises qui recrutent le plus
        Map<Long, Recruteur> recruteurs = new HashMap<>();
        for (Object[] r : em.createQuery("""
                select en.id, en.raisonSociale, en.secteur, count(distinct c.id) from Convention c join c.candidature ca
                join ca.offre o join o.entreprise en
                where c.anneeUniversitaire.id = :a and (:f = -1 or ca.etudiant.filiere.id = :f)
                and c.statut in (ma.ensa.backend.convention.StatutConvention.VALIDEE, ma.ensa.backend.convention.StatutConvention.SIGNEE)
                group by en.id, en.raisonSociale, en.secteur""", Object[].class).setParameter("a", annee.getId())
                .setParameter("f", f).getResultList()) {
            recruteurs.put((Long) r[0], new Recruteur((String) r[1], (String) r[2], ((Number) r[3]).intValue(), 0, 0));
        }
        Map<Long, Integer> offresParEntreprise = parId("select o.entreprise.id, count(o) from Offre o where" + OFFRES
                + " group by o.entreprise.id", p);
        Map<Long, Integer> candidaturesParEntreprise = parId("""
                select o.entreprise.id, count(ca) from Candidature ca join ca.offre o
                where o.anneeUniversitaire.id = :a and (:f = -1 or ca.etudiant.filiere.id = :f) group by o.entreprise.id""", p);
        List<Recruteur> entreprises = recruteurs.entrySet().stream()
                .map(e -> new Recruteur(e.getValue().entreprise(), e.getValue().secteur(), e.getValue().stagiaires(),
                        offresParEntreprise.getOrDefault(e.getKey(), 0), candidaturesParEntreprise.getOrDefault(e.getKey(), 0)))
                .sorted(Comparator.comparingInt(Recruteur::stagiaires).reversed().thenComparing(Comparator.comparingInt(Recruteur::offres).reversed())
                        .thenComparing(Recruteur::entreprise))
                .limit(ENTREPRISES_MAX).toList();

        List<Option> filieres = coord.getFiliere() != null ? List.of()
                : filiereRepository.findAll().stream().sorted(Comparator.comparing(Filiere::getNom))
                        .map(x -> new Option(x.getId(), x.getNom())).toList();
        return new ObservatoireResponse(annee.getId(), annee.getLibelle(), precedente == null ? null : precedente.getLibelle(),
                filiere == null ? null : filiere.getId(), filiere == null ? "Toutes les filières" : filiere.getNom(),
                coord.getFiliere() != null, nbOffres, nbEtudiants, nbAvecCompetences, demandees,
                manquantes.subList(0, Math.min(MANQUANTES_MAX, manquantes.size())),
                tendances.subList(0, Math.min(TENDANCES_MAX, tendances.size())), entreprises, filieres);
    }

    static int part(int n, int total) {
        return total == 0 ? 0 : (int) Math.round(n * 100.0 / total);
    }

    private static List<String> union(Map<String, Integer> a, Map<String, Integer> b) {
        List<String> l = new ArrayList<>(a.keySet());
        for (String k : b.keySet()) if (!a.containsKey(k)) l.add(k);
        return l;
    }

    private int compter(String jpql, Map<String, Object> p) {
        var q = em.createQuery(jpql, Long.class);
        p.forEach(q::setParameter);
        return q.getSingleResult().intValue();
    }

    private Map<String, Integer> parCompetence(String jpql, Map<String, Object> p) {
        var q = em.createQuery(jpql, Object[].class);
        p.forEach(q::setParameter);
        Map<String, Integer> m = new HashMap<>();
        for (Object[] r : q.getResultList()) m.put((String) r[0], ((Number) r[1]).intValue());
        return m;
    }

    private Map<Long, Integer> parId(String jpql, Map<String, Object> p) {
        var q = em.createQuery(jpql, Object[].class);
        p.forEach(q::setParameter);
        Map<Long, Integer> m = new HashMap<>();
        for (Object[] r : q.getResultList()) m.put((Long) r[0], ((Number) r[1]).intValue());
        return m;
    }
}
