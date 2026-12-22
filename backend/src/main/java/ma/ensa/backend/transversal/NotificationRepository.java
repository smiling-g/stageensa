package ma.ensa.backend.transversal;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByDestinataireIdOrderByDateCreationDesc(Long destinataireId);

    long countByDestinataireIdAndLueFalse(Long destinataireId);

    @org.springframework.transaction.annotation.Transactional
    void deleteByDestinataireId(Long destinataireId);
}
