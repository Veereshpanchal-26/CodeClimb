package com.codearena.service;

import com.codearena.dto.NoteRequest;
import com.codearena.dto.NoteResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.StudentProblemNote;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.StudentProblemNoteRepository;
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
class NoteServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProblemRepository problemRepository;
    @Mock
    private StudentProblemNoteRepository noteRepository;

    @InjectMocks
    private NoteService noteService;

    private User alice;
    private User bob;
    private User admin;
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

        problem11 = new Problem();
        problem11.setId(11L);
        problem11.setTitle("Two Sum");
        problem11.setDifficulty(ProblemDifficulty.MEDIUM);
        problem11.setTopic("Hashing");
    }

    @Test
    @DisplayName("Creates a new private note for the authenticated student and problem")
    void createNewNote() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem11));
        when(noteRepository.findByStudentIdAndProblemId(1L, 11L)).thenReturn(Optional.empty());
        when(noteRepository.saveAndFlush(any(StudentProblemNote.class))).thenAnswer(inv -> {
            StudentProblemNote saved = inv.getArgument(0);
            saved.setId(5L);
            saved.setCreatedAt(LocalDateTime.of(2026, 12, 27, 23, 0));
            saved.setUpdatedAt(LocalDateTime.of(2026, 12, 27, 23, 0));
            return saved;
        });

        NoteResponse response = noteService.saveNote("alice_dev", 11L, new NoteRequest("Use HashMap for O(n) time."));
        assertEquals(11L, response.getProblemId());
        assertEquals("Two Sum", response.getProblemTitle());
        assertEquals("Medium", response.getDifficulty());
        assertEquals("Hashing", response.getTopic());
        assertEquals("Use HashMap for O(n) time.", response.getContent());
    }

    @Test
    @DisplayName("Updates an existing note in place and recovers from concurrent insert race")
    void updateExistingAndConcurrentRace() {
        StudentProblemNote existing = new StudentProblemNote(1L, 11L, "Old note");
        existing.setId(5L);
        existing.setCreatedAt(LocalDateTime.of(2026, 12, 27, 22, 0));
        existing.setUpdatedAt(LocalDateTime.of(2026, 12, 27, 22, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem11));
        when(noteRepository.findByStudentIdAndProblemId(1L, 11L)).thenReturn(Optional.of(existing));
        when(noteRepository.saveAndFlush(existing)).thenReturn(existing);

        NoteResponse updated = noteService.saveNote("alice_dev", 11L, new NoteRequest("Updated approach."));
        assertEquals("Updated approach.", updated.getContent());

        // Concurrent insert race
        StudentProblemNote raced = new StudentProblemNote(1L, 11L, "First");
        when(noteRepository.findByStudentIdAndProblemId(1L, 11L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(raced));
        when(noteRepository.saveAndFlush(any(StudentProblemNote.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"))
                .thenAnswer(inv -> inv.getArgument(0));

        NoteResponse resolved = noteService.saveNote("alice_dev", 11L, new NoteRequest("Second"));
        assertEquals("Second", resolved.getContent());
    }

    @Test
    @DisplayName("Enforces strict student isolation on get, list, and delete")
    void studentIsolation() {
        StudentProblemNote bobNote = new StudentProblemNote(2L, 11L, "Bob private note");
        bobNote.setCreatedAt(LocalDateTime.of(2026, 12, 27, 20, 0));
        bobNote.setUpdatedAt(LocalDateTime.of(2026, 12, 27, 21, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("bob_dev")).thenReturn(Optional.of(bob));
        when(problemRepository.findById(11L)).thenReturn(Optional.of(problem11));
        when(noteRepository.findByStudentIdAndProblemId(1L, 11L)).thenReturn(Optional.empty());
        when(noteRepository.findByStudentIdAndProblemId(2L, 11L)).thenReturn(Optional.of(bobNote));
        when(noteRepository.findAllByStudentIdOrderByUpdatedAtDescIdDesc(1L)).thenReturn(List.of());
        when(noteRepository.findAllByStudentIdOrderByUpdatedAtDescIdDesc(2L)).thenReturn(List.of(bobNote));
        when(problemRepository.findAllById(List.of(11L))).thenReturn(List.of(problem11));

        assertTrue(noteService.getNote("alice_dev", 11L).isEmpty());
        assertTrue(noteService.getAllNotes("alice_dev").isEmpty());
        assertEquals("Bob private note", noteService.getNote("bob_dev", 11L).orElseThrow().getContent());
        assertEquals(1, noteService.getAllNotes("bob_dev").size());

        noteService.deleteNote("alice_dev", 11L);
        verify(noteRepository).deleteByStudentIdAndProblemId(1L, 11L);
        verify(noteRepository, never()).deleteByStudentIdAndProblemId(2L, 11L);
    }

    @Test
    @DisplayName("Validates blank/oversized notes, invalid/missing problem IDs, and unauthorized roles")
    void validatesInputsAndRoles() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));
        when(problemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ValidationException.class, () -> noteService.saveNote("alice_dev", 11L, new NoteRequest("   ")));
        assertThrows(ValidationException.class,
                () -> noteService.saveNote("alice_dev", 11L, new NoteRequest("x".repeat(NoteRequest.MAX_CONTENT_LENGTH + 1))));
        assertThrows(ValidationException.class, () -> noteService.saveNote("alice_dev", 0L, new NoteRequest("valid")));
        assertThrows(ValidationException.class, () -> noteService.deleteNote("alice_dev", -1L));
        assertThrows(ProblemNotFoundException.class, () -> noteService.saveNote("alice_dev", 999L, new NoteRequest("valid")));
        assertThrows(ProblemNotFoundException.class, () -> noteService.getNote("alice_dev", 999L));
        assertThrows(InvalidCredentialsException.class, () -> noteService.getAllNotes(" "));
        assertThrows(AccessDeniedException.class, () -> noteService.getAllNotes("admin_user"));
        assertThrows(AccessDeniedException.class, () -> noteService.saveNote("admin_user", 11L, new NoteRequest("nope")));
    }

    @Test
    @DisplayName("StudentProblemNote entity and V11 migration define unique constraint and cascading FKs")
    void entityAndV11MigrationConstraints() throws IOException {
        Table table = StudentProblemNote.class.getAnnotation(Table.class);
        assertNotNull(table);
        assertEquals("student_problem_notes", table.name());
        UniqueConstraint uk = table.uniqueConstraints()[0];
        assertEquals("uk_student_problem_notes_student_problem", uk.name());
        assertArrayEquals(new String[] {"student_id", "problem_id"}, uk.columnNames());

        try (var in = getClass().getClassLoader()
                .getResourceAsStream("db/migration/V11__create_student_problem_notes_table.sql")) {
            assertNotNull(in, "V11 migration must exist on classpath");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(sql.contains("CREATE TABLE student_problem_notes"));
            assertTrue(sql.contains("UNIQUE (student_id, problem_id)"));
            assertTrue(sql.contains("REFERENCES users (id)"));
            assertTrue(sql.contains("REFERENCES problems (id)"));
            assertTrue(sql.contains("ON DELETE CASCADE"));
        }
    }
}
