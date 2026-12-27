package com.codearena.service;

import com.codearena.dto.AchievementDto;
import com.codearena.dto.AchievementSummaryResponse;
import com.codearena.dto.AchievementsResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.RoadmapStep;
import com.codearena.entity.StudentRoadmapProgress;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.RoadmapStepRepository;
import com.codearena.repository.StudentRoadmapProgressRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AchievementServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProblemRepository problemRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private RoadmapStepRepository roadmapStepRepository;

    @Mock
    private StudentRoadmapProgressRepository roadmapProgressRepository;

    private AchievementService achievementService;
    private User alice;
    private List<Problem> catalog;
    private List<RoadmapStep> roadmapSteps;

    @BeforeEach
    void setUp() {
        achievementService = new AchievementService(
                userRepository,
                problemRepository,
                submissionRepository,
                roadmapStepRepository,
                roadmapProgressRepository
        );

        alice = new User();
        alice.setId(1L);
        alice.setUsername("alice_dev");
        alice.setEmail("alice@example.com");
        alice.setFullName("Alice Smith");
        alice.setRole("STUDENT");

        catalog = build25ProblemCatalog();
        roadmapSteps = build12RoadmapSteps();
    }

    @Test
    @DisplayName("Student with zero submissions and zero roadmap progress sees all 17 badges locked at 0 progress")
    void zeroSubmissionsAllLocked() {
        stubStudent(alice);
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(List.of());
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(List.of());
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of());

        AchievementsResponse response = achievementService.getAchievements("alice_dev");

        assertEquals(17, response.summary().totalBadges());
        assertEquals(0, response.summary().earnedBadges());
        assertEquals(17, response.summary().lockedBadges());
        assertEquals(0, response.summary().completionPercentage());
        assertTrue(response.earned().isEmpty());
        assertEquals(17, response.locked().size());
        assertEquals(5, response.summary().earnedByCategory().size());

        for (AchievementDto dto : response.achievements()) {
            assertFalse(dto.earned());
            assertEquals(0, dto.currentProgress());
            assertEquals(0, dto.progressPercentage());
            assertNull(dto.earnedAt());
        }
    }

    @Test
    @DisplayName("Duplicate accepted rows for same problem are counted once using earliest timestamp")
    void duplicateAcceptedSubmissionsCollapsed() {
        stubStudent(alice);
        LocalDateTime earliest = LocalDateTime.of(2026, 3, 10, 9, 0);
        LocalDateTime later = LocalDateTime.of(2026, 3, 12, 18, 0);
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(List.of(
                new Object[]{1L, Timestamp.valueOf(later)},
                new Object[]{1L, Timestamp.valueOf(earliest)}
        ));
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(List.of());
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of());

        Map<String, AchievementDto> byCode = mapByCode(achievementService.getAchievements("alice_dev"));

        AchievementDto firstSolve = byCode.get("FIRST_SOLVE");
        assertTrue(firstSolve.earned());
        assertEquals(1, firstSolve.currentProgress());
        assertEquals(earliest, firstSolve.earnedAt());

        AchievementDto solve10 = byCode.get("SOLVE_10");
        assertFalse(solve10.earned());
        assertEquals(1, solve10.currentProgress());
        assertEquals(10, solve10.progressPercentage());

        AchievementDto easy = byCode.get("EASY_SOLVER");
        assertTrue(easy.earned());
        assertEquals(earliest, easy.earnedAt());
        assertFalse(byCode.get("MEDIUM_SOLVER").earned());
        assertFalse(byCode.get("HARD_SOLVER").earned());
    }

    @Test
    @DisplayName("Solving 10 problems unlocks SOLVE_10 with exact 10th timestamp and leaves SOLVE_25 locked")
    void milestoneThresholdsAndDifficultyBadges() {
        stubStudent(alice);
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 10, 0);
        List<Object[]> rows = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            rows.add(new Object[]{(long) i, Timestamp.valueOf(base.plusDays(i - 1))});
        }
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(rows);
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(List.of());
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of());

        Map<String, AchievementDto> byCode = mapByCode(achievementService.getAchievements("alice_dev"));

        assertTrue(byCode.get("FIRST_SOLVE").earned());
        assertTrue(byCode.get("SOLVE_10").earned());
        assertEquals(base.plusDays(9), byCode.get("SOLVE_10").earnedAt());
        assertFalse(byCode.get("SOLVE_25").earned());
        assertEquals(10, byCode.get("SOLVE_25").currentProgress());
        assertEquals(40, byCode.get("SOLVE_25").progressPercentage());
        assertNull(byCode.get("SOLVE_25").earnedAt());

        assertTrue(byCode.get("EASY_SOLVER").earned());
        assertFalse(byCode.get("MEDIUM_SOLVER").earned());
        assertFalse(byCode.get("HARD_SOLVER").earned());
    }

    @Test
    @DisplayName("Solving all 25 catalog problems unlocks SOLVE_25, all difficulties, and TOPICS_12 while keeping 50/100 locked")
    void fullCatalogUnlocks25AndTopics12ButKeeps50And100Locked() {
        stubStudent(alice);
        LocalDateTime base = LocalDateTime.of(2026, 2, 1, 8, 0);
        List<Object[]> rows = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            rows.add(new Object[]{(long) i, Timestamp.valueOf(base.plusHours(i))});
        }
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(rows);
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(List.of());
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of());

        Map<String, AchievementDto> byCode = mapByCode(achievementService.getAchievements("alice_dev"));

        assertTrue(byCode.get("SOLVE_25").earned());
        assertFalse(byCode.get("SOLVE_50").earned());
        assertEquals(25, byCode.get("SOLVE_50").currentProgress());
        assertEquals(50, byCode.get("SOLVE_50").progressPercentage());
        assertFalse(byCode.get("SOLVE_100").earned());
        assertEquals(25, byCode.get("SOLVE_100").currentProgress());
        assertEquals(25, byCode.get("SOLVE_100").progressPercentage());

        assertTrue(byCode.get("EASY_SOLVER").earned());
        assertTrue(byCode.get("MEDIUM_SOLVER").earned());
        assertTrue(byCode.get("HARD_SOLVER").earned());

        assertTrue(byCode.get("TOPICS_3").earned());
        assertTrue(byCode.get("TOPICS_5").earned());
        assertTrue(byCode.get("TOPICS_12").earned());
    }

    @Test
    @DisplayName("Streak badges handle leap-year/year boundaries and preserve earned status after a gap")
    void streakBadgesAcrossLeapYearAndGaps() {
        stubStudent(alice);
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(List.of());
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);

        // 7-day streak spanning leap day 2024-02-29, followed by a break and 1 recent day
        List<Object> dates = new ArrayList<>();
        LocalDate start = LocalDate.of(2024, 2, 26);
        for (int i = 0; i < 7; i++) {
            dates.add(Date.valueOf(start.plusDays(i)));
        }
        dates.add(Date.valueOf(LocalDate.of(2024, 3, 20)));
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(dates);
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of());

        Map<String, AchievementDto> byCode = mapByCode(achievementService.getAchievements("alice_dev"));

        assertTrue(byCode.get("STREAK_3").earned());
        assertEquals(LocalDate.of(2024, 2, 28).atStartOfDay(), byCode.get("STREAK_3").earnedAt());
        assertTrue(byCode.get("STREAK_7").earned());
        assertEquals(LocalDate.of(2024, 3, 3).atStartOfDay(), byCode.get("STREAK_7").earnedAt());
        assertFalse(byCode.get("STREAK_30").earned());
        assertEquals(7, byCode.get("STREAK_30").currentProgress());
    }

    @Test
    @DisplayName("Roadmap achievements accurately detect first milestone, completed stage, and full roadmap")
    void roadmapAchievementThresholds() {
        stubStudent(alice);
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(List.of());
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(List.of());
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);

        // Complete all 3 steps of Stage 1 only
        LocalDateTime t1 = LocalDateTime.of(2026, 4, 1, 9, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 4, 2, 9, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 4, 3, 9, 0);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of(
                progress(1L, 1L, t1),
                progress(1L, 2L, t2),
                progress(1L, 3L, t3)
        ));

        Map<String, AchievementDto> partial = mapByCode(achievementService.getAchievements("alice_dev"));
        assertTrue(partial.get("ROADMAP_FIRST_MILESTONE").earned());
        assertEquals(t1, partial.get("ROADMAP_FIRST_MILESTONE").earnedAt());
        assertTrue(partial.get("ROADMAP_STAGE_COMPLETE").earned());
        assertEquals(t3, partial.get("ROADMAP_STAGE_COMPLETE").earnedAt());
        assertFalse(partial.get("ROADMAP_FULL_COMPLETE").earned());
        assertEquals(3, partial.get("ROADMAP_FULL_COMPLETE").currentProgress());
        assertEquals(12, partial.get("ROADMAP_FULL_COMPLETE").target());
        assertEquals(25, partial.get("ROADMAP_FULL_COMPLETE").progressPercentage());

        // Complete all 12 steps
        List<StudentRoadmapProgress> allProgress = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            allProgress.add(progress(1L, (long) i, t1.plusDays(i - 1)));
        }
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(allProgress);

        Map<String, AchievementDto> full = mapByCode(achievementService.getAchievements("alice_dev"));
        assertTrue(full.get("ROADMAP_FULL_COMPLETE").earned());
        assertEquals(t1.plusDays(11), full.get("ROADMAP_FULL_COMPLETE").earnedAt());
    }

    @Test
    @DisplayName("getSummary and getProgress stay consistent with getAchievements")
    void summaryAndProgressEndpointsMatchFullResponse() {
        stubStudent(alice);
        when(submissionRepository.findFirstAcceptedSubmissionByProblemForUser(1L)).thenReturn(
                List.<Object[]>of(new Object[]{1L, Timestamp.valueOf(LocalDateTime.of(2026, 5, 1, 10, 0))})
        );
        when(problemRepository.findAllByOrderByIdAsc()).thenReturn(catalog);
        when(submissionRepository.findDistinctCompletedActivityDatesByUserId(1L)).thenReturn(List.of());
        when(roadmapStepRepository.findAllByOrderByStepOrderAsc()).thenReturn(roadmapSteps);
        when(roadmapProgressRepository.findAllByStudentId(1L)).thenReturn(List.of());

        AchievementSummaryResponse summary = achievementService.getSummary("alice_dev");
        List<AchievementDto> progress = achievementService.getProgress("alice_dev");

        assertEquals(17, summary.totalBadges());
        assertEquals(2, summary.earnedBadges()); // FIRST_SOLVE + EASY_SOLVER
        assertEquals(15, summary.lockedBadges());
        assertEquals(1, summary.earnedByCategory().get(AchievementService.CATEGORY_MILESTONES));
        assertEquals(1, summary.earnedByCategory().get(AchievementService.CATEGORY_DIFFICULTY));
        assertEquals(0, summary.earnedByCategory().get(AchievementService.CATEGORY_CONSISTENCY));
        assertEquals(17, progress.size());
    }

    @Test
    @DisplayName("Blank username throws InvalidCredentialsException and ADMIN user throws AccessDeniedException")
    void authorizationGuardsEnforced() {
        assertThrows(InvalidCredentialsException.class, () -> achievementService.getAchievements("   "));

        User admin = new User();
        admin.setId(99L);
        admin.setUsername("admin_user");
        admin.setRole("ADMIN");
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));

        assertThrows(AccessDeniedException.class, () -> achievementService.getAchievements("admin_user"));
        assertThrows(AccessDeniedException.class, () -> achievementService.getSummary("admin_user"));
        assertThrows(AccessDeniedException.class, () -> achievementService.getProgress("admin_user"));
    }

    private void stubStudent(User user) {
        when(userRepository.findByUsernameIgnoreCase(user.getUsername())).thenReturn(Optional.of(user));
    }

    private static Map<String, AchievementDto> mapByCode(AchievementsResponse response) {
        return response.achievements().stream()
                .collect(Collectors.toMap(AchievementDto::code, Function.identity()));
    }

    private static StudentRoadmapProgress progress(Long studentId, Long stepId, LocalDateTime completedAt) {
        StudentRoadmapProgress row = new StudentRoadmapProgress(studentId, stepId);
        row.setCompletedAt(completedAt);
        return row;
    }

    private static List<Problem> build25ProblemCatalog() {
        List<String> topics = Problem.ALLOWED_TOPICS;
        List<Problem> list = new ArrayList<>(25);
        for (int i = 1; i <= 25; i++) {
            Problem p = new Problem();
            p.setId((long) i);
            p.setTitle("Problem " + i);
            p.setTopic(topics.get((i - 1) % topics.size()));
            if (i <= 10) {
                p.setDifficulty(ProblemDifficulty.EASY);
            } else if (i <= 20) {
                p.setDifficulty(ProblemDifficulty.MEDIUM);
            } else {
                p.setDifficulty(ProblemDifficulty.HARD);
            }
            list.add(p);
        }
        return list;
    }

    private static List<RoadmapStep> build12RoadmapSteps() {
        List<RoadmapStep> steps = new ArrayList<>(12);
        for (int i = 1; i <= 12; i++) {
            RoadmapStep step = new RoadmapStep();
            step.setId((long) i);
            step.setStepOrder(i);
            step.setStageOrder(((i - 1) / 3) + 1);
            step.setStageTitle("Stage " + (((i - 1) / 3) + 1));
            step.setTopic(Problem.ALLOWED_TOPICS.get(i - 1));
            step.setTitle("Step " + i);
            step.setDescription("Description " + i);
            step.setDifficultyStage("EASY");
            steps.add(step);
        }
        return steps;
    }
}
