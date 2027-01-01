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

    /** Types que l'étudiant peut voir (null : pas de restriction). */
    public static Specification<Offre> parmiTypes(java.util.Collection<TypeOffre> types) {
        return (r, q, cb) -> types == null ? null : r.get("type").in(types);
    }

    public static Specification<Offre> deDuree(Integer mois) {
        return (r, q, cb) -> mois == null ? null : cb.equal(r.get("dureeMois"), mois);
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

    // F2.3 : offres validées par le coordinateur de cette filière (une offre IID + GI validée pour GI seulement
    // n'apparaît pas pour IID)
    public static Specification<Offre> pourFiliere(Long filiereId) {
        return (r, q, cb) -> {
            if (filiereId == null) return null;
            var sq = q.subquery(Long.class);
            var v = sq.from(ValidationFiliere.class);
            sq.select(v.get("id")).where(cb.equal(v.get("offre"), r), cb.equal(v.get("filiere").get("id"), filiereId),
                    cb.equal(v.get("statut"), StatutValidationFiliere.VALIDEE));
            return cb.exists(sq);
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
