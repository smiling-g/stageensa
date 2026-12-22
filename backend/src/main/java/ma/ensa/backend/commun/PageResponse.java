package ma.ensa.backend.commun;

import java.util.List;

import org.springframework.data.domain.Page;

/** Réponse paginée stable pour le front (F2.4). */
public record PageResponse<T>(List<T> contenu, int page, int taille, long totalElements, int totalPages) {

    public static <T> PageResponse<T> de(Page<T> p) {
        return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}
