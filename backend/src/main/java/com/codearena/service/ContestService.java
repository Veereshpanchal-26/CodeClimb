package com.codearena.service;

import com.codearena.dto.ContestDetailDto;
import com.codearena.dto.ContestLeaderboardEntryDto;
import com.codearena.dto.ContestLeaderboardResponse;
import com.codearena.dto.ContestProblemSummaryDto;
import com.codearena.dto.ContestRegistrationDto;
import com.codearena.dto.ContestRegistrationsResponse;
import com.codearena.dto.ContestRequest;
import com.codearena.dto.ContestSubmissionDto;
import com.codearena.dto.ContestSubmitRequest;
import com.codearena.dto.ContestSubmitResponse;
import com.codearena.dto.ContestSummaryDto;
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
import com.codearena.entity.Submission;
import com.codearena.entity.User;
import com.codearena.exception.ConflictException;
import com.codearena.exception.ContestNotFoundException;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ContestProblemRepository;
import com.codearena.repository.ContestRegistrationRepository;
import com.codearena.repository.ContestRepository;
import com.codearena.repository.ContestSubmissionRepository;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ContestService
 *
 * Implements the complete coding contest lifecycle, registration, submissions, and leaderboard:
 * - All timestamps are stored as UTC LocalDateTime and exposed as ISO-8601 UTC Instants.
 * - Contest effective status is derived deterministically from adminStatus, startTime, endTime, and UTC now.
 * - Contest submissions delegate directly to SubmissionService (hosted Judge0-compatible API, zero local execution).
 * - Admin and Student authorization guards are strictly enforced on every method.
 */
@Service
public class ContestService {

    private final ContestRepository contestRepository;
    private final ContestProblemRepository contestProblemRepository;
    private final ContestRegistrationRepository contestRegistrationRepository;
    private final ContestSubmissionRepository contestSubmissionRepository;
    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;
    private final UserRepository userRepository;
    private final SubmissionService submissionService;

    public ContestService(
            ContestRepository contestRepository,
            ContestProblemRepository contestProblemRepository,
            ContestRegistrationRepository contestRegistrationRepository,
            ContestSubmissionRepository contestSubmissionRepository,
            ProblemRepository problemRepository,
            SubmissionRepository submissionRepository,
            UserRepository userRepository,
            SubmissionService submissionService
    ) {
        this.contestRepository = contestRepository;
        this.contestProblemRepository = contestProblemRepository;
        this.contestRegistrationRepository = contestRegistrationRepository;
        this.contestSubmissionRepository = contestSubmissionRepository;
        this.problemRepository = problemRepository;
        this.submissionRepository = submissionRepository;
        this.userRepository = userRepository;
        this.submissionService = submissionService;
    }

    // -------------------------------------------------------------------------
    // Lifecycle & Time Utilities
    // -------------------------------------------------------------------------

    public static ContestStatus resolveStatus(Contest contest, Instant nowUtc) {
        if (contest == null) {
            return ContestStatus.DRAFT;
        }
        ContestAdminStatus adminStatus = contest.getAdminStatus() == null
                ? ContestAdminStatus.DRAFT
                : contest.getAdminStatus();
        if (adminStatus == ContestAdminStatus.CANCELLED) {
            return ContestStatus.CANCELLED;
        }
        if (adminStatus == ContestAdminStatus.DRAFT) {
            return ContestStatus.DRAFT;
        }
        Instant start = toInstant(contest.getStartTime());
        Instant end = toInstant(contest.getEndTime());
        if (start == null || end == null || nowUtc.isBefore(start)) {
            return ContestStatus.UPCOMING;
        }
        if (!nowUtc.isBefore(end)) {
            return ContestStatus.COMPLETED;
        }
        return ContestStatus.ONGOING;
    }

    static LocalDateTime toUtcLocalDateTime(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    static Instant toInstant(LocalDateTime utcLocalDateTime) {
        return utcLocalDateTime == null ? null : utcLocalDateTime.toInstant(ZoneOffset.UTC);
    }

    // -------------------------------------------------------------------------
    // Admin Operations
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ContestSummaryDto> listAdminContests(String adminUsername) {
        requireAdmin(adminUsername);
        Instant nowUtc = Instant.now();
        List<Contest> contests = contestRepository.findAllByOrderByStartTimeDescIdDesc();
        return contests.stream()
                .map(contest -> toSummaryDto(contest, nowUtc, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public ContestDetailDto getAdminContestDetail(Long contestId, String adminUsername) {
        requireAdmin(adminUsername);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));
        return toDetailDto(contest, Instant.now(), null, true);
    }

    @Transactional
    public ContestDetailDto createContest(ContestRequest request, String adminUsername) {
        User admin = requireAdmin(adminUsername);
        ContestScoringMode scoringMode = validateContestRequest(request, true);

        Contest contest = new Contest();
        applyRequestFields(contest, request, scoringMode);
        contest.setAdminStatus(ContestAdminStatus.DRAFT);
        contest.setCreatedBy(admin.getId());
        Contest saved = contestRepository.save(contest);

        saveContestProblems(saved.getId(), request.problems());
        return toDetailDto(saved, Instant.now(), null, true);
    }

    @Transactional
    public ContestDetailDto updateContest(Long contestId, ContestRequest request, String adminUsername) {
        requireAdmin(adminUsername);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));

        Instant nowUtc = Instant.now();
        ContestStatus effectiveStatus = resolveStatus(contest, nowUtc);
        if (effectiveStatus != ContestStatus.DRAFT && effectiveStatus != ContestStatus.UPCOMING) {
            throw new ConflictException("Contests cannot be edited once they are " + effectiveStatus + ".");
        }

        ContestScoringMode scoringMode = validateContestRequest(request, effectiveStatus == ContestStatus.DRAFT);
        applyRequestFields(contest, request, scoringMode);
        Contest saved = contestRepository.save(contest);

        contestProblemRepository.deleteAllByContestId(saved.getId());
        contestProblemRepository.flush();
        saveContestProblems(saved.getId(), request.problems());
        return toDetailDto(saved, nowUtc, null, true);
    }

    @Transactional
    public ContestDetailDto publishContest(Long contestId, String adminUsername) {
        requireAdmin(adminUsername);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));

        Instant nowUtc = Instant.now();
        if (contest.getAdminStatus() == ContestAdminStatus.CANCELLED) {
            throw new ConflictException("Cancelled contests cannot be published.");
        }
        if (contest.getAdminStatus() == ContestAdminStatus.PUBLISHED) {
            throw new ConflictException("Contest is already published.");
        }
        if (!toInstant(contest.getEndTime()).isAfter(nowUtc)) {
            throw new ValidationException("Cannot publish a contest whose end time has already passed.");
        }
        if (contestProblemRepository.countByContestId(contestId) == 0) {
            throw new ValidationException("Cannot publish a contest without at least one problem.");
        }

        contest.setAdminStatus(ContestAdminStatus.PUBLISHED);
        Contest saved = contestRepository.save(contest);
        return toDetailDto(saved, nowUtc, null, true);
    }

    @Transactional
    public ContestDetailDto cancelContest(Long contestId, String adminUsername) {
        requireAdmin(adminUsername);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));

        Instant nowUtc = Instant.now();
        ContestStatus effectiveStatus = resolveStatus(contest, nowUtc);
        if (effectiveStatus == ContestStatus.COMPLETED) {
            throw new ConflictException("Completed contests cannot be cancelled.");
        }
        if (effectiveStatus == ContestStatus.CANCELLED) {
            throw new ConflictException("Contest is already cancelled.");
        }

        contest.setAdminStatus(ContestAdminStatus.CANCELLED);
        Contest saved = contestRepository.save(contest);
        return toDetailDto(saved, nowUtc, null, true);
    }

    @Transactional(readOnly = true)
    public ContestRegistrationsResponse getAdminRegistrations(Long contestId, String adminUsername) {
        requireAdmin(adminUsername);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));

        List<ContestRegistration> registrations =
                contestRegistrationRepository.findAllByContestIdOrderByRegisteredAtAscIdAsc(contestId);
        List<ContestSubmission> submissions =
                contestSubmissionRepository.findAllByContestIdOrderBySubmittedAtAscIdAsc(contestId);

        Set<Long> studentIds = registrations.stream()
                .map(ContestRegistration::getStudentId)
                .collect(Collectors.toSet());
        Map<Long, User> usersById = studentIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(studentIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        Set<Long> activeParticipants = submissions.stream()
                .map(ContestSubmission::getStudentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<ContestRegistrationDto> dtos = registrations.stream()
                .map(reg -> {
                    User student = usersById.get(reg.getStudentId());
                    return new ContestRegistrationDto(
                            reg.getId(),
                            reg.getContestId(),
                            student != null ? student.getUsername() : "student-" + reg.getStudentId(),
                            student != null ? student.getFullName() : "Unknown Student",
                            toInstant(reg.getRegisteredAt())
                    );
                })
                .toList();

        return new ContestRegistrationsResponse(
                contest.getId(),
                contest.getTitle(),
                registrations.size(),
                activeParticipants.size(),
                submissions.size(),
                dtos
        );
    }

    @Transactional(readOnly = true)
    public ContestLeaderboardResponse getAdminLeaderboard(Long contestId, String adminUsername) {
        requireAdmin(adminUsername);
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));
        return buildLeaderboard(contest, Instant.now(), null);
    }

    // -------------------------------------------------------------------------
    // Student Operations
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ContestSummaryDto> listStudentContests(String studentUsername) {
        User student = requireStudent(studentUsername);
        Instant nowUtc = Instant.now();

        List<Contest> contests = contestRepository
                .findAllByAdminStatusNotOrderByStartTimeDescIdDesc(ContestAdminStatus.DRAFT);
        if (contests.isEmpty()) {
            return List.of();
        }

        Set<Long> registeredContestIds = contestRegistrationRepository.findAllByStudentId(student.getId()).stream()
                .map(ContestRegistration::getContestId)
                .collect(Collectors.toSet());

        return contests.stream()
                .map(contest -> toSummaryDto(
                        contest,
                        nowUtc,
                        registeredContestIds.contains(contest.getId()) ? student.getId() : null,
                        student.getId()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ContestDetailDto getStudentContestDetail(Long contestId, String studentUsername) {
        User student = requireStudent(studentUsername);
        Contest contest = findStudentVisibleContest(contestId);
        return toDetailDto(contest, Instant.now(), student.getId(), false);
    }

    @Transactional
    public ContestDetailDto registerForContest(Long contestId, String studentUsername) {
        User student = requireStudent(studentUsername);
        Contest contest = findStudentVisibleContest(contestId);

        Instant nowUtc = Instant.now();
        ContestStatus effectiveStatus = resolveStatus(contest, nowUtc);
        if (effectiveStatus != ContestStatus.UPCOMING) {
            throw new ConflictException("Registration is only open for upcoming contests.");
        }

        if (!contestRegistrationRepository.existsByContestIdAndStudentId(contestId, student.getId())) {
            contestRegistrationRepository.save(new ContestRegistration(contestId, student.getId()));
        }
        return toDetailDto(contest, nowUtc, student.getId(), false);
    }

    @Transactional
    public ContestDetailDto unregisterFromContest(Long contestId, String studentUsername) {
        User student = requireStudent(studentUsername);
        Contest contest = findStudentVisibleContest(contestId);

        Instant nowUtc = Instant.now();
        ContestStatus effectiveStatus = resolveStatus(contest, nowUtc);
        if (effectiveStatus != ContestStatus.UPCOMING) {
            throw new ConflictException("Cannot unregister once the contest has started or ended.");
        }

        contestRegistrationRepository.deleteByContestIdAndStudentId(contestId, student.getId());
        return toDetailDto(contest, nowUtc, student.getId(), false);
    }

    public ContestSubmitResponse submitContestSolution(
            Long contestId,
            ContestSubmitRequest request,
            String studentUsername
    ) {
        User student = requireStudent(studentUsername);
        Contest contest = findStudentVisibleContest(contestId);

        Instant nowUtc = Instant.now();
        ContestStatus effectiveStatus = resolveStatus(contest, nowUtc);
        if (effectiveStatus != ContestStatus.ONGOING) {
            throw new ConflictException("Submissions are only accepted while the contest is ongoing.");
        }

        if (!contestRegistrationRepository.existsByContestIdAndStudentId(contestId, student.getId())) {
            throw new AccessDeniedException("You must register for this contest before submitting solutions.");
        }

        ContestProblem contestProblem = contestProblemRepository
                .findByContestIdAndProblemId(contestId, request.problemId())
                .orElseThrow(() -> new ValidationException("The selected problem is not part of this contest."));

        // Reuse existing hosted code execution and hidden-test protection pipeline.
        // Link contest_submissions immediately on initial PENDING save so an in-flight
        // contest submission can never leak into practice statistics or double-count.
        SubmissionRequest submissionRequest = new SubmissionRequest();
        submissionRequest.setProblemId(request.problemId());
        submissionRequest.setLanguage(request.language());
        submissionRequest.setSourceCode(request.sourceCode());

        final java.util.concurrent.atomic.AtomicReference<ContestSubmission> linkedRef =
                new java.util.concurrent.atomic.AtomicReference<>();
        final LocalDateTime submittedAtUtc = toUtcLocalDateTime(nowUtc);

        SubmissionResponse submissionResponse = submissionService.submitForContest(
                submissionRequest,
                student.getUsername(),
                createdSubmission -> {
                    ContestSubmission initial = new ContestSubmission();
                    initial.setContestId(contestId);
                    initial.setStudentId(student.getId());
                    initial.setProblemId(request.problemId());
                    initial.setSubmissionId(createdSubmission.getId());
                    initial.setVerdict("PENDING");
                    initial.setPointsAwarded(0);
                    initial.setSubmittedAt(submittedAtUtc);
                    linkedRef.set(contestSubmissionRepository.save(initial));
                }
        );
        if (submissionResponse == null || submissionResponse.getId() == null) {
            throw new IllegalStateException("Submission service did not return a valid submission ID.");
        }

        String verdict = submissionResponse.getStatus() == null ? "UNKNOWN" : submissionResponse.getStatus();
        int pointsAwarded = 0;
        if ("ACCEPTED".equalsIgnoreCase(verdict)) {
            pointsAwarded = contest.getScoringMode() == ContestScoringMode.BINARY
                    ? 1
                    : Math.max(0, contestProblem.getPoints());
        }

        ContestSubmission contestSubmission = linkedRef.get();
        if (contestSubmission == null) {
            contestSubmission = contestSubmissionRepository
                    .findBySubmissionId(submissionResponse.getId())
                    .orElseGet(ContestSubmission::new);
            contestSubmission.setContestId(contestId);
            contestSubmission.setStudentId(student.getId());
            contestSubmission.setProblemId(request.problemId());
            contestSubmission.setSubmissionId(submissionResponse.getId());
            contestSubmission.setSubmittedAt(submittedAtUtc);
        }
        contestSubmission.setVerdict(verdict);
        contestSubmission.setPointsAwarded(pointsAwarded);
        contestSubmissionRepository.save(contestSubmission);

        return new ContestSubmitResponse(
                contestId,
                request.problemId(),
                pointsAwarded,
                nowUtc,
                submissionResponse
        );
    }

    @Transactional(readOnly = true)
    public List<ContestSubmissionDto> getMyContestSubmissions(Long contestId, String studentUsername) {
        User student = requireStudent(studentUsername);
        findStudentVisibleContest(contestId);

        List<ContestSubmission> contestSubmissions = contestSubmissionRepository
                .findAllByContestIdAndStudentIdOrderBySubmittedAtDescIdDesc(contestId, student.getId());
        if (contestSubmissions.isEmpty()) {
            return List.of();
        }

        Set<Long> problemIds = contestSubmissions.stream()
                .map(ContestSubmission::getProblemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Problem> problemsById = problemRepository.findAllById(problemIds).stream()
                .collect(Collectors.toMap(Problem::getId, p -> p, (a, b) -> a));

        Set<Long> submissionIds = contestSubmissions.stream()
                .map(ContestSubmission::getSubmissionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Submission> submissionsById = submissionRepository.findAllById(submissionIds).stream()
                .collect(Collectors.toMap(Submission::getId, s -> s, (a, b) -> a));

        return contestSubmissions.stream()
                .map(cs -> {
                    Problem p = problemsById.get(cs.getProblemId());
                    Submission s = submissionsById.get(cs.getSubmissionId());
                    return new ContestSubmissionDto(
                            cs.getId(),
                            cs.getContestId(),
                            cs.getProblemId(),
                            p != null ? p.getTitle() : "Problem #" + cs.getProblemId(),
                            cs.getSubmissionId(),
                            cs.getVerdict(),
                            cs.getPointsAwarded(),
                            toInstant(cs.getSubmittedAt()),
                            s != null ? s.getLanguage() : null,
                            s != null ? s.getPassedTestCases() : null,
                            s != null ? s.getTotalTestCases() : null,
                            s != null ? s.getExecutionTimeMs() : null,
                            s != null ? s.getMemoryKb() : null
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ContestLeaderboardResponse getStudentLeaderboard(Long contestId, String studentUsername) {
        User student = requireStudent(studentUsername);
        Contest contest = findStudentVisibleContest(contestId);
        return buildLeaderboard(contest, Instant.now(), student.getId());
    }

    // -------------------------------------------------------------------------
    // Internal Helpers
    // -------------------------------------------------------------------------

    private Contest findStudentVisibleContest(Long contestId) {
        Contest contest = contestRepository.findById(contestId)
                .orElseThrow(() -> new ContestNotFoundException(contestId));
        if (contest.getAdminStatus() == ContestAdminStatus.DRAFT) {
            throw new ContestNotFoundException(contestId);
        }
        return contest;
    }

    private ContestScoringMode validateContestRequest(ContestRequest request, boolean requireFutureEnd) {
        if (request == null) {
            throw new ValidationException("Contest request payload is required.");
        }
        Instant nowUtc = Instant.now();
        Instant start = request.startTime();
        Instant end = request.endTime();
        if (start == null || end == null) {
            throw new ValidationException("Contest start time and end time are required.");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("Contest end time must be after start time.");
        }
        if (requireFutureEnd && !end.isAfter(nowUtc)) {
            throw new ValidationException("Contest end time must be in the future.");
        }

        long actualMinutes = Duration.between(start, end).toMinutes();
        if (request.durationMinutes() == null || request.durationMinutes() <= 0) {
            throw new ValidationException("Contest duration must be at least 1 minute.");
        }
        if (actualMinutes != request.durationMinutes()) {
            throw new ValidationException(
                    "Configured duration (" + request.durationMinutes()
                            + " min) must match the time window between start and end ("
                            + actualMinutes + " min)."
            );
        }

        ContestScoringMode scoringMode;
        try {
            scoringMode = ContestScoringMode.valueOf(request.scoringMode().trim().toUpperCase());
        } catch (RuntimeException ex) {
            throw new ValidationException("Scoring mode must be POINTS or BINARY.");
        }

        List<ContestRequest.ContestProblemItemRequest> problems = request.problems();
        if (problems == null || problems.isEmpty()) {
            throw new ValidationException("At least one problem must be selected for the contest.");
        }

        Set<Long> seenProblemIds = new HashSet<>();
        Set<Integer> seenSortOrders = new HashSet<>();
        for (ContestRequest.ContestProblemItemRequest item : problems) {
            if (item == null || item.problemId() == null) {
                throw new ValidationException("Each contest problem entry must include a valid problemId.");
            }
            if (!seenProblemIds.add(item.problemId())) {
                throw new ValidationException("Duplicate problem ID in contest: " + item.problemId());
            }
            if (!seenSortOrders.add(item.sortOrder())) {
                throw new ValidationException("Duplicate problem sort order in contest: " + item.sortOrder());
            }
        }

        List<Problem> existing = problemRepository.findAllById(seenProblemIds);
        if (existing.size() != seenProblemIds.size()) {
            throw new ValidationException("One or more selected problems do not exist.");
        }

        return scoringMode;
    }

    private void applyRequestFields(Contest contest, ContestRequest request, ContestScoringMode scoringMode) {
        contest.setTitle(request.title().trim());
        contest.setDescription(request.description().trim());
        contest.setRules(request.rules() == null || request.rules().isBlank() ? null : request.rules().trim());
        contest.setStartTime(toUtcLocalDateTime(request.startTime()));
        contest.setEndTime(toUtcLocalDateTime(request.endTime()));
        contest.setDurationMinutes(request.durationMinutes());
        contest.setScoringMode(scoringMode);
        contest.setPenaltyMinutes(request.penaltyMinutes() == null ? 10 : request.penaltyMinutes());
    }

    private void saveContestProblems(Long contestId, List<ContestRequest.ContestProblemItemRequest> items) {
        List<ContestProblem> rows = items.stream()
                .map(item -> new ContestProblem(contestId, item.problemId(), item.sortOrder(), item.points()))
                .toList();
        contestProblemRepository.saveAll(rows);
    }

    private ContestSummaryDto toSummaryDto(Contest contest, Instant nowUtc, Long studentId) {
        return toSummaryDto(contest, nowUtc, studentId, studentId);
    }

    private ContestSummaryDto toSummaryDto(Contest contest, Instant nowUtc, Long registeredStudentId, Long viewerStudentId) {
        ContestStatus status = resolveStatus(contest, nowUtc);
        int problemCount = (int) contestProblemRepository.countByContestId(contest.getId());
        long regCount = contestRegistrationRepository.countByContestId(contest.getId());
        long subCount = contestSubmissionRepository.countByContestId(contest.getId());
        boolean registered = registeredStudentId != null;

        Integer userScore = null;
        Integer userSolved = null;
        Integer userRank = null;
        if (registered && viewerStudentId != null && (status == ContestStatus.ONGOING || status == ContestStatus.COMPLETED)) {
            ContestLeaderboardResponse lb = buildLeaderboard(contest, nowUtc, viewerStudentId);
            for (ContestLeaderboardEntryDto entry : lb.entries()) {
                if (entry.currentUser()) {
                    userScore = entry.score();
                    userSolved = entry.solvedCount();
                    userRank = entry.rank();
                    break;
                }
            }
        }

        return new ContestSummaryDto(
                contest.getId(),
                contest.getTitle(),
                contest.getDescription(),
                toInstant(contest.getStartTime()),
                toInstant(contest.getEndTime()),
                contest.getDurationMinutes(),
                contest.getScoringMode().name(),
                contest.getPenaltyMinutes(),
                contest.getAdminStatus().name(),
                status.name(),
                problemCount,
                regCount,
                subCount,
                registered,
                userScore,
                userSolved,
                userRank,
                nowUtc
        );
    }

    private ContestDetailDto toDetailDto(Contest contest, Instant nowUtc, Long viewerStudentId, boolean isAdmin) {
        ContestStatus status = resolveStatus(contest, nowUtc);
        List<ContestProblem> contestProblems =
                contestProblemRepository.findAllByContestIdOrderBySortOrderAscIdAsc(contest.getId());
        long regCount = contestRegistrationRepository.countByContestId(contest.getId());
        long subCount = contestSubmissionRepository.countByContestId(contest.getId());
        boolean registered = viewerStudentId != null
                && contestRegistrationRepository.existsByContestIdAndStudentId(contest.getId(), viewerStudentId);

        // Enforce server-side visibility: UPCOMING contests never reveal problem list to students.
        boolean problemsVisible = isAdmin
                || status == ContestStatus.COMPLETED
                || (status == ContestStatus.ONGOING && registered);
        boolean canSubmit = !isAdmin && status == ContestStatus.ONGOING && registered;

        List<ContestProblemSummaryDto> problemDtos = List.of();
        if (problemsVisible && !contestProblems.isEmpty()) {
            Set<Long> problemIds = contestProblems.stream()
                    .map(ContestProblem::getProblemId)
                    .collect(Collectors.toSet());
            Map<Long, Problem> problemsById = problemRepository.findAllById(problemIds).stream()
                    .collect(Collectors.toMap(Problem::getId, p -> p, (a, b) -> a));

            Map<Long, List<ContestSubmission>> mySubsByProblem = new HashMap<>();
            if (viewerStudentId != null) {
                List<ContestSubmission> mySubs = contestSubmissionRepository
                        .findAllByContestIdAndStudentIdOrderBySubmittedAtDescIdDesc(contest.getId(), viewerStudentId);
                for (ContestSubmission cs : mySubs) {
                    mySubsByProblem.computeIfAbsent(cs.getProblemId(), ignored -> new ArrayList<>()).add(cs);
                }
            }

            problemDtos = contestProblems.stream()
                    .map(cp -> {
                        Problem p = problemsById.get(cp.getProblemId());
                        List<ContestSubmission> pSubs = mySubsByProblem.getOrDefault(cp.getProblemId(), List.of());
                        boolean solved = pSubs.stream().anyMatch(cs -> "ACCEPTED".equalsIgnoreCase(cs.getVerdict()));
                        int pointsEarned = pSubs.stream()
                                .mapToInt(cs -> cs.getPointsAwarded() == null ? 0 : cs.getPointsAwarded())
                                .max()
                                .orElse(0);
                        return new ContestProblemSummaryDto(
                                cp.getProblemId(),
                                cp.getSortOrder(),
                                p != null ? p.getTitle() : "Problem #" + cp.getProblemId(),
                                p != null && p.getDifficulty() != null ? p.getDifficulty().name() : null,
                                p != null ? p.getTopic() : null,
                                contest.getScoringMode() == ContestScoringMode.BINARY ? 1 : cp.getPoints(),
                                solved,
                                pSubs.size(),
                                pointsEarned
                        );
                    })
                    .toList();
        }

        Integer userScore = null;
        Integer userSolved = null;
        Integer userRank = null;
        if (registered && viewerStudentId != null && (status == ContestStatus.ONGOING || status == ContestStatus.COMPLETED)) {
            ContestLeaderboardResponse lb = buildLeaderboard(contest, nowUtc, viewerStudentId);
            for (ContestLeaderboardEntryDto entry : lb.entries()) {
                if (entry.currentUser()) {
                    userScore = entry.score();
                    userSolved = entry.solvedCount();
                    userRank = entry.rank();
                    break;
                }
            }
        }

        return new ContestDetailDto(
                contest.getId(),
                contest.getTitle(),
                contest.getDescription(),
                contest.getRules(),
                toInstant(contest.getStartTime()),
                toInstant(contest.getEndTime()),
                contest.getDurationMinutes(),
                contest.getScoringMode().name(),
                contest.getPenaltyMinutes(),
                contest.getAdminStatus().name(),
                status.name(),
                contestProblems.size(),
                regCount,
                subCount,
                registered,
                problemsVisible,
                canSubmit,
                userScore,
                userSolved,
                userRank,
                nowUtc,
                problemDtos
        );
    }

    ContestLeaderboardResponse buildLeaderboard(Contest contest, Instant nowUtc, Long viewerStudentId) {
        List<ContestProblem> problems =
                contestProblemRepository.findAllByContestIdOrderBySortOrderAscIdAsc(contest.getId());
        List<ContestRegistration> registrations =
                contestRegistrationRepository.findAllByContestIdOrderByRegisteredAtAscIdAsc(contest.getId());
        List<ContestSubmission> submissions =
                contestSubmissionRepository.findAllByContestIdOrderBySubmittedAtAscIdAsc(contest.getId());

        Set<Long> studentIds = new HashSet<>();
        for (ContestRegistration reg : registrations) {
            studentIds.add(reg.getStudentId());
        }
        for (ContestSubmission sub : submissions) {
            studentIds.add(sub.getStudentId());
        }

        Map<Long, User> usersById = studentIds.isEmpty()
                ? Map.of()
                : userRepository.findAllById(studentIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        Map<Long, List<ContestSubmission>> subsByStudent = new HashMap<>();
        for (ContestSubmission sub : submissions) {
            subsByStudent.computeIfAbsent(sub.getStudentId(), ignored -> new ArrayList<>()).add(sub);
        }

        Instant contestStart = toInstant(contest.getStartTime());
        int penaltyPerWrong = contest.getPenaltyMinutes() == null ? 0 : contest.getPenaltyMinutes();

        List<ContestLeaderboardEntryDto> computed = new ArrayList<>(studentIds.size());
        for (Long studentId : studentIds) {
            User student = usersById.get(studentId);
            String username = student != null ? student.getUsername() : "student-" + studentId;
            String fullName = student != null ? student.getFullName() : "Student";
            List<ContestSubmission> mySubs = subsByStudent.getOrDefault(studentId, List.of());

            Map<Long, List<ContestSubmission>> byProblem = new LinkedHashMap<>();
            for (ContestSubmission sub : mySubs) {
                byProblem.computeIfAbsent(sub.getProblemId(), ignored -> new ArrayList<>()).add(sub);
            }

            int totalScore = 0;
            int solvedCount = 0;
            long totalPenalty = 0L;
            Instant lastAcceptedAt = null;
            List<ContestLeaderboardEntryDto.ProblemResultDto> problemResults = new ArrayList<>(problems.size());

            for (ContestProblem cp : problems) {
                List<ContestSubmission> pSubs = byProblem.getOrDefault(cp.getProblemId(), List.of());
                boolean solved = false;
                int pointsEarned = 0;
                int wrongBeforeSolve = 0;
                Instant firstAccepted = null;

                for (ContestSubmission sub : pSubs) {
                    String verdict = sub.getVerdict() == null ? "" : sub.getVerdict().toUpperCase();
                    if ("ACCEPTED".equals(verdict)) {
                        solved = true;
                        firstAccepted = toInstant(sub.getSubmittedAt());
                        pointsEarned = contest.getScoringMode() == ContestScoringMode.BINARY
                                ? 1
                                : Math.max(0, sub.getPointsAwarded() == null ? cp.getPoints() : sub.getPointsAwarded());
                        break;
                    }
                    if (!"PENDING".equals(verdict) && !"RUNNING".equals(verdict)) {
                        wrongBeforeSolve++;
                    }
                }

                if (solved) {
                    solvedCount++;
                    totalScore += pointsEarned;
                    long solveMinutes = (contestStart != null && firstAccepted != null)
                            ? Math.max(0L, Duration.between(contestStart, firstAccepted).toMinutes())
                            : 0L;
                    totalPenalty += solveMinutes + ((long) wrongBeforeSolve * penaltyPerWrong);
                    if (firstAccepted != null && (lastAcceptedAt == null || firstAccepted.isAfter(lastAcceptedAt))) {
                        lastAcceptedAt = firstAccepted;
                    }
                }

                problemResults.add(new ContestLeaderboardEntryDto.ProblemResultDto(
                        cp.getProblemId(),
                        cp.getSortOrder(),
                        solved,
                        pointsEarned,
                        wrongBeforeSolve,
                        firstAccepted
                ));
            }

            computed.add(new ContestLeaderboardEntryDto(
                    0,
                    username,
                    fullName,
                    totalScore,
                    solvedCount,
                    problems.size(),
                    totalPenalty,
                    mySubs.size(),
                    lastAcceptedAt,
                    viewerStudentId != null && viewerStudentId.equals(studentId),
                    problemResults
            ));
        }

        // Deterministic ranking: score DESC, solvedCount DESC, penalty ASC, lastAcceptedAt ASC, username ASC
        computed.sort(Comparator
                .comparingInt(ContestLeaderboardEntryDto::score).reversed()
                .thenComparing(Comparator.comparingInt(ContestLeaderboardEntryDto::solvedCount).reversed())
                .thenComparingLong(ContestLeaderboardEntryDto::penaltyMinutes)
                .thenComparing(ContestLeaderboardEntryDto::lastAcceptedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(ContestLeaderboardEntryDto::username, String.CASE_INSENSITIVE_ORDER));

        List<ContestLeaderboardEntryDto> ranked = new ArrayList<>(computed.size());
        for (int i = 0; i < computed.size(); i++) {
            ContestLeaderboardEntryDto item = computed.get(i);
            ranked.add(new ContestLeaderboardEntryDto(
                    i + 1,
                    item.username(),
                    item.fullName(),
                    item.score(),
                    item.solvedCount(),
                    item.totalProblems(),
                    item.penaltyMinutes(),
                    item.submissionsCount(),
                    item.lastAcceptedAt(),
                    item.currentUser(),
                    item.problemResults()
            ));
        }

        return new ContestLeaderboardResponse(
                contest.getId(),
                contest.getTitle(),
                resolveStatus(contest, nowUtc).name(),
                contest.getScoringMode().name(),
                contest.getPenaltyMinutes(),
                problems.size(),
                ranked.size(),
                nowUtc,
                ranked
        );
    }

    private User requireAdmin(String username) {
        if (username == null || username.isBlank()) {
            throw new InvalidCredentialsException("Invalid authentication principal.");
        }
        User user = userRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Admin account not found."));
        if (!"ADMIN".equalsIgnoreCase(user.getRole())) {
            throw new AccessDeniedException("Only authenticated administrators can manage contests.");
        }
        return user;
    }

    private User requireStudent(String username) {
        if (username == null || username.isBlank()) {
            throw new InvalidCredentialsException("Invalid authentication principal.");
        }
        User user = userRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Student account not found."));
        if (!"STUDENT".equalsIgnoreCase(user.getRole())) {
            throw new AccessDeniedException("Only authenticated students can participate in contests.");
        }
        return user;
    }
}
