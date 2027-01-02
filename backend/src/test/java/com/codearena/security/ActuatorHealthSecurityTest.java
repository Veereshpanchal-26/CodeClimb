package com.codearena.security;

import com.codearena.entity.User;
import com.codearena.service.JwtService;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ActuatorHealthSecurityTest.TestProbeController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, ActuatorHealthSecurityTest.ProbeConfig.class})
@TestPropertySource(properties = {
        "jwt.secret=TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!",
        "jwt.expiration-ms=3600000",
        "codeclimb.cors.allowed-origins=http://localhost:5173"
})
class ActuatorHealthSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @TestConfiguration
    static class ProbeConfig {
        @Bean
        TestProbeController testProbeController() {
            return new TestProbeController();
        }
    }

    @RestController
    static class TestProbeController {
        @GetMapping(value = "/actuator/health", produces = MediaType.APPLICATION_JSON_VALUE)
        Map<String, String> health() {
            return Map.of("status", "UP");
        }

        @PostMapping("/actuator/health")
        Map<String, String> healthPost() {
            return Map.of("status", "UP");
        }

        @GetMapping("/actuator/health/db")
        Map<String, String> healthDb() {
            return Map.of("status", "UP");
        }

        @GetMapping("/actuator/env")
        Map<String, String> env() {
            return Map.of("secret", "should-never-be-exposed");
        }

        @GetMapping("/actuator/info")
        Map<String, String> info() {
            return Map.of("app", "codeclimb");
        }

        @GetMapping("/api/student/me")
        Map<String, String> studentMe() {
            return Map.of("ok", "true");
        }

        @GetMapping("/api/admin/me")
        Map<String, String> adminMe() {
            return Map.of("ok", "true");
        }
    }

    private String tokenFor(long id, String role) {
        User user = new User();
        user.setId(id);
        user.setEmail(role.toLowerCase() + "@example.com");
        user.setUsername(role.toLowerCase() + "_user");
        user.setRole(role);
        return jwtService.generateToken(user);
    }

    @Test
    @DisplayName("GET /actuator/health is publicly accessible without authentication and omits details")
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.details").doesNotExist())
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    @DisplayName("Non-GET /actuator/health and all other /actuator/** endpoints remain blocked even for ADMIN")
    void otherActuatorEndpointsRemainDenied() throws Exception {
        String adminToken = tokenFor(1L, "ADMIN");

        // Unauthenticated requests are denied (401)
        mockMvc.perform(post("/actuator/health")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health/db")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/info")).andExpect(status().isUnauthorized());

        // Even authenticated ADMIN cannot access non-health actuator paths under denyAll()
        mockMvc.perform(post("/actuator/health").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/health/db").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/env").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/actuator/info").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Protected student and admin API routes remain strictly secured")
    void protectedApiRoutesRemainSecured() throws Exception {
        String studentToken = tokenFor(2L, "STUDENT");
        String adminToken = tokenFor(1L, "ADMIN");

        mockMvc.perform(get("/api/student/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/me").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/me").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }
}
