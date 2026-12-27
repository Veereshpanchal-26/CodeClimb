package com.codearena.security;

import com.codearena.service.JwtService;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTest {

    private static final String TEST_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Parses comma-separated CORS origins, trims whitespace, deduplicates, and enables credentials")
    void corsParsesMultipleOriginsAndEnablesCredentials() {
        SecurityConfig config = new SecurityConfig(
                new JwtAuthenticationFilter(new JwtService(TEST_SECRET, 3600000L)),
                " https://app.codeclimb.example , https://admin.codeclimb.example , https://app.codeclimb.example "
        );

        CorsConfigurationSource source = config.corsConfigurationSource();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/problems");
        CorsConfiguration cors = source.getCorsConfiguration(request);

        assertNotNull(cors);
        assertEquals(
                List.of("https://app.codeclimb.example", "https://admin.codeclimb.example"),
                cors.getAllowedOrigins()
        );
        assertEquals(Boolean.TRUE, cors.getAllowCredentials());
    }

    @Test
    @DisplayName("Rejects blank, wildcard, and non-HTTP CORS origins when credentials are enabled")
    void corsRejectsUnsafeOrigins() {
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseAndValidateAllowedOrigins(null));
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseAndValidateAllowedOrigins("   ,  "));
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseAndValidateAllowedOrigins("*"));
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseAndValidateAllowedOrigins("https://*.example.com"));
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseAndValidateAllowedOrigins("ftp://files.example.com"));
        assertThrows(IllegalStateException.class, () -> SecurityConfig.parseAndValidateAllowedOrigins("http://app.example.com", true));
        assertEquals(
                List.of("https://app.example.com"),
                SecurityConfig.parseAndValidateAllowedOrigins("https://app.example.com", true)
        );
    }

    @Test
    @DisplayName("401 and 403 JSON responses safely escape special characters in request URIs")
    void securityErrorResponsesProduceValidJsonForSpecialUris() throws Exception {
        String weirdUri = "/api/problems/\"quoted\"\\slash\nnewline";

        // Verify exact Jackson serialization matches SecurityConfig's writer contract
        MockHttpServletResponse res401 = new MockHttpServletResponse();
        var method = SecurityConfig.class.getDeclaredMethod(
                "writeJsonError",
                jakarta.servlet.http.HttpServletResponse.class,
                int.class,
                String.class,
                String.class,
                String.class
        );
        method.setAccessible(true);
        method.invoke(null, res401, 401, "Unauthorized",
                "Authentication required. Please provide a valid Bearer token.", weirdUri);

        assertEquals(401, res401.getStatus());
        assertEquals("application/json", res401.getContentType().split(";")[0]);
        JsonNode node401 = objectMapper.readTree(res401.getContentAsString());
        assertEquals(401, node401.get("status").asInt());
        assertEquals("Unauthorized", node401.get("error").asText());
        assertEquals(weirdUri, node401.get("path").asText());
        assertTrue(node401.hasNonNull("timestamp"));

        MockHttpServletResponse res403 = new MockHttpServletResponse();
        method.invoke(null, res403, 403, "Forbidden",
                "Access denied. Admin privileges required.", weirdUri);

        assertEquals(403, res403.getStatus());
        JsonNode node403 = objectMapper.readTree(res403.getContentAsString());
        assertEquals(403, node403.get("status").asInt());
        assertEquals("Forbidden", node403.get("error").asText());
        assertEquals(weirdUri, node403.get("path").asText());
    }

    @Test
    @DisplayName("Default and prod properties disable SQL logging and prod enforces SSL and explicit CORS")
    void propertiesEnforceSafeDefaultsAndStrictProdProfile() throws IOException {
        Properties devProps = loadProperties("application.properties");
        assertEquals("${JPA_SHOW_SQL:false}", devProps.getProperty("spring.jpa.show-sql"));
        assertEquals("${JPA_FORMAT_SQL:false}", devProps.getProperty("spring.jpa.properties.hibernate.format_sql"));
        assertEquals("${DB_PASSWORD}", devProps.getProperty("spring.datasource.password"));
        assertEquals("${JWT_SECRET}", devProps.getProperty("jwt.secret"));
        assertEquals("${CORS_ALLOWED_ORIGINS:http://localhost:5173}", devProps.getProperty("codeclimb.cors.allowed-origins"));

        Properties prodProps = loadProperties("application-prod.properties");
        assertEquals("false", prodProps.getProperty("spring.jpa.show-sql"));
        assertEquals("false", prodProps.getProperty("spring.jpa.properties.hibernate.format_sql"));
        assertTrue(prodProps.getProperty("spring.datasource.url").contains("useSSL=true"));
        assertTrue(prodProps.getProperty("spring.datasource.url").contains("requireSSL=true"));
        assertTrue(prodProps.getProperty("spring.datasource.url").contains("allowPublicKeyRetrieval=false"));
        assertEquals("${DB_PASSWORD}", prodProps.getProperty("spring.datasource.password"));
        assertEquals("${JWT_SECRET}", prodProps.getProperty("jwt.secret"));
        assertEquals("${CORS_ALLOWED_ORIGINS}", prodProps.getProperty("codeclimb.cors.allowed-origins"));
        assertEquals("true", prodProps.getProperty("codeclimb.cors.require-https"));
        assertEquals("never", prodProps.getProperty("server.error.include-stacktrace"));
        assertEquals("never", prodProps.getProperty("server.error.include-message"));
        assertEquals("never", prodProps.getProperty("server.error.include-binding-errors"));
    }

    private Properties loadProperties(String resourceName) throws IOException {
        Properties props = new Properties();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(resourceName)) {
            assertNotNull(in, "Missing resource: " + resourceName);
            props.load(in);
        }
        return props;
    }
}
