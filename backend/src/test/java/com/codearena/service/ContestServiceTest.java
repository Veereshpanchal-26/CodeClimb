package com.codearena.service;

import com.codearena.dto.ContestDetailDto;
import com.codearena.dto.ContestLeaderboardResponse;
import com.codearena.dto.ContestRequest;
import com.codearena.dto.ContestSubmitRequest;
import com.codearena.dto.ContestSubmitResponse;
import com.codearena.dto.SubmissionRequest;
import com.codearena.dto.SubmissionResponse;
import com.codearena.entity.Contest;
import com.codearena.entity.ContestAdminStatus;
import com.codearena.entity.ContestProblem;
import com.codearena.entity.ContestRegistration;
import com.codearena.entity.ContestScoringMode;
import com.codearena.entity.ContestStatus;
import com.codearena.entity.ContestSubmission;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.User;
import com.codearena.exception.ConflictException;
import com.codearena.exception.ContestNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ContestProblemRepository;
import com.codearena.repository.ContestRegistrationRepository;
import com.codearena.repository.ContestRepository;
import com.codearena.repository.ContestSubmissionRepository;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContestServiceTest {

    @Mock private ContestRepository contestRepository;
    @Mock private ContestProblemRepository contestProblemRepository;
    @Mock private ContestRegistrationRepository contestRegistrationRepository;
    @Mock private ContestSubmissionRepository contestSubmissionRepository;
    @Mock private ProblemRepository problemRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private UserRepository userRepository;
    @Mock private SubmissionService submissionService;

    private ContestService contestService;
    private User admin;
    private User alice;
    private User bob;
    private Problem p1;
    private Problem p2;

    @BeforeEach
    void setUp() {
        contestService = new ContestService(
                contestRepository,
                contestProblemRepository,
                contestRegistrationRepository,
                contestSubmissionRepository,
                problemRepository,
                submissionRepository,
                userRepository,
                submissionService
        );

        admin = user(1L, "admin_user", "Admin User", "ADMIN");
        alice = user(2L, "alice_dev", "Alice Smith", "STUDENT");
        bob = user(3L, "bob_dev", "Bob Jones", "STUDENT");

        p1 = problem(1L, "Two Sum", ProblemDifficulty.EASY, "Hashing");
        p2 = problem(2L, "Merge Intervals", ProblemDifficulty.MEDIUM, "Sorting");
    }

    @Test
    @DisplayName("resolveStatus determines all 5 lifecycle states deterministically from UTC timestamps")
    void resolveAllFiveLifecycleStates() {
        Instant now = Instant.parse("2026-12-28T12:00:00Z");
        Contest c = new Contest();
        c.setStartTime(LocalDateTime.ofInstant(now.plus(1, ChronoUnit.HOURS), ZoneOffset.UTC));
        c.setEndTime(LocalDateTime.ofInstant(now.plus(3, ChronoUnit.HOURS), ZoneOffset.UTC));

        c.setAdminStatus(ContestAdminStatus.DRAFT);
        assertEquals(ContestStatus.DRAFT, ContestService.resolveStatus(c, now));

        c.setAdminStatus(ContestAdminStatus.CANCELLED);
        assertEquals(ContestStatus.CANCELLED, ContestService.resolveStatus(c, now));

        c.setAdminStatus(ContestAdminStatus.PUBLISHED);
        assertEquals(ContestStatus.UPCOMING, ContestService.resolveStatus(c, now));

        c.setStartTime(LocalDateTime.ofInstant(now.minus(30, ChronoUnit.MINUTES), ZoneOffset.UTC));
        c.setEndTime(LocalDateTime.ofInstant(now.plus(90, ChronoUnit.MINUTES), ZoneOffset.UTC));
        assertEquals(ContestStatus.ONGOING, ContestService.resolveStatus(c, now));

        c.setEndTime(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        assertEquals(ContestStatus.COMPLETED, ContestService.resolveStatus(c, now));
    }

    @Test
    @DisplayName("Admin contest creation validates end > start, duration match, duplicates, and scoring mode")
    void adminValidationRejectsInvalidConfigs() {
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));
        Instant start = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
        Instant end = start.plus(90, ChronoUnit.MINUTES);

        // End before start
        assertThrows(ValidationException.class, () -> contestService.createContest(
                new ContestRequest("Bad", "Desc", null, end, start, 90, "POINTS", 10,
                        List.of(new ContestRequest.ContestProblemItemRequest(1L, 1, 100))),
                "admin_user"));

        // Duration mismatch
        assertThrows(ValidationException.class, () -> contestService.createContest(
                new ContestRequest("Bad", "Desc", null, start, end, 60, "POINTS", 10,
                        List.of(new ContestRequest.ContestProblemItemRequest(1L, 1, 100))),
                "admin_user"));

        // Invalid scoring mode
        assertThrows(ValidationException.class, () -> contestService.createContest(
                new ContestRequest("Bad", "Desc", null, start, end, 90, "INVALID", 10,
                        List.of(new ContestRequest.ContestProblemItemRequest(1L, 1, 100))),
                "admin_user"));

        // Duplicate problem ID
        assertThrows(ValidationException.class, () -> contestService.createContest(
                new ContestRequest("Bad", "Desc", null, start, end, 90, "POINTS", 10,
                        List.of(
                                new ContestRequest.ContestProblemItemRequest(1L, 1, 100),
                                new ContestRequest.ContestProblemItemRequest(1L, 2, 200)
                        )),
                "admin_user"));
    }

    @Test
    @DisplayName("Admin cannot edit an ONGOING contest or cancel a COMPLETED contest")
    void adminLifecycleTransitionGuards() {
        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));
        Instant now = Instant.now();

        Contest ongoing = contest(10L, ContestAdminStatus.PUBLISHED, now.minus(10, ChronoUnit.MINUTES), now.plus(50, ChronoUnit.MINUTES));
        when(contestRepository.findById(10L)).thenReturn(Optional.of(ongoing));

        ContestRequest req = new ContestRequest("Edit", "Desc", null,
                now.plus(1, ChronoUnit.HOURS), now.plus(2, ChronoUnit.HOURS), 60, "POINTS", 10,
                List.of(new ContestRequest.ContestProblemItemRequest(1L, 1, 100)));
        assertThrows(ConflictException.class, () -> contestService.updateContest(10L, req, "admin_user"));

        Contest completed = contest(11L, ContestAdminStatus.PUBLISHED, now.minus(3, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS));
        when(contestRepository.findById(11L)).thenReturn(Optional.of(completed));
        assertThrows(ConflictException.class, () -> contestService.cancelContest(11L, "admin_user"));
        assertThrows(ConflictException.class, () -> contestService.updateContest(11L, req, "admin_user"));

        Contest cancelled = contest(12L, ContestAdminStatus.CANCELLED, now.plus(1, ChronoUnit.HOURS), now.plus(3, ChronoUnit.HOURS));
        when(contestRepository.findById(12L)).thenReturn(Optional.of(cancelled));
        assertThrows(ConflictException.class, () -> contestService.updateContest(12L, req, "admin_user"));
    }

    @Test
    @DisplayName("Admin successfully edits a DRAFT contest and flushes problem deletions before reinserting")
    void adminEditDraftContestFlushesBeforeReinsert() throws Exception {
        var deleteMethod = ContestProblemRepository.class.getMethod("deleteAllByContestId", Long.class);
        Modifying modifying = deleteMethod.getAnnotation(Modifying.class);
        Query query = deleteMethod.getAnnotation(Query.class);
        assertNotNull(modifying, "deleteAllByContestId must use @Modifying");
        assertTrue(modifying.flushAutomatically(), "deleteAllByContestId must flush automatically before insert");
        assertNotNull(query, "deleteAllByContestId must use explicit bulk JPQL DELETE");
        assertTrue(query.value().toUpperCase().startsWith("DELETE FROM CONTESTPROBLEM"));

        when(userRepository.findByUsernameIgnoreCase("admin_user")).thenReturn(Optional.of(admin));
        Instant newStart = Instant.now().plus(3, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MINUTES);
        Instant newEnd = newStart.plus(90, ChronoUnit.MINUTES);
        Contest draft = contest(30L, ContestAdminStatus.DRAFT, newStart.minus(1, ChronoUnit.HOURS), newEnd.minus(1, ChronoUnit.HOURS));

        when(contestRepository.findById(30L)).thenReturn(Optional.of(draft));
        when(problemRepository.findAllById(Set.of(1L, 2L))).thenReturn(List.of(p1, p2));
        when(contestRepository.save(any(Contest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(contestProblemRepository.findAllByContestIdOrderBySortOrderAscIdAsc(30L)).thenReturn(List.of(
                new ContestProblem(30L, 1L, 1, 150),
                new ContestProblem(30L, 2L, 2, 250)
        ));
        when(contestRegistrationRepository.countByContestId(30L)).thenReturn(0L);
        when(contestSubmissionRepository.countByContestId(30L)).thenReturn(0L);

        ContestRequest editReq = new ContestRequest(
                "Updated Weekly Contest",
                "Updated description",
                "Updated rules: no plagiarism",
                newStart,
                newEnd,
                90,
                "BINARY",
                15,
                List.of(
                        new ContestRequest.ContestProblemItemRequest(1L, 1, 150),
                        new ContestRequest.ContestProblemItemRequest(2L, 2, 250)
                )
        );

        ContestDetailDto updated = contestService.updateContest(30L, editReq, "admin_user");

        assertEquals("Updated Weekly Contest", updated.title());
        assertEquals("Updated description", updated.description());
        assertEquals("Updated rules: no plagiarism", updated.rules());
        assertEquals(newStart, updated.startTime());
        assertEquals(newEnd, updated.endTime());
        assertEquals(90, updated.durationMinutes());
        assertEquals("BINARY", updated.scoringMode());
        assertEquals(15, updated.penaltyMinutes());
        assertEquals("DRAFT", updated.status());
        assertEquals(2, updated.problems().size());

        // Enforce strict SQL execution order: DELETE -> FLUSH -> INSERT
        InOrder inOrder = inOrder(contestProblemRepository);
        inOrder.verify(contestProblemRepository).deleteAllByContestId(30L);
        inOrder.verify(contestProblemRepository).flush();
        inOrder.verify(contestProblemRepository).saveAll(any());
    }

    @Test
    @DisplayName("Students cannot see DRAFT contests and UPCOMING contests hide problem list")
    void studentVisibilityAndAntiSpoiler() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        Instant now = Instant.now();

        Contest draft = contest(5L, ContestAdminStatus.DRAFT, now.plus(1, ChronoUnit.DAYS), now.plus(1, ChronoUnit.DAYS).plus(2, ChronoUnit.HOURS));
        when(contestRepository.findById(5L)).thenReturn(Optional.of(draft));
        assertThrows(ContestNotFoundException.class, () -> contestService.getStudentContestDetail(5L, "alice_dev"));

        Contest upcoming = contest(6L, ContestAdminStatus.PUBLISHED, now.plus(1, ChronoUnit.DAYS), now.plus(1, ChronoUnit.DAYS).plus(2, ChronoUnit.HOURS));
        when(contestRepository.findById(6L)).thenReturn(Optional.of(upcoming));
        when(contestProblemRepository.findAllByContestIdOrderBySortOrderAscIdAsc(6L)).thenReturn(List.of(new ContestProblem(6L, 1L, 1, 100)));
        when(contestRegistrationRepository.countByContestId(6L)).thenReturn(1L);
        when(contestSubmissionRepository.countByContestId(6L)).thenReturn(0L);
        when(contestRegistrationRepository.existsByContestIdAndStudentId(6L, 2L)).thenReturn(true);

        ContestDetailDto detail = contestService.getStudentContestDetail(6L, "alice_dev");
        assertEquals("UPCOMING", detail.status());
        assertTrue(detail.registered());
        assertFalse(detail.problemsVisible());
        assertFalse(detail.canSubmit());
        assertTrue(detail.problems().isEmpty());
    }

    @Test
    @DisplayName("Submitting requires ONGOING status, registration, and problem membership, then delegates to SubmissionService")
    void contestSubmissionEnforcementAndDelegation() {
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        Instant now = Instant.now();
        Contest ongoing = contest(7L, ContestAdminStatus.PUBLISHED, now.minus(15, ChronoUnit.MINUTES), now.plus(45, ChronoUnit.MINUTES));
        ongoing.setScoringMode(ContestScoringMode.POINTS);
        when(contestRepository.findById(7L)).thenReturn(Optional.of(ongoing));

        ContestSubmitRequest submitReq = new ContestSubmitRequest(1L, "java", "class Solution {}");

        // Unregistered student rejected with 403
        when(contestRegistrationRepository.existsByContestIdAndStudentId(7L, 2L)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> contestService.submitContestSolution(7L, submitReq, "alice_dev"));
        verifyNoInteractions(submissionService);

        // Registered student submits non-contest problem -> ValidationException
        when(contestRegistrationRepository.existsByContestIdAndStudentId(7L, 2L)).thenReturn(true);
        when(contestProblemRepository.findByContestIdAndProblemId(7L, 1L)).thenReturn(Optional.empty());
        assertThrows(ValidationException.class, () -> contestService.submitContestSolution(7L, submitReq, "alice_dev"));
        verifyNoInteractions(submissionService);

        // Registered student submits valid contest problem -> delegates via submitForContest & awards configured points
        when(contestProblemRepository.findByContestIdAndProblemId(7L, 1L))
                .thenReturn(Optional.of(new ContestProblem(7L, 1L, 1, 250)));
        SubmissionResponse sr = new SubmissionResponse();
        sr.setId(99L);
        sr.setStatus("ACCEPTED");
        when(submissionService.submitForContest(any(SubmissionRequest.class), eq("alice_dev"), any())).thenReturn(sr);

        ContestSubmitResponse result = contestService.submitContestSolution(7L, submitReq, "alice_dev");
        assertEquals(250, result.pointsAwarded());
        assertEquals(99L, result.submission().getId());

        ArgumentCaptor<ContestSubmission> captor = ArgumentCaptor.forClass(ContestSubmission.class);
        verify(contestSubmissionRepository).save(captor.capture());
        assertEquals("ACCEPTED", captor.getValue().getVerdict());
        assertEquals(250, captor.getValue().getPointsAwarded());
    }

    @Test
    @DisplayName("Leaderboard ranks deterministically by score, solvedCount, penalty (wrong attempts before AC only), and tie-breaks")
    void leaderboardRankingAndPenaltyCalculation() {
        Instant start = Instant.parse("2026-12-28T10:00:00Z");
        Instant end = Instant.parse("2026-12-28T12:00:00Z");
        Contest contest = contest(20L, ContestAdminStatus.PUBLISHED, start, end);
        contest.setScoringMode(ContestScoringMode.POINTS);
        contest.setPenaltyMinutes(10);

        when(contestProblemRepository.findAllByContestIdOrderBySortOrderAscIdAsc(20L)).thenReturn(List.of(
                new ContestProblem(20L, 1L, 1, 100),
                new ContestProblem(20L, 2L, 2, 200)
        ));
        when(contestRegistrationRepository.findAllByContestIdOrderByRegisteredAtAscIdAsc(20L)).thenReturn(List.of(
                new ContestRegistration(20L, 2L),
                new ContestRegistration(20L, 3L)
        ));
        when(userRepository.findAllById(Set.of(2L, 3L))).thenReturn(List.of(alice, bob));

        // Alice: 1 WA then AC on p1 at +20m (penalty = 20 + 10 = 30), then another WA after AC (ignored)
        // Bob: AC on p1 at +15m with 0 WA (penalty = 15) -> Bob ranks #1 over Alice on tie-break!
        ContestSubmission a1 = sub(20L, 2L, 1L, "WRONG_ANSWER", 0, start.plus(10, ChronoUnit.MINUTES));
        ContestSubmission a2 = sub(20L, 2L, 1L, "ACCEPTED", 100, start.plus(20, ChronoUnit.MINUTES));
        ContestSubmission a3 = sub(20L, 2L, 1L, "WRONG_ANSWER", 0, start.plus(25, ChronoUnit.MINUTES));
        ContestSubmission b1 = sub(20L, 3L, 1L, "ACCEPTED", 100, start.plus(15, ChronoUnit.MINUTES));

        when(contestSubmissionRepository.findAllByContestIdOrderBySubmittedAtAscIdAsc(20L))
                .thenReturn(List.of(a1, b1, a2, a3));

        ContestLeaderboardResponse lb = contestService.buildLeaderboard(contest, start.plus(60, ChronoUnit.MINUTES), 2L);
        assertEquals(2, lb.entries().size());
        assertEquals("bob_dev", lb.entries().get(0).username());
        assertEquals(1, lb.entries().get(0).rank());
        assertEquals(100, lb.entries().get(0).score());
        assertEquals(15L, lb.entries().get(0).penaltyMinutes());
        assertFalse(lb.entries().get(0).currentUser());

        assertEquals("alice_dev", lb.entries().get(1).username());
        assertEquals(2, lb.entries().get(1).rank());
        assertEquals(100, lb.entries().get(1).score());
        assertEquals(30L, lb.entries().get(1).penaltyMinutes());
        assertTrue(lb.entries().get(1).currentUser());
    }

    private static User user(Long id, String username, String fullName, String role) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setFullName(fullName);
        u.setEmail(username + "@example.com");
        u.setRole(role);
        return u;
    }

    private static Problem problem(Long id, String title, ProblemDifficulty diff, String topic) {
        Problem p = new Problem();
        p.setId(id);
        p.setTitle(title);
        p.setDifficulty(diff);
        p.setTopic(topic);
        return p;
    }

    private static Contest contest(Long id, ContestAdminStatus adminStatus, Instant start, Instant end) {
        Contest c = new Contest();
        c.setId(id);
        c.setTitle("Contest " + id);
        c.setDescription("Description");
        c.setAdminStatus(adminStatus);
        c.setStartTime(LocalDateTime.ofInstant(start, ZoneOffset.UTC));
        c.setEndTime(LocalDateTime.ofInstant(end, ZoneOffset.UTC));
        c.setDurationMinutes(120);
        c.setScoringMode(ContestScoringMode.POINTS);
        c.setPenaltyMinutes(10);
        c.setCreatedBy(1L);
        return c;
    }

    private static ContestSubmission sub(Long contestId, Long studentId, Long problemId, String verdict, int points, Instant at) {
        ContestSubmission s = new ContestSubmission();
        s.setContestId(contestId);
        s.setStudentId(studentId);
        s.setProblemId(problemId);
        s.setVerdict(verdict);
        s.setPointsAwarded(points);
        s.setSubmittedAt(LocalDateTime.ofInstant(at, ZoneOffset.UTC));
        return s;
    }
}
