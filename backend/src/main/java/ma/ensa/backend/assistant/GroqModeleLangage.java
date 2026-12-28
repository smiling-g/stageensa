package ma.ensa.backend.assistant;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ma.ensa.backend.assistant.dto.Echange;

/**
 * Ajout hors cahier des charges (assistant Nis) : appel d'un modèle de langage ouvert hébergé par Groq (plan gratuit).
 * - Service choisi par défaut (ASSISTANT_FOURNISSEUR=groq) ; ClaudeModeleLangage est l'autre choix possible.
 * - La clé n'est jamais dans le code : variable d'environnement GROQ_API_KEY.
 * - Modèle réglable par ASSISTANT_MODELE (par défaut openai/gpt-oss-120b).
 * - En cas de problème (pas de clé, limite atteinte, panne), AssistantService répond sans IA.
 */
@Component
@ConditionalOnProperty(name = "stageensa.assistant.fournisseur", havingValue = "groq", matchIfMissing = true)
public class GroqModeleLangage implements ModeleLangage {

    private static final Logger log = LoggerFactory.getLogger(GroqModeleLangage.class);
    static final String MODELE_PAR_DEFAUT = "openai/gpt-oss-120b";
    /** Le plan gratuit limite les jetons par minute : une réponse courte suffit. */
    static final int JETONS_MAX = 1500;
    private static final Duration PAUSE_APRES_REFUS = Duration.ofMinutes(5);

    private final String cle;
    private final String modele;
    private final RestClient client;
    /** Après une clé refusée, on n'insiste pas avant cette heure. */
    private volatile Instant refuseJusqua = Instant.MIN;

    public GroqModeleLangage(@Value("${stageensa.assistant.groq.cle:}") String cle,
            @Value("${stageensa.assistant.modele:}") String modele,
            @Value("${stageensa.assistant.groq.url:https://api.groq.com/openai/v1}") String url) {
        this.cle = cle.strip();
        this.modele = modele.isBlank() ? MODELE_PAR_DEFAUT : modele.strip();
        var connexion = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        connexion.setReadTimeout(Duration.ofSeconds(30));
        // La requête est préparée en entier avant l'envoi, pour annoncer sa longueur (Content-Length)
        this.client = RestClient.builder().baseUrl(url).requestFactory(new BufferingClientHttpRequestFactory(connexion)).build();
    }

    @Override
    public boolean disponible() {
        return !cle.isEmpty() && Instant.now().isAfter(refuseJusqua);
    }

    @Override
    public String service() {
        return "Groq";
    }

    @Override
    public String repondre(String consignes, List<Echange> historique, String message) {
        if (!disponible()) throw new AssistantIndisponibleException("Groq n'est pas configuré");
        try {
            Map<String, Object> reponse = client.post().uri("/chat/completions")
                    .headers(h -> h.setBearerAuth(cle))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requete(consignes, historique, message))
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {
                    });
            String texte = texte(reponse);
            if (texte.isEmpty()) throw new AssistantIndisponibleException("Réponse vide de Groq");
            return texte;
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            // Jamais le contenu de la question ni la clé dans le journal
            log.warn("Assistant Nis : Groq a répondu HTTP {}", code);
            if (code == 401 || code == 403) refuseJusqua = Instant.now().plus(PAUSE_APRES_REFUS);
            throw new AssistantIndisponibleException("Groq a répondu HTTP " + code);
        } catch (RestClientException e) {
            log.warn("Assistant Nis : Groq injoignable ({})", e.getClass().getSimpleName());
            throw new AssistantIndisponibleException("Groq injoignable");
        }
    }

    private Map<String, Object> requete(String consignes, List<Echange> historique, String message) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", consignes));
        for (Echange e : historique) {
            messages.add(Map.of("role", "user", "content", e.question()));
            messages.add(Map.of("role", "assistant", "content", e.reponse()));
        }
        messages.add(Map.of("role", "user", "content", message));
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("model", modele);
        r.put("messages", messages);
        r.put("max_completion_tokens", JETONS_MAX);
        r.put("temperature", 0.3); // peu de fantaisie : on veut des réponses fidèles aux règles
        if (modele.startsWith("openai/gpt-oss")) {
            r.put("reasoning_effort", "low");
            r.put("include_reasoning", false);
        }
        return r;
    }

    /** choices[0].message.content, sans le gras Markdown que le modèle ajoute parfois. */
    private static String texte(Map<String, Object> reponse) {
        if (reponse != null && reponse.get("choices") instanceof List<?> choix && !choix.isEmpty()
                && choix.get(0) instanceof Map<?, ?> premier && premier.get("message") instanceof Map<?, ?> m
                && m.get("content") instanceof String t) {
            return t.replace("**", "").strip();
        }
        return "";
    }
}
