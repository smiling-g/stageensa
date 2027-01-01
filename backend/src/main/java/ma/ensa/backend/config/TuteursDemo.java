package ma.ensa.backend.config;

import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

import ma.ensa.backend.offre.Offre;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.TuteurEntreprise;

/** Données de démonstration : quelques entreprises ont deux tuteurs, chacun suit les stages de son métier (RG31). */
final class TuteursDemo {

    /** Un deuxième tuteur et les stages qu'il suit (mots du titre de l'offre). */
    private record Second(String prenom, String nom, String fonction, List<String> stages) {
    }

    private static final Map<String, Second> SECONDS = Map.of(
            "OCP Demo", new Second("Leila", "Chaoui", "Ingénieure de production", List.of("Tableau de bord de production")),
            "Atlas Digital", new Second("Hicham", "Rahmouni", "Ingénieur données", List.of("données temps réel")),
            "Maghreb Data Solutions", new Second("Ines", "Berrahou", "Ingénieure machine learning", List.of("Machine Learning", "Nettoyage")),
            "TelcoNet Maroc", new Second("Mounir", "Belkadi", "Ingénieur sécurité", List.of("Sécurité", "Administration")));

    private TuteursDemo() {
    }

    /** Ajoute le deuxième tuteur de cette entreprise, si elle en a un. Le premier existe déjà. */
    static void ajouterSecond(EntityManager em, AdressesDemo adresses, Entreprise e, String domaine) {
        Second s = SECONDS.get(e.getRaisonSociale());
        if (s == null) return;
        TuteurEntreprise t = new TuteurEntreprise();
        t.setPrenom(s.prenom());
        t.setNom(s.nom());
        t.setEmail(adresses.de(s.prenom().toLowerCase() + "." + s.nom().toLowerCase() + "@" + domaine));
        t.setFonction(s.fonction());
        t.setEntreprise(e);
        em.persist(t);
    }

    /** Le tuteur qui suit les stages de cette offre : le deuxième pour son métier, sinon le premier. */
    static TuteurEntreprise pour(EntityManager em, Offre o) {
        List<TuteurEntreprise> tuteurs = em.createQuery("select t from TuteurEntreprise t where t.entreprise = :e order by t.id", TuteurEntreprise.class)
                .setParameter("e", o.getEntreprise()).getResultList();
        Second s = SECONDS.get(o.getEntreprise().getRaisonSociale());
        if (s != null && s.stages().stream().anyMatch(o.getTitre()::contains)) {
            return tuteurs.stream().filter(t -> t.getNom().equals(s.nom())).findFirst().orElse(tuteurs.get(0));
        }
        return tuteurs.get(0);
    }
}
