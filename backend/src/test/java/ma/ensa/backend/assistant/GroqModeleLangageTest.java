package ma.ensa.backend.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import ma.ensa.backend.assistant.dto.Echange;

/** Ajout hors cahier des charges : le client Groq, face à un faux serveur local (aucun appel réseau extérieur). */
class GroqModeleLangageTest {

    private HttpServer serveur;
    private int code = 200;
    private String corps = "{\"id\":\"x\",\"choices\":[{\"index\":0,\"finish_reason\":\"stop\",\"message\":{\"role\":\"assistant\",\"content\":\"Il t'en reste **3**, à bientôt.\"}}]}";
    private String recu;
    private String autorisation;
    private String longueur;

    @BeforeEach
    void demarrer() throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/v1/chat/completions", e -> {
            recu = new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            autorisation = e.getRequestHeaders().getFirst("Authorization");
            longueur = e.getRequestHeaders().getFirst("Content-Length");
            byte[] b = corps.getBytes(StandardCharsets.UTF_8);
            e.getResponseHeaders().add("Content-Type", "application/json");
            e.sendResponseHeaders(code, b.length);
            e.getResponseBody().write(b);
            e.close();
        });
        serveur.start();
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    private GroqModeleLangage groq(String cle) {
        return new GroqModeleLangage(cle, "", "http://127.0.0.1:" + serveur.getAddress().getPort() + "/v1");
    }

    @Test
    void laQuestionEstEnvoyeeEtLaReponseLue() {
        String r = groq("cle-de-test").repondre("CONSIGNES", List.of(new Echange("avant", "réponse d'avant")), "La question ?");
        assertEquals("Il t'en reste 3, à bientôt.", r, "le gras Markdown est retiré, les accents sont gardés");
        assertEquals("Bearer cle-de-test", autorisation);
        assertTrue(longueur != null, "la longueur de la requête est annoncée");
        assertTrue(recu.contains("\"model\":\"openai/gpt-oss-120b\""), recu);
        assertTrue(recu.contains("\"max_completion_tokens\":1500"));
        assertTrue(recu.contains("\"include_reasoning\":false"));
        assertTrue(recu.indexOf("CONSIGNES") < recu.indexOf("avant") && recu.indexOf("d'avant") < recu.indexOf("La question ?"));
        assertFalse(recu.contains("cle-de-test"), "la clé est seulement dans l'en-tête");
    }

    @Test
    void sansCleLeModeleEstIndisponible() {
        assertFalse(groq("").disponible());
        assertThrows(AssistantIndisponibleException.class, () -> groq(" ").repondre("c", List.of(), "q"));
        assertEquals(null, recu, "rien n'est envoyé");
    }

    @Test
    void laLimiteGratuiteAtteinteNeBloquePasLesQuestionsSuivantes() {
        code = 429;
        GroqModeleLangage g = groq("cle-de-test");
        assertThrows(AssistantIndisponibleException.class, () -> g.repondre("c", List.of(), "q"));
        assertTrue(g.disponible());
    }

    @Test
    void uneCleRefuseeMetLeModeleEnPause() {
        code = 401;
        GroqModeleLangage g = groq("mauvaise-cle");
        assertThrows(AssistantIndisponibleException.class, () -> g.repondre("c", List.of(), "q"));
        assertFalse(g.disponible());
    }

    @Test
    void uneReponseVideOuInattendueEstUneErreur() {
        corps = "{\"choices\":[]}";
        assertThrows(AssistantIndisponibleException.class, () -> groq("cle-de-test").repondre("c", List.of(), "q"));
    }
}
