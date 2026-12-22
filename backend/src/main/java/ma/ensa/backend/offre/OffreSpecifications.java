package ma.ensa.backend.offre;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

/** F2.4 : filtres du catalogue (type, ville, entreprise, compétence, filière, mot-clé). */
public final class OffreSpecifications {

    private OffreSpecifications() {
    }

    // RG11 : seulement les offres PUBLIEE dont la date limite n'est pas dépassée
    public static Specification<Offre> visibles() {
        return (r, q, cb) -> cb.and(
                cb.equal(r.get("statut"), StatutOffre.PUBLIEE),
                cb.greaterThanOrEqualTo(r.get("dateLimite"), LocalDate.now()));
    }

    public static Specification<Offre> deType(TypeOffre type) {
        return (r, q, cb) -> type == null ? null : cb.equal(r.get("type"), type);
    }

    public static Specification<Offre> aVille(String ville) {
        return (r, q, cb) -> ville == null || ville.isBlank() ? null
                : cb.like(cb.lower(r.get("lieu")), "%" + ville.trim().toLowerCase() + "%");
    }

    public static Specification<Offre> deEntreprise(Long entrepriseId) {
        return (r, q, cb) -> entrepriseId == null ? null : cb.equal(r.get("entreprise").get("id"), entrepriseId);
    }

    public static Specification<Offre> exigeCompetence(Long competenceId) {
        return (r, q, cb) -> {
            if (competenceId == null) return null;
            q.distinct(true);
            return cb.equal(r.join("competences").get("id"), competenceId);
        };
    }

    public static Specification<Offre> pourFiliere(Long filiereId) {
        return (r, q, cb) -> {
            if (filiereId == null) return null;
            q.distinct(true);
            return cb.equal(r.join("filieres").get("id"), filiereId);
        };
    }

    public static Specification<Offre> contient(String motCle) {
        return (r, q, cb) -> {
            if (motCle == null || motCle.isBlank()) return null;
            String m = "%" + motCle.trim().toLowerCase() + "%";
            // Mot-clé cherché dans le titre, la description et le nom de l'entreprise
            return cb.or(cb.like(cb.lower(r.get("titre")), m), cb.like(cb.lower(r.get("description")), m),
                    cb.like(cb.lower(r.get("entreprise").get("raisonSociale")), m));
        };
    }
}
