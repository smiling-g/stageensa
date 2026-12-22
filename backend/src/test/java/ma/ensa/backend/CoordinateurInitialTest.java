package ma.ensa.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Base H2 vide (sans le profil local) : le premier coordinateur vient des variables d'environnement. RG1, RG2. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:coordinateur;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "stageensa.coordinateur.email=Premier.Coordinateur@ensa.ma",
        "stageensa.coordinateur.mot-de-passe=MotDePasseTest1"})
class CoordinateurInitialTest {

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @Transactional
    void creeLePremierCoordinateurAvecUnMotDePasseHache() {
        var coordinateurs = utilisateurRepository.findByRole(Role.COORDINATEUR);
        assertEquals(1, coordinateurs.size());
        Coordinateur c = (Coordinateur) coordinateurs.get(0);
        assertEquals("premier.coordinateur@ensa.ma", c.getEmail());
        assertNull(c.getFiliere(), "coordinateur général : toutes les filières");
        assertNotEquals("MotDePasseTest1", c.getMotDePasse(), "RG1 : jamais en clair");
        assertTrue(passwordEncoder.matches("MotDePasseTest1", c.getMotDePasse()), "RG1 : haché avec BCrypt");
    }
}
