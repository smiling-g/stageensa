package ma.ensa.backend.securite;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import ma.ensa.backend.utilisateur.Utilisateur;

/**
 * F1.4 : crée et vérifie les jetons JWT (signature HMAC-SHA256).
 * La clé vient de la variable d'environnement JWT_SECRET (jamais dans Git).
 * Sans elle (en local), une clé aléatoire est tirée au démarrage : les jetons ne survivent pas à un redémarrage.
 */
@Service
public class JwtService {

    private static final Logger LOG = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey cle;
    private final Duration duree;
    private final NimbusJwtEncoder encoder;

    public JwtService(@Value("${stageensa.jwt.secret:}") String secret,
            @Value("${stageensa.jwt.duree-heures:8}") long dureeHeures) {
        byte[] octets;
        if (secret == null || secret.isBlank()) {
            octets = new byte[32];
            new SecureRandom().nextBytes(octets);
            LOG.warn("JWT_SECRET absent : clé aléatoire (acceptable en local seulement)");
        } else {
            octets = secret.getBytes(StandardCharsets.UTF_8);
            if (octets.length < 32) {
                throw new IllegalStateException("JWT_SECRET doit contenir au moins 32 caractères");
            }
        }
        this.cle = new SecretKeySpec(octets, "HmacSHA256");
        this.duree = Duration.ofHours(dureeHeures);
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(cle));
    }

    /** Jeton signé : sujet = id de l'utilisateur, claim "role" = son rôle unique (RG2). */
    public String creer(Utilisateur u) {
        Instant maintenant = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("stageensa")
                .issuedAt(maintenant)
                .expiresAt(maintenant.plus(duree))
                .subject(String.valueOf(u.getId()))
                .claim("role", u.getRole().name())
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public JwtDecoder decoder() {
        return NimbusJwtDecoder.withSecretKey(cle).macAlgorithm(MacAlgorithm.HS256).build();
    }

    public long dureeSecondes() {
        return duree.toSeconds();
    }
}
