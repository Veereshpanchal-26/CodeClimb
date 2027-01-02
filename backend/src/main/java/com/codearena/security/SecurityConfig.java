package com.codearena.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

/**
 * SecurityConfig
 *
 * Configures the Spring Security filter chain for CodeClimb:
 * 1. Disables CSRF (stateless REST API using Bearer JWT headers, not cookies).
 * 2. Configures a single authoritative CORS source driven by CORS_ALLOWED_ORIGINS.
 * 3. Enforces SessionCreationPolicy.STATELESS.
 * 4. Configures route-level permissions (/api/auth/** public, /api/admin/** ADMIN only, rest authenticated).
 * 5. Registers JwtAuthenticationFilter before UsernamePasswordAuthenticationFilter.
 * 6. Serializes 401/403 JSON responses safely via Jackson ObjectMapper.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final ObjectMapper ERROR_OBJECT_MAPPER = new ObjectMapper();

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthFilter,
            String allowedOriginsProperty
    ) {
        this(jwtAuthFilter, allowedOriginsProperty, false);
    }

    @Autowired
    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthFilter,
            @Value("${codeclimb.cors.allowed-origins:http://localhost:5173}") String allowedOriginsProperty,
            @Value("${codeclimb.cors.require-https:false}") boolean requireHttpsOrigins
    ) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.allowedOrigins = parseAndValidateAllowedOrigins(allowedOriginsProperty, requireHttpsOrigins);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                .requestMatchers("/actuator/**").denyAll()
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, authException) ->
                    writeJsonError(
                        response,
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Unauthorized",
                        "Authentication required. Please provide a valid Bearer token.",
                        request.getRequestURI()
                    )
                )
                .accessDeniedHandler((request, response, accessDeniedException) ->
                    writeJsonError(
                        response,
                        HttpServletResponse.SC_FORBIDDEN,
                        "Forbidden",
                        "Access denied. Admin privileges required.",
                        request.getRequestURI()
                    )
                )
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Requested-With"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    static List<String> parseAndValidateAllowedOrigins(String rawOrigins) {
        return parseAndValidateAllowedOrigins(rawOrigins, false);
    }

    static List<String> parseAndValidateAllowedOrigins(String rawOrigins, boolean requireHttps) {
        if (rawOrigins == null || rawOrigins.isBlank()) {
            throw new IllegalStateException(
                "CORS allowed origins (codeclimb.cors.allowed-origins / CORS_ALLOWED_ORIGINS) must not be empty."
            );
        }

        List<String> origins = Arrays.stream(rawOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .distinct()
                .toList();

        if (origins.isEmpty()) {
            throw new IllegalStateException(
                "CORS allowed origins (codeclimb.cors.allowed-origins / CORS_ALLOWED_ORIGINS) must contain at least one origin."
            );
        }

        for (String origin : origins) {
            if (origin.contains("*")) {
                throw new IllegalStateException(
                    "Wildcard CORS origins are not allowed when credentials are enabled."
                );
            }
            if (requireHttps) {
                if (!origin.startsWith("https://")) {
                    throw new IllegalStateException(
                        "Production CORS allowed origins must use https://."
                    );
                }
            } else if (!origin.startsWith("http://") && !origin.startsWith("https://")) {
                throw new IllegalStateException(
                    "Each CORS allowed origin must start with http:// or https://."
                );
            }
        }

        return origins;
    }

    private static void writeJsonError(
            HttpServletResponse response,
            int status,
            String error,
            String message,
            String path
    ) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timestamp", LocalDateTime.now().toString());
        payload.put("status", status);
        payload.put("error", error);
        payload.put("message", message);
        payload.put("path", path != null ? path : "");

        response.getWriter().write(ERROR_OBJECT_MAPPER.writeValueAsString(payload));
    }
}
