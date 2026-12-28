package ma.ensa.backend.assistant;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.CredentialResolutionException;
import com.anthropic.errors.NoCredentialsException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.PaymentRequiredException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;

import ma.ensa.backend.assistant.dto.Echange;

/**
 * Ajout hors cahier des charges (assistant Nis) : appel du modèle Claude par le SDK Java officiel d'Anthropic.
 * - Utilisé seulement avec ASSISTANT_FOURNISSEUR=claude (service payant) ; par défaut, c'est Groq.
 * - La clé n'est jamais dans le code : le SDK la lit dans la variable d'environnement ANTHROPIC_API_KEY
 *   (variables d'environnement de Vercel en ligne), ou dans une connexion « ant auth login » en local.
 * - Modèle réglable par la variable ASSISTANT_MODELE (par défaut claude-opus-5-6).
 * - Effort « low » : réponses courtes de discussion, rapides et peu coûteuses.
 * - Sans clé, l'application démarre normalement et Nis répond qu'il n'est pas configuré.
 */
@Component
@ConditionalOnProperty(name = "stageensa.assistant.fournisseur", havingValue = "claude")
public class ClaudeModeleLangage implements ModeleLangage {

    private static final Logger log = LoggerFactory.getLogger(ClaudeModeleLangage.class);

    /** Réponses volontairement courtes (2 à 5 phrases) : 4 096 jetons laissent une large marge. */
    static final long JETONS_MAX = 4096;
    private static final Duration PAUSE_APRES_REFUS = Duration.ofMinutes(5);

    private final String modele;
    private volatile AnthropicClient client;
    /** Après un refus d'accès (clé invalide, crédit épuisé), on n'insiste pas avant cette heure. */
    private volatile Instant refuseJusqua = Instant.MIN;

    public ClaudeModeleLangage(@Value("${stageensa.assistant.modele:}") String modele) {
        this.modele = modele.isBlank() ? "claude-opus-5-6" : modele.strip();
    }

    @Override
    public String service() {
        return "Claude (Anthropic)";
    }

    @Override
    public boolean disponible() {
        return Instant.now().isAfter(refuseJusqua) && identifiantsPresents();
    }

    @Override
    public String repondre(String consignes, List<Echange> historique, String message) {
        if (!disponible()) throw new AssistantIndisponibleException(PAS_CONFIGURE);
        MessageCreateParams.Builder requete = MessageCreateParams.builder()
                .model(modele)
                .maxTokens(JETONS_MAX)
                .system(consignes)
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).build());
        if (!modele.startsWith("claude-haiku")) {
            // Si un filtre de sécurité refuse la question, l'API réessaie sur un autre modèle (Haiku n'a pas cette option)
            requete.fallbacksDefault().addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01);
        }
        for (Echange e : historique) {
            requete.addUserMessage(e.question());
            requete.addAssistantMessage(e.reponse());
        }
        requete.addUserMessage(message);
        try {
            BetaMessage reponse = client().beta().messages().create(requete.build());
            if (reponse.stopReason().filter(BetaStopReason.REFUSAL::equals).isPresent()) {
                return "Je ne peux pas répondre à cette question. Je peux aider sur les stages et sur l'utilisation de NIStage.";
            }
            String texte = reponse.content().stream()
                    .flatMap(bloc -> bloc.text().stream())
                    .map(BetaTextBlock::text)
                    .collect(Collectors.joining("\n"))
                    .trim();
            if (texte.isEmpty()) throw new AssistantIndisponibleException(ERREUR);
            return texte;
        } catch (NoCredentialsException | CredentialResolutionException | UnauthorizedException
                | PermissionDeniedException | PaymentRequiredException e) {
            log.warn("Assistant Nis : accès refusé par l'API Claude ({})", e.getClass().getSimpleName());
            refuseJusqua = Instant.now().plus(PAUSE_APRES_REFUS);
            client = null; // la clé a pu être changée entre-temps
            throw new AssistantIndisponibleException(PAS_CONFIGURE);
        } catch (RateLimitException | OverloadedException e) {
            log.warn("Assistant Nis : API Claude saturée ({})", e.getClass().getSimpleName());
            throw new AssistantIndisponibleException("Je reçois beaucoup de questions en ce moment. Merci de réessayer dans une minute.");
        } catch (AnthropicServiceException e) {
            log.warn("Assistant Nis : erreur de l'API Claude (HTTP {}, {})", e.statusCode(), e.getClass().getSimpleName());
            throw new AssistantIndisponibleException(ERREUR);
        } catch (AnthropicException e) {
            log.warn("Assistant Nis : API Claude injoignable ({})", e.getClass().getSimpleName());
            throw new AssistantIndisponibleException(ERREUR);
        }
    }

    static final String PAS_CONFIGURE = "Claude n'est pas configuré";
    static final String ERREUR = "Je ne peux pas répondre pour l'instant. Merci de réessayer un peu plus tard.";

    private synchronized AnthropicClient client() {
        if (client == null) {
            client = AnthropicOkHttpClient.builder().fromEnv()
                    .timeout(Duration.ofSeconds(45))
                    .maxRetries(1)
                    .build();
        }
        return client;
    }

    /** Une clé (Vercel, poste local) ou une connexion « ant auth login » est-elle présente ? (sans appel réseau) */
    private static boolean identifiantsPresents() {
        for (String v : List.of("ANTHROPIC_API_KEY", "ANTHROPIC_AUTH_TOKEN", "ANTHROPIC_PROFILE")) {
            String valeur = System.getenv(v);
            if (valeur != null && !valeur.isBlank()) return true;
        }
        // Dossier de « ant auth login » : ANTHROPIC_CONFIG_DIR, sinon %APPDATA%\\Anthropic (Windows) ou ~/.config/anthropic
        String choisi = System.getenv("ANTHROPIC_CONFIG_DIR");
        if (choisi != null && !choisi.isBlank()) return Files.isDirectory(Path.of(choisi, "credentials"));
        String appData = System.getenv("APPDATA");
        if (appData != null && Files.isDirectory(Path.of(appData, "Anthropic", "credentials"))) return true;
        String maison = System.getProperty("user.home");
        return maison != null && Files.isDirectory(Path.of(maison, ".config", "anthropic", "credentials"));
    }
}
