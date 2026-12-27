package com.codearena.service;

import com.codearena.dto.BookmarkResponse;
import com.codearena.dto.BookmarkStatusResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.StudentBookmark;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.StudentBookmarkRepository;
import com.codearena.repository.UserRepository;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookmarkServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProblemRepository problemRepository;

    @Mock
    private StudentBookmarkRepository bookmarkRepository;

    @InjectMocks
    private BookmarkService bookmarkService;

    private User alice;
    private User bob;
    private User admin;
    private Problem problem1;
    private Problem problem11;

    @BeforeEach
    void setUp() {
        alice = new User();
        alice.setId(1L);
        alice.setUsername("alice_dev");
        alice.setRole("STUDENT");

        bob = new User();
        bob.setId(2L);
        bob.setUsername("bob_dev");
        bob.setRole("STUDENT");

        admin = new User();
        admin.setId(99L);
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");

        problem1 = new Problem();
        problem1.setId(1L);
        problem1.setTitle("Hello World");
        problem1.setDescription("Print Hello World.");
        problem1.setDifficulty(ProblemDifficulty.EASY);
        problem1.setTopic("Fundamentals");

        problem11 = new Problem();
        problem11.setId(11L);
        problem11.setTitle("Two Sum");
        problem11.setDescription("Find two indices adding up to target.");
        problem11.setDifficulty(ProblemDifficulty.MEDIUM);
        problem11.setTopic("Hashing");
    }

    @Test
    @DisplayName("Creates a new bookmark for an authenticated student and valid problem")
    void addBookmarkCreatesNewBookmark() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem11));
        when(bookmarkRepository.findByStudentIdAndProblemId(1L, 11L)).thenReturn(Optional.empty());
        when(bookmarkRepository.saveAndFlush(any(StudentBookmark.class))).thenAnswer(invocation -> {
            StudentBookmark saved = invocation.getArgument(0);
            saved.setId(50L);
            saved.setCreatedAt(LocalDateTime.of(2026, 12, 27, 10, 0));
            return saved;
        });

        BookmarkResponse response = bookmarkService.addBookmark("alice_dev", 11L);

        assertEquals(11L, response.getProblemId());
        assertEquals("Two Sum", response.getTitle());
        assertEquals("Medium", response.getDifficulty());
        assertEquals("Hashing", response.getTopic());
        assertEquals(LocalDateTime.of(2026, 12, 27, 10, 0), response.getBookmarkedAt());
        verify(bookmarkRepository).saveAndFlush(argThat(b -> b.getStudentId().equals(1L) && b.getProblemId().equals(11L)));
    }

    @Test
    @DisplayName("Duplicate bookmark request is idempotent and returns existing bookmark")
    void addDuplicateBookmarkIsIdempotent() {
        StudentBookmark existing = new StudentBookmark(1L, 11L);
        existing.setId(50L);
        existing.setCreatedAt(LocalDateTime.of(2026, 12, 27, 9, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem11));
        when(bookmarkRepository.findByStudentIdAndProblemId(1L, 11L)).thenReturn(Optional.of(existing));

        BookmarkResponse response = bookmarkService.addBookmark("alice_dev", 11L);

        assertEquals(11L, response.getProblemId());
        assertEquals(existing.getCreatedAt(), response.getBookmarkedAt());
        verify(bookmarkRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Handles concurrent duplicate insert race via DataIntegrityViolationException recovery")
    void addBookmarkHandlesConcurrentDuplicateRace() {
        StudentBookmark existing = new StudentBookmark(1L, 11L);
        existing.setId(51L);
        existing.setCreatedAt(LocalDateTime.of(2026, 12, 27, 9, 30));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem11));
        when(bookmarkRepository.findByStudentIdAndProblemId(1L, 11L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(bookmarkRepository.saveAndFlush(any(StudentBookmark.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate key"));

        BookmarkResponse response = bookmarkService.addBookmark("alice_dev", 11L);

        assertEquals(11L, response.getProblemId());
        assertEquals(existing.getCreatedAt(), response.getBookmarkedAt());
    }

    @Test
    @DisplayName("Removes an existing bookmark scoped strictly to the authenticated student")
    void removeBookmarkDeletesOnlyOwnedBookmark() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(bookmarkRepository.deleteByStudentIdAndProblemId(1L, 11L)).thenReturn(1L);

        assertDoesNotThrow(() -> bookmarkService.removeBookmark("alice_dev", 11L));
        verify(bookmarkRepository).deleteByStudentIdAndProblemId(1L, 11L);
    }

    @Test
    @DisplayName("Removing a nonexistent bookmark succeeds idempotently without error")
    void removeNonexistentBookmarkIsIdempotent() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(bookmarkRepository.deleteByStudentIdAndProblemId(1L, 999L)).thenReturn(0L);

        assertDoesNotThrow(() -> bookmarkService.removeBookmark("alice_dev", 999L));
        verify(bookmarkRepository).deleteByStudentIdAndProblemId(1L, 999L);
    }

    @Test
    @DisplayName("Retrieves current student's bookmarks ordered newest-first using batched problem lookup")
    void getBookmarksReturnsOrderedStudentList() {
        StudentBookmark b1 = new StudentBookmark(1L, 11L);
        b1.setId(2L);
        b1.setCreatedAt(LocalDateTime.of(2026, 12, 27, 12, 0));
        StudentBookmark b2 = new StudentBookmark(1L, 1L);
        b2.setId(1L);
        b2.setCreatedAt(LocalDateTime.of(2026, 12, 27, 11, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(bookmarkRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(List.of(b1, b2));
        when(problemRepository.findAllById(List.of(11L, 1L))).thenReturn(List.of(problem1, problem11));

        List<BookmarkResponse> result = bookmarkService.getBookmarks("alice_dev");

        assertEquals(2, result.size());
        assertEquals(11L, result.get(0).getProblemId());
        assertEquals(1L, result.get(1).getProblemId());
        verify(problemRepository, times(1)).findAllById(List.of(11L, 1L));
    }

    @Test
    @DisplayName("Returns empty bookmark list without querying problems when student has no bookmarks")
    void getBookmarksEmptySkipsProblemLookup() {
        when(userRepository.findByUsernameIgnoreCase("bob_dev")).thenReturn(Optional.of(bob));
        when(bookmarkRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc(2L)).thenReturn(List.of());

        assertTrue(bookmarkService.getBookmarks("bob_dev").isEmpty());
        verify(problemRepository, never()).findAllById(any());
    }

    @Test
    @DisplayName("Student isolation: Alice and Bob only query their own bookmarks")
    void studentIsolationStrictlyUsesAuthenticatedUserId() {
        StudentBookmark bobBookmark = new StudentBookmark(2L, 1L);
        bobBookmark.setId(10L);
        bobBookmark.setCreatedAt(LocalDateTime.of(2026, 12, 27, 8, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("bob_dev")).thenReturn(Optional.of(bob));
        when(bookmarkRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(List.of());
        when(bookmarkRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc(2L)).thenReturn(List.of(bobBookmark));
        when(problemRepository.findAllById(List.of(1L))).thenReturn(List.of(problem1));

        assertTrue(bookmarkService.getBookmarks("alice_dev").isEmpty());
        List<BookmarkResponse> bobList = bookmarkService.getBookmarks("bob_dev");
        assertEquals(1, bobList.size());
        assertEquals(1L, bobList.get(0).getProblemId());
    }

    @Test
    @DisplayName("Bookmark status checks problem existence and returns accurate boolean")
    void getBookmarkStatusChecksExistenceAndOwnership() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.existsById(11L)).thenReturn(true);
        when(bookmarkRepository.existsByStudentIdAndProblemId(1L, 11L)).thenReturn(true);

        BookmarkStatusResponse status = bookmarkService.getBookmarkStatus("alice_dev", 11L);
        assertEquals(11L, status.getProblemId());
        assertTrue(status.isBookmarked());

        when(problemRepository.existsById(999L)).thenReturn(false);
        assertThrows(ProblemNotFoundException.class, () -> bookmarkService.getBookmarkStatus("alice_dev", 999L));
    }

    @Test
    @DisplayName("Rejects invalid problem IDs, missing problems, unauthenticated users, and non-student roles")
    void rejectsInvalidRequestsAndUnauthorizedRoles() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ValidationException.class, () -> bookmarkService.addBookmark("alice_dev", 0L));
        assertThrows(ValidationException.class, () -> bookmarkService.addBookmark("alice_dev", -5L));
        assertThrows(ValidationException.class, () -> bookmarkService.removeBookmark("alice_dev", 0L));
        assertThrows(ValidationException.class, () -> bookmarkService.getBookmarkStatus("alice_dev", -1L));
        assertThrows(ProblemNotFoundException.class, () -> bookmarkService.addBookmark("alice_dev", 999L));
        assertThrows(InvalidCredentialsException.class, () -> bookmarkService.getBookmarks("  "));
        assertThrows(AccessDeniedException.class, () -> bookmarkService.getBookmarks("admin_user"));
        assertThrows(AccessDeniedException.class, () -> bookmarkService.addBookmark("admin_user", 1L));
    }

    @Test
    @DisplayName("StudentBookmark entity and V9 migration define unique constraint and cascading FKs")
    void entityAndMigrationDefineExpectedConstraints() throws IOException {
        Table table = StudentBookmark.class.getAnnotation(Table.class);
        assertNotNull(table);
        assertEquals("student_bookmarks", table.name());
        assertEquals(1, table.uniqueConstraints().length);
        UniqueConstraint uk = table.uniqueConstraints()[0];
        assertEquals("uk_student_bookmarks_student_problem", uk.name());
        assertArrayEquals(new String[] {"student_id", "problem_id"}, uk.columnNames());

        try (var in = getClass().getClassLoader()
                .getResourceAsStream("db/migration/V9__create_student_bookmarks_table.sql")) {
            assertNotNull(in, "V9 migration file must be on classpath");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(sql.contains("CREATE TABLE student_bookmarks"));
            assertTrue(sql.contains("UNIQUE (student_id, problem_id)"));
            assertTrue(sql.contains("FOREIGN KEY (student_id)"));
            assertTrue(sql.contains("REFERENCES users (id)"));
            assertTrue(sql.contains("FOREIGN KEY (problem_id)"));
            assertTrue(sql.contains("REFERENCES problems (id)"));
            assertTrue(sql.contains("ON DELETE CASCADE"));
        }
    }
}
