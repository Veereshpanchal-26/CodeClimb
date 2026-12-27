package com.codearena.service;

import com.codearena.dto.CodeExecutionRequest;
import com.codearena.dto.CodeExecutionResponse;
import com.codearena.dto.ContestLeaderboardResponse;
import com.codearena.dto.ContestSubmitRequest;
import com.codearena.dto.ContestSubmitResponse;
import com.codearena.dto.SubmissionRequest;
import com.codearena.dto.SubmissionResponse;
import com.codearena.entity.Contest;
import com.codearena.entity.ContestAdminStatus;
import com.codearena.entity.ContestProblem;
import com.codearena.entity.ContestRegistration;
import com.codearena.entity.ContestScoringMode;
import com.codearena.entity.ContestSubmission;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.Submission;
import com.codearena.entity.TestCase;
import com.codearena.entity.User;
import com.codearena.repository.ContestProblemRepository;
import com.codearena.repository.ContestRegistrationRepository;
import com.codearena.repository.ContestRepository;
import com.codearena.repository.ContestSubmissionRepository;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.TestCaseRepository;
import com.codearena.repository.UserRepository;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Query;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContestSubmissionIsolationTest {

    @Mock private UserRepository userRepository;
    @Mock private ProblemRepository problemRepository;
    @Mock private TestCaseRepository testCaseRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private CodeExecutionService codeExecutionService;
    @Mock private ContestRepository contestRepository;
    @Mock private ContestProblemRepository contestProblemRepository;
    @Mock private ContestRegistrationRepository contestRegistrationRepository;
    @Mock private ContestSubmissionRepository contestSubmissionRepository;

    private SubmissionService realSubmissionService;
    private ContestService contestService;
    private User alice;
    private Problem problem1;

    @BeforeEach
    void setUp() {
        realSubmissionService = new SubmissionService(
                userRepository,
                problemRepository,
                testCaseRepository,
                submissionRepository,
                codeExecutionService
        );
        contestService = new ContestService(
                contestRepository,
                contestProblemRepository,
                contestRegistrationRepository,
                contestSubmissionRepository,
                problemRepository,
                submissionRepository,
                userRepository,
                realSubmissionService
        );

        alice = new User();
        alice.setId(2L);
        alice.setUsername("alice_dev");
        alice.setFullName("Alice Smith");
        alice.setRole("STUDENT");

        problem1 = new Problem();
        problem1.setId(10L);
        problem1.setTitle("Two Sum");
        problem1.setDifficulty(ProblemDifficulty.EASY);
        problem1.setTopic("Hashing");
    }

    @Test
    @DisplayName("Every practice query in SubmissionRepository excludes contest_submissions via NOT EXISTS")
    void allPracticeRepositoryQueriesExcludeContestSubmissions() throws Exception {
        List<MethodSpec> practiceMethods = List.of(
                new MethodSpec("findAllByUserIdOrderBySubmittedAtDescIdDesc", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("countByUserId", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("countByUserIdAndStatus", new Class<?>[]{Long.class, String.class}, "ContestSubmission"),
                new MethodSpec("countDistinctSolvedProblemIdsByUserId", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("findDistinctSolvedProblemIdsByUserId", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("countOtherErrorsByUserId", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("findTop5ByUserIdOrderBySubmittedAtDescIdDesc", new Class<?>[]{Long.class}, "contest_submissions"),
                new MethodSpec("findSubmissionDatesByUserId", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("findProblemIdAndStatusByUserId", new Class<?>[]{Long.class}, "ContestSubmission"),
                new MethodSpec("aggregateDailyActivityByUserIdAndDateRange", new Class<?>[]{Long.class, LocalDateTime.class, LocalDateTime.class}, "contest_submissions"),
                new MethodSpec("findDistinctCompletedActivityDatesByUserId", new Class<?>[]{Long.class}, "contest_submissions"),
                new MethodSpec("aggregateStudentLeaderboardRows", new Class<?>[]{}, "contest_submissions"),
                new MethodSpec("findFirstAcceptedSubmissionByProblemForUser", new Class<?>[]{Long.class}, "contest_submissions")
        );

        for (MethodSpec spec : practiceMethods) {
            Method method = SubmissionRepository.class.getMethod(spec.name(), spec.params());
            Query query = method.getAnnotation(Query.class);
            assertNotNull(query, "Expected @Query exclusion on " + spec.name());
            String sql = query.value().toLowerCase();
            assertTrue(sql.contains("not exists"), "Missing NOT EXISTS guard on " + spec.name());
            assertTrue(
                    query.value().contains(spec.expectedTableToken()),
                    "Expected " + spec.expectedTableToken() + " reference in " + spec.name()
            );
        }
    }

    @Test
    @DisplayName("Contest submission links contest_submissions on PENDING BEFORE execution and updates the SAME row on finish (no leak, no double-count)")
    void contestSubmissionLinksBeforeExecutionAndUpdatesInPlace() {
        Instant now = Instant.now();
        Contest contest = new Contest();
        contest.setId(50L);
        contest.setTitle("Live Contest");
        contest.setDescription("Desc");
        contest.setAdminStatus(ContestAdminStatus.PUBLISHED);
        contest.setStartTime(LocalDateTime.ofInstant(now.minus(10, ChronoUnit.MINUTES), ZoneOffset.UTC));
        contest.setEndTime(LocalDateTime.ofInstant(now.plus(50, ChronoUnit.MINUTES), ZoneOffset.UTC));
        contest.setDurationMinutes(60);
        contest.setScoringMode(ContestScoringMode.POINTS);
        contest.setPenaltyMinutes(10);

        TestCase tc = new TestCase();
        tc.setInputData("1 2");
        tc.setExpectedOutput("3");

        AtomicLong idGen = new AtomicLong(500L);
        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(contestRepository.findById(50L)).thenReturn(Optional.of(contest));
        when(contestRegistrationRepository.existsByContestIdAndStudentId(50L, 2L)).thenReturn(true);
        when(contestProblemRepository.findByContestIdAndProblemId(50L, 10L))
                .thenReturn(Optional.of(new ContestProblem(50L, 10L, 1, 300)));
        when(problemRepository.findById(10L)).thenReturn(Optional.of(problem1));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(10L)).thenReturn(List.of(tc));

        when(submissionRepository.save(any(Submission.class))).thenAnswer(inv -> {
            Submission s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(idGen.getAndIncrement());
            }
            return s;
        });

        ContestSubmission storedLink = new ContestSubmission();
        when(contestSubmissionRepository.save(any(ContestSubmission.class))).thenAnswer(inv -> {
            ContestSubmission cs = inv.getArgument(0);
            // Verify PENDING link is already saved BEFORE hosted execution runs
            if ("PENDING".equals(cs.getVerdict())) {
                storedLink.setId(1L);
                storedLink.setContestId(cs.getContestId());
                storedLink.setStudentId(cs.getStudentId());
                storedLink.setProblemId(cs.getProblemId());
                storedLink.setSubmissionId(cs.getSubmissionId());
                storedLink.setVerdict(cs.getVerdict());
                storedLink.setPointsAwarded(cs.getPointsAwarded());
                storedLink.setSubmittedAt(cs.getSubmittedAt());
                return storedLink;
            }
            return cs;
        });

        when(codeExecutionService.execute(any(CodeExecutionRequest.class))).thenAnswer(inv -> {
            // Assert contest_submissions link ALREADY exists when execution runs!
            assertEquals(500L, storedLink.getSubmissionId());
            assertEquals("PENDING", storedLink.getVerdict());
            assertEquals(0, storedLink.getPointsAwarded());

            CodeExecutionResponse exec = new CodeExecutionResponse();
            exec.setStatus("SUCCESS");
            exec.setStdout("3");
            exec.setTime("0.01");
            exec.setMemory(1024);
            return exec;
        });

        ContestSubmitResponse response = contestService.submitContestSolution(
                50L,
                new ContestSubmitRequest(10L, "java", "class Solution {}"),
                "alice_dev"
        );

        assertEquals(300, response.pointsAwarded());
        assertEquals("ACCEPTED", response.submission().getStatus());

        // Saved twice: once initial PENDING link, once final ACCEPTED update on the SAME row ID (1L)
        ArgumentCaptor<ContestSubmission> captor = ArgumentCaptor.forClass(ContestSubmission.class);
        verify(contestSubmissionRepository, times(2)).save(captor.capture());
        List<ContestSubmission> saves = captor.getAllValues();
        assertEquals("PENDING", saves.get(0).getVerdict());
        assertEquals(500L, saves.get(0).getSubmissionId());
        assertEquals(1L, saves.get(1).getId()); // same row updated, NOT duplicated!
        assertEquals("ACCEPTED", saves.get(1).getVerdict());
        assertEquals(300, saves.get(1).getPointsAwarded());
    }

    @Test
    @DisplayName("Ordinary practice submission does not create any contest_submissions row")
    void ordinaryPracticeSubmissionStaysUntagged() {
        TestCase tc = new TestCase();
        tc.setInputData("1 2");
        tc.setExpectedOutput("3");

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(10L)).thenReturn(Optional.of(problem1));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(10L)).thenReturn(List.of(tc));
        when(submissionRepository.save(any(Submission.class))).thenAnswer(inv -> {
            Submission s = inv.getArgument(0);
            if (s.getId() == null) s.setId(777L);
            return s;
        });
        CodeExecutionResponse exec = new CodeExecutionResponse();
        exec.setStatus("SUCCESS");
        exec.setStdout("3");
        when(codeExecutionService.execute(any(CodeExecutionRequest.class))).thenReturn(exec);

        SubmissionRequest req = new SubmissionRequest();
        req.setProblemId(10L);
        req.setLanguage("java");
        req.setSourceCode("class Solution {}");

        SubmissionResponse resp = realSubmissionService.submit(req, "alice_dev");
        assertEquals("ACCEPTED", resp.getStatus());
        verifyNoInteractions(contestSubmissionRepository);
    }

    @Test
    @DisplayName("Duplicate ACCEPTED contest submissions for the same problem are never double-counted in contest score")
    void duplicateAcceptedContestSubmissionsNotDoubleCounted() {
        Instant start = Instant.parse("2026-12-28T10:00:00Z");
        Contest contest = new Contest();
        contest.setId(60L);
        contest.setTitle("Tie Check");
        contest.setAdminStatus(ContestAdminStatus.PUBLISHED);
        contest.setStartTime(LocalDateTime.ofInstant(start, ZoneOffset.UTC));
        contest.setEndTime(LocalDateTime.ofInstant(start.plus(2, ChronoUnit.HOURS), ZoneOffset.UTC));
        contest.setDurationMinutes(120);
        contest.setScoringMode(ContestScoringMode.POINTS);
        contest.setPenaltyMinutes(10);

        ContestSubmission firstAc = new ContestSubmission();
        firstAc.setContestId(60L);
        firstAc.setStudentId(2L);
        firstAc.setProblemId(10L);
        firstAc.setSubmissionId(1L);
        firstAc.setVerdict("ACCEPTED");
        firstAc.setPointsAwarded(200);
        firstAc.setSubmittedAt(LocalDateTime.ofInstant(start.plus(10, ChronoUnit.MINUTES), ZoneOffset.UTC));

        ContestSubmission secondAc = new ContestSubmission();
        secondAc.setContestId(60L);
        secondAc.setStudentId(2L);
        secondAc.setProblemId(10L);
        secondAc.setSubmissionId(2L);
        secondAc.setVerdict("ACCEPTED");
        secondAc.setPointsAwarded(200);
        secondAc.setSubmittedAt(LocalDateTime.ofInstant(start.plus(25, ChronoUnit.MINUTES), ZoneOffset.UTC));

        when(contestProblemRepository.findAllByContestIdOrderBySortOrderAscIdAsc(60L))
                .thenReturn(List.of(new ContestProblem(60L, 10L, 1, 200)));
        when(contestRegistrationRepository.findAllByContestIdOrderByRegisteredAtAscIdAsc(60L))
                .thenReturn(List.of(new ContestRegistration(60L, 2L)));
        when(contestSubmissionRepository.findAllByContestIdOrderBySubmittedAtAscIdAsc(60L))
                .thenReturn(List.of(firstAc, secondAc));
        when(userRepository.findAllById(Set.of(2L))).thenReturn(List.of(alice));

        ContestLeaderboardResponse lb = contestService.buildLeaderboard(contest, start.plus(60, ChronoUnit.MINUTES), 2L);
        assertEquals(1, lb.entries().size());
        assertEquals(200, lb.entries().get(0).score(), "Score must NOT double-count duplicate AC");
        assertEquals(1, lb.entries().get(0).solvedCount());
        assertEquals(10L, lb.entries().get(0).penaltyMinutes(), "Penalty must use earliest AC timestamp");
    }

    @Test
    @DisplayName("submitForContest callback is invoked with saved PENDING submission before execution begins")
    void submitForContestInvokesCallbackWithPendingId() {
        TestCase tc = new TestCase();
        tc.setInputData("");
        tc.setExpectedOutput("hi");

        when(userRepository.findByUsernameIgnoreCase("alice_dev")).thenReturn(Optional.of(alice));
        when(problemRepository.findById(10L)).thenReturn(Optional.of(problem1));
        when(testCaseRepository.findAllByProblemIdOrderBySortOrderAscIdAsc(10L)).thenReturn(List.of(tc));
        when(submissionRepository.save(any(Submission.class))).thenAnswer(inv -> {
            Submission s = inv.getArgument(0);
            if (s.getId() == null) s.setId(888L);
            return s;
        });

        boolean[] callbackCalled = {false};
        Consumer<Submission> cb = s -> {
            assertEquals(888L, s.getId());
            assertEquals("PENDING", s.getStatus());
            callbackCalled[0] = true;
        };
        CodeExecutionResponse exec = new CodeExecutionResponse();
        exec.setStatus("SUCCESS");
        exec.setStdout("hi");
        when(codeExecutionService.execute(any(CodeExecutionRequest.class))).thenAnswer(inv -> {
            assertTrue(callbackCalled[0], "Callback must run BEFORE hosted execution");
            return exec;
        });

        SubmissionRequest req = new SubmissionRequest();
        req.setProblemId(10L);
        req.setLanguage("java");
        req.setSourceCode("class Solution {}");
        realSubmissionService.submitForContest(req, "alice_dev", cb);
        assertTrue(callbackCalled[0]);
    }

    private record MethodSpec(String name, Class<?>[] params, String expectedTableToken) {
    }
}
