package com.codearena.controller;

import com.codearena.dto.NoteRequest;
import com.codearena.dto.NoteResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.JwtService;
import com.codearena.service.NoteService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NoteController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + NoteControllerSecurityTest.TEST_JWT_SECRET)
class NoteControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private NoteService noteService;

    private User alice;
    private User admin;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setUsername("alice_dev");
        alice.setEmail("alice@example.com");
        alice.setFullName("Alice Smith");
        alice.setRole("STUDENT");

        admin = new User();
        admin.setId(99L);
        admin.setUsername("admin_user");
        admin.setEmail("admin@example.com");
        admin.setFullName("Admin User");
        admin.setRole("ADMIN");
    }

    @Test
    @DisplayName("All note endpoints reject unauthenticated callers with 401 and ADMIN with 403")
    void authAndRoleEnforcement() throws Exception {
        mockMvc.perform(get("/api/student/notes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/notes/11")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/student/notes/11").contentType(APPLICATION_JSON).content("{\"content\":\"hi\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/student/notes/11")).andExpect(status().isUnauthorized());

        String adminToken = jwtService.generateToken(admin);
        mockMvc.perform(get("/api/student/notes").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/notes/11").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/student/notes/11").header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON).content("{\"content\":\"hi\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/student/notes/11").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        verifyNoInteractions(noteService);
    }

    @Test
    @DisplayName("Student CRUD workflow enforces JWT identity isolation and returns safe DTO fields")
    void studentCrudAndIsolation() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        NoteResponse note = new NoteResponse(
                11L, "Two Sum", "Medium", "Hashing", "HashMap O(n)",
                LocalDateTime.of(2026, 12, 27, 23, 0),
                LocalDateTime.of(2026, 12, 27, 23, 5)
        );
        when(noteService.getAllNotes("alice_dev")).thenReturn(List.of(note));
        when(noteService.getNote("alice_dev", 11L)).thenReturn(Optional.of(note));
        when(noteService.getNote("alice_dev", 5L)).thenReturn(Optional.empty());
        when(noteService.saveNote(eq("alice_dev"), eq(11L), any(NoteRequest.class))).thenReturn(note);

        mockMvc.perform(get("/api/student/notes?studentId=2&username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].problemId").value(11))
                .andExpect(jsonPath("$[0].content").value("HashMap O(n)"))
                .andExpect(jsonPath("$[0].studentId").doesNotExist())
                .andExpect(jsonPath("$[0].email").doesNotExist());

        mockMvc.perform(get("/api/student/notes/11")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problemTitle").value("Two Sum"));

        mockMvc.perform(get("/api/student/notes/5")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/student/notes/11?username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"content\":\"HashMap O(n)\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("HashMap O(n)"));

        mockMvc.perform(delete("/api/student/notes/11")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        verify(noteService).getAllNotes("alice_dev");
        verify(noteService).saveNote(eq("alice_dev"), eq(11L), any(NoteRequest.class));
        verify(noteService).deleteNote("alice_dev", 11L);
        verify(noteService, never()).getAllNotes("bob_dev");
    }

    @Test
    @DisplayName("Returns 404 for missing problem and 400 for malformed ID or null content")
    void returns404And400OnErrors() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        when(noteService.getNote("alice_dev", 999L)).thenThrow(new ProblemNotFoundException(999L));

        mockMvc.perform(get("/api/student/notes/999").header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/student/notes/abc").header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON).content("{\"content\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/student/notes/11").header("Authorization", "Bearer " + aliceToken)
                        .contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
