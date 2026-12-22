package ma.ensa.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("local") // base H2 en mémoire : les tests ne touchent jamais Supabase
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
