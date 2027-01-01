package ma.ensa.backend.securite;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;

/**
 * F1.4 : authentification par jeton JWT (sans session) et contrôle d'accès selon les quatre rôles (RG2).
 * Le contrôle fin des données de chacun (RG6) reste dans les services, via UtilisateurCourant.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(); // RG1 : mots de passe hachés, jamais en clair
    }

    @Bean
    public JwtDecoder jwtDecoder(JwtService jwtService) {
        return jwtService.decoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter convertisseur = new JwtAuthenticationConverter();
        convertisseur.setJwtGrantedAuthoritiesConverter(
                jwt -> List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("role"))));

        http.csrf(c -> c.disable())
                .cors(c -> {})
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/auth/moi").authenticated()
                        .requestMatchers("/api/health", "/api/auth/**", "/error").permitAll()
                        // Vérification publique des documents officiels (QR code), sans compte
                        .requestMatchers("/api/public/verification/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/referentiel/**", "/api/statistiques-publiques").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/comptes/**", "/api/taches/**", "/api/journal/**", "/api/annees/**", "/api/exports/**", "/api/observatoire/**").hasRole("COORDINATEUR")
                        .requestMatchers(HttpMethod.PUT, "/api/parametres/**").hasRole("COORDINATEUR")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(convertisseur))
                        .authenticationEntryPoint((req, rep, ex) -> erreur(rep, 401, "Connexion requise ou jeton invalide")))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, rep, ex) -> erreur(rep, 401, "Connexion requise"))
                        .accessDeniedHandler((req, rep, ex) -> erreur(rep, 403, "Accès refusé pour votre rôle")));
        return http.build();
    }

    /** Le front (Vercel, ou Vite en local) appelle l'API depuis une autre origine. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${stageensa.cors.origines:https://stageensa.vercel.app,http://localhost:5173}") List<String> origines) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origines);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        config.setMaxAge(7200L); // le navigateur retient l'autorisation 2 h au lieu de la redemander avant chaque appel
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // Chiffres publics gardés par le réseau de Vercel : la même réponse doit servir à tous les sites
        CorsConfiguration publics = new CorsConfiguration();
        publics.setAllowedOrigins(List.of("*"));
        publics.setAllowedMethods(List.of("GET"));
        source.registerCorsConfiguration("/api/statistiques-publiques", publics);
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    // Même format d'erreur que GlobalExceptionHandler : {status, message, date}
    private static void erreur(HttpServletResponse rep, int status, String message) throws java.io.IOException {
        rep.setStatus(status);
        rep.setContentType(MediaType.APPLICATION_JSON_VALUE);
        rep.setCharacterEncoding("UTF-8");
        rep.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\",\"date\":\"" + LocalDateTime.now() + "\"}");
    }
}
