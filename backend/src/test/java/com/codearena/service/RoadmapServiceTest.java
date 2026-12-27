package com.codearena.service;

import com.codearena.dto.RoadmapProgressSummaryResponse;
import com.codearena.dto.RoadmapResponse;
import com.codearena.dto.RoadmapStepResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.RoadmapStep;
import com.codearena.entity.RoadmapStepPrerequisite;
import com.codearena.entity.StudentRoadmapProgress;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.RoadmapStepNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.RoadmapStepPrerequisiteRepository;
import com.codearena.repository.RoadmapStepRepository;
import com.codearena.repository.StudentRoadmapProgressRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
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
class RoadmapServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoadmapStepRepository stepRepository;
    @Mock
    private RoadmapStepPrerequisiteRepository prerequisiteRepository;
    @Mock
    private StudentRoadmapProgressRepository progressRepository;
    @Mock
    private ProblemRepository problemRepository;
    @Mock
    private SubmissionRepository submissionRepository;

    @InjectMocks
    private RoadmapService roadmapService;

    private User alice;
    private User bob;
    private User admin;
    private RoadmapStep step1;
    private RoadmapStep step2;
    private RoadmapStep step3;
    private Problem p1;
    private Problem p2;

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

        step1 = buildStep(1L, 1, 1, "Stage 1: Foundations", "Fundamentals", "Input, Output & Control Flow", "BEGINNER");
        step2 = buildStep(2L, 2, 1, "Stage 1: Foundations", "Mathematics", "Math & Number Sense", "BEGINNER");
        step3 = buildStep(3L, 3, 2, "Stage 2: Core Data Structures", "Arrays", "Arrays & Subarray Patterns", "BEGINNER");

        p1 = buildProblem(1L, "Hello World", "Fundamentals", ProblemDifficulty.EASY);
        p2 = buildProblem(2L, "Add Two Numbers", "Mathematics", ProblemDifficulty.EASY);
    }

    @Test
    @DisplayName("New student starts with accurate zero-progress state and unlocked first step only")
    void newStudentStartsWithZeroProgressAndLockedDependents() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(stepRepository.findAllByOrderByStepOrderAsc()).thenReturn(List.of(step1, step2, step3));
        when(prerequisiteRepository.findAll()).thenReturn(List.of(
                new RoadmapStepPrerequisite(2L, 1L),
                new RoadmapStepPrerequisite(3L, 2L)
        ));
        when(progressRepository.findAllByStudentId(1L)).thenReturn(List.of());
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(p1, p2));
        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(1L)).thenReturn(List.of());

        RoadmapResponse response = roadmapService.getRoadmap("alice_dev");
        RoadmapProgressSummaryResponse summary = response.getSummary();

        assertEquals(3, summary.getTotalSteps());
        assertEquals(0, summary.getCompletedSteps());
        assertEquals(0, summary.getInProgressSteps());
        assertEquals(3, summary.getRemainingSteps());
        assertEquals(2, summary.getLockedSteps());
        assertEquals(0.0, summary.getCompletionPercentage());
        assertEquals(1L, summary.getNextRecommendedStepId());
        assertTrue(summary.getCompletedStepIds().isEmpty());

        RoadmapStepResponse s1 = response.getStages().get(0).getSteps().get(0);
        RoadmapStepResponse s2 = response.getStages().get(0).getSteps().get(1);
        assertEquals("NOT_STARTED", s1.getStatus());
        assertTrue(s1.isUnlocked());
        assertEquals("LOCKED", s2.getStatus());
        assertFalse(s2.isUnlocked());
        assertEquals(1, s1.getTotalProblemCount());
        assertEquals(0, s1.getSolvedProblemCount());
    }

    @Test
    @DisplayName("Solved submissions mark an unlocked step IN_PROGRESS and completed prerequisite unlocks next")
    void solvedProblemsShowInProgressAndCompletedPrerequisiteUnlocksNext() {
        StudentRoadmapProgress done1 = new StudentRoadmapProgress(1L, 1L);
        done1.setCompletedAt(LocalDateTime.of(2026, 12, 27, 10, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(stepRepository.findAllByOrderByStepOrderAsc()).thenReturn(List.of(step1, step2, step3));
        when(prerequisiteRepository.findAll()).thenReturn(List.of(
                new RoadmapStepPrerequisite(2L, 1L),
                new RoadmapStepPrerequisite(3L, 2L)
        ));
        when(progressRepository.findAllByStudentId(1L)).thenReturn(List.of(done1));
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(p1, p2));
        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(1L)).thenReturn(List.of(1L, 2L));

        RoadmapResponse response = roadmapService.getRoadmap("alice_dev");
        assertEquals(1, response.getSummary().getCompletedSteps());
        assertEquals(1, response.getSummary().getInProgressSteps());
        assertEquals(1, response.getSummary().getLockedSteps());
        assertEquals(33.3, response.getSummary().getCompletionPercentage());
        assertEquals(2L, response.getSummary().getNextRecommendedStepId());

        RoadmapStepResponse s2 = response.getStages().get(0).getSteps().get(1);
        assertEquals("IN_PROGRESS", s2.getStatus());
        assertTrue(s2.isUnlocked());
        assertEquals(1, s2.getSolvedProblemCount());
        assertTrue(s2.getRelatedProblems().get(0).isSolved());
    }

    @Test
    @DisplayName("Completing a step whose prerequisites are unmet fails with ValidationException")
    void markStepCompleteRejectsLockedStep() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(stepRepository.findById(2L)).thenReturn(Optional.of(step2));
        when(progressRepository.findByStudentIdAndStepId(1L, 2L)).thenReturn(Optional.empty());
        when(prerequisiteRepository.findAllByStepId(2L)).thenReturn(List.of(new RoadmapStepPrerequisite(2L, 1L)));
        when(progressRepository.findAllByStudentId(1L)).thenReturn(List.of());
        when(stepRepository.findAllById(List.of(1L))).thenReturn(List.of(step1));

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> roadmapService.markStepComplete("alice_dev", 2L)
        );
        assertTrue(ex.getMessage().contains("Fundamentals"));
        verify(progressRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Duplicate completion and concurrent insert race are handled idempotently")
    void duplicateAndConcurrentCompletionAreIdempotent() {
        StudentRoadmapProgress existing = new StudentRoadmapProgress(1L, 1L);
        existing.setCompletedAt(LocalDateTime.of(2026, 12, 27, 10, 0));

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(stepRepository.findById(1L)).thenReturn(Optional.of(step1));
        when(stepRepository.findAllByOrderByStepOrderAsc()).thenReturn(List.of(step1));
        when(prerequisiteRepository.findAll()).thenReturn(List.of());
        when(progressRepository.findAllByStudentId(1L)).thenReturn(List.of(existing));
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(p1));
        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(1L)).thenReturn(List.of());

        // Duplicate call
        when(progressRepository.findByStudentIdAndStepId(1L, 1L)).thenReturn(Optional.of(existing));
        RoadmapResponse duplicate = roadmapService.markStepComplete("alice_dev", 1L);
        assertEquals(1, duplicate.getSummary().getCompletedSteps());
        verify(progressRepository, never()).saveAndFlush(any());

        // Concurrent insert race
        when(prerequisiteRepository.findAllByStepId(1L)).thenReturn(List.of());
        when(progressRepository.findByStudentIdAndStepId(1L, 1L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(progressRepository.saveAndFlush(any(StudentRoadmapProgress.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        RoadmapResponse raced = roadmapService.markStepComplete("alice_dev", 1L);
        assertEquals(1, raced.getSummary().getCompletedSteps());
    }

    @Test
    @DisplayName("Student isolation: unmarking and resetting affect only the authenticated student")
    void studentIsolationOnUnmarkAndReset() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("bob_dev")).thenReturn(Optional.of(bob));
        when(stepRepository.existsById(1L)).thenReturn(true);
        when(stepRepository.findAllByOrderByStepOrderAsc()).thenReturn(List.of(step1));
        when(prerequisiteRepository.findAll()).thenReturn(List.of());
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(List.of(p1));
        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(any())).thenReturn(List.of());
        when(progressRepository.findAllByStudentId(1L)).thenReturn(List.of());
        when(progressRepository.findAllByStudentId(2L)).thenReturn(List.of(new StudentRoadmapProgress(2L, 1L)));

        roadmapService.markStepIncomplete("alice_dev", 1L);
        roadmapService.resetProgress("alice_dev");

        verify(progressRepository).deleteByStudentIdAndStepId(1L, 1L);
        verify(progressRepository).deleteAllByStudentId(1L);
        verify(progressRepository, never()).deleteByStudentIdAndStepId(eq(2L), any());
        verify(progressRepository, never()).deleteAllByStudentId(2L);

        assertEquals(1, roadmapService.getProgressSummary("bob_dev").getCompletedSteps());
    }

    @Test
    @DisplayName("Rejects invalid step IDs, nonexistent steps, blank identity, and ADMIN role")
    void rejectsInvalidIdsAndUnauthorizedRoles() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));
        when(stepRepository.findById(999L)).thenReturn(Optional.empty());
        when(stepRepository.existsById(999L)).thenReturn(false);

        assertThrows(ValidationException.class, () -> roadmapService.markStepComplete("alice_dev", 0L));
        assertThrows(ValidationException.class, () -> roadmapService.markStepComplete("alice_dev", -4L));
        assertThrows(ValidationException.class, () -> roadmapService.markStepIncomplete("alice_dev", 0L));
        assertThrows(RoadmapStepNotFoundException.class, () -> roadmapService.markStepComplete("alice_dev", 999L));
        assertThrows(RoadmapStepNotFoundException.class, () -> roadmapService.markStepIncomplete("alice_dev", 999L));
        assertThrows(InvalidCredentialsException.class, () -> roadmapService.getRoadmap("  "));
        assertThrows(AccessDeniedException.class, () -> roadmapService.getRoadmap("admin_user"));
        assertThrows(AccessDeniedException.class, () -> roadmapService.resetProgress("admin_user"));
    }

    @Test
    @DisplayName("V10 migration seeds all 12 canonical topics with normalized FK/UNIQUE/CHECK constraints")
    void v10MigrationCoversAllCanonicalTopicsAndConstraints() throws IOException {
        try (var in = getClass().getClassLoader()
                .getResourceAsStream("db/migration/V10__create_dsa_roadmap_tables.sql")) {
            assertNotNull(in, "V10 migration file must be on classpath");
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(sql.contains("CREATE TABLE roadmap_steps"));
            assertTrue(sql.contains("CREATE TABLE roadmap_step_prerequisites"));
            assertTrue(sql.contains("CREATE TABLE student_roadmap_progress"));
            assertTrue(sql.contains("UNIQUE (student_id, step_id)"));
            assertTrue(sql.contains("CHECK (step_id <> prerequisite_step_id)"));
            assertTrue(sql.contains("ON DELETE CASCADE"));

            for (String topic : Problem.ALLOWED_TOPICS) {
                assertTrue(sql.contains("'" + topic + "'"), "Missing canonical topic in V10: " + topic);
            }
        }
    }

    private RoadmapStep buildStep(
            Long id, int order, int stageOrder, String stageTitle, String topic, String title, String level
    ) {
        RoadmapStep s = new RoadmapStep();
        s.setId(id);
        s.setStepOrder(order);
        s.setStageOrder(stageOrder);
        s.setStageTitle(stageTitle);
        s.setTopic(topic);
        s.setTitle(title);
        s.setDescription(title + " description.");
        s.setDifficultyStage(level);
        return s;
    }

    private Problem buildProblem(Long id, String title, String topic, ProblemDifficulty diff) {
        Problem p = new Problem();
        p.setId(id);
        p.setTitle(title);
        p.setTopic(topic);
        p.setDifficulty(diff);
        return p;
    }
}
