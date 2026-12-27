package com.codearena.controller;

import com.codearena.dto.BookmarkResponse;
import com.codearena.dto.BookmarkStatusResponse;
import com.codearena.entity.User;
import com.codearena.exception.GlobalExceptionHandler;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.security.JwtAuthenticationFilter;
import com.codearena.security.SecurityConfig;
import com.codearena.service.BookmarkService;
import com.codearena.service.JwtService;
import java.time.LocalDateTime;
import java.util.List;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookmarkController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = "jwt.secret=" + BookmarkControllerSecurityTest.TEST_JWT_SECRET)
class BookmarkControllerSecurityTest {

    static final String TEST_JWT_SECRET = "TestOnlyFakeJwtSecretKeyForUnitTestsNotForProduction!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private BookmarkService bookmarkService;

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
    @DisplayName("All bookmark endpoints return 401 when unauthenticated")
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/student/bookmarks")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/student/bookmarks/11")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/student/bookmarks/11")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/student/bookmarks/11/status")).andExpect(status().isUnauthorized());
        verifyNoInteractions(bookmarkService);
    }

    @Test
    @DisplayName("All bookmark endpoints forbid ADMIN role with 403")
    void adminRoleReturns403() throws Exception {
        String adminToken = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/student/bookmarks").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/student/bookmarks/11").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/student/bookmarks/11").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/bookmarks/11/status").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        verifyNoInteractions(bookmarkService);
    }

    @Test
    @DisplayName("Student can add, list, check status, and remove bookmarks using only JWT identity")
    void studentCrudWorkflowEnforcesIdentityIsolation() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        BookmarkResponse bookmark = new BookmarkResponse(
                11L, "Two Sum", "Find two indices.", "Medium", "Hashing",
                LocalDateTime.of(2026, 12, 27, 14, 0)
        );
        when(bookmarkService.addBookmark("alice_dev", 11L)).thenReturn(bookmark);
        when(bookmarkService.getBookmarks("alice_dev")).thenReturn(List.of(bookmark));
        when(bookmarkService.getBookmarkStatus("alice_dev", 11L))
                .thenReturn(new BookmarkStatusResponse(11L, true));

        mockMvc.perform(post("/api/student/bookmarks/11?studentId=999")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problemId").value(11))
                .andExpect(jsonPath("$.title").value("Two Sum"))
                .andExpect(jsonPath("$.difficulty").value("Medium"))
                .andExpect(jsonPath("$.topic").value("Hashing"))
                .andExpect(jsonPath("$.studentId").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        mockMvc.perform(get("/api/student/bookmarks?username=bob_dev")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].problemId").value(11));

        mockMvc.perform(get("/api/student/bookmarks/11/status")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.problemId").value(11))
                .andExpect(jsonPath("$.bookmarked").value(true));

        mockMvc.perform(delete("/api/student/bookmarks/11")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        verify(bookmarkService).addBookmark("alice_dev", 11L);
        verify(bookmarkService).getBookmarks("alice_dev");
        verify(bookmarkService).getBookmarkStatus("alice_dev", 11L);
        verify(bookmarkService).removeBookmark("alice_dev", 11L);
        verify(bookmarkService, never()).getBookmarks("bob_dev");
    }

    @Test
    @DisplayName("Returns 404 when problem does not exist and 400 when path variable is non-numeric")
    void returns404ForMissingProblemAnd400ForMalformedId() throws Exception {
        String aliceToken = jwtService.generateToken(alice);
        when(bookmarkService.addBookmark("alice_dev", 999L))
                .thenThrow(new ProblemNotFoundException(999L));

        mockMvc.perform(post("/api/student/bookmarks/999")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(post("/api/student/bookmarks/not-a-number")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(bookmarkService, never()).removeBookmark(any(), any());
    }
}
