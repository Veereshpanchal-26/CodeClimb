package com.codearena.service;

import com.codearena.dto.ChangePasswordRequest;
import com.codearena.dto.DifficultyStatsDto;
import com.codearena.dto.RecentSubmissionDto;
import com.codearena.dto.StudentDashboardStatsResponse;
import com.codearena.dto.UpdateProfileRequest;
import com.codearena.dto.UserResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.ProblemDifficulty;
import com.codearena.entity.Submission;
import com.codearena.entity.User;
import com.codearena.exception.DuplicateResourceException;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.SubmissionRepository;
import com.codearena.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * StudentService
 * 
 * Business logic for authenticated student profile and dashboard statistics.
 * Resolves student identity strictly from the verified Spring Security principal.
 */
@Service
public class StudentService {

    private static final Logger log = LoggerFactory.getLogger(StudentService.class);
    private final UserRepository userRepository;
    private final ProfilePhotoStorageService profilePhotoStorageService;
    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;
    private final PasswordEncoder passwordEncoder;

    public StudentService(UserRepository userRepository,
                          ProfilePhotoStorageService profilePhotoStorageService,
                          ProblemRepository problemRepository,
                          SubmissionRepository submissionRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.profilePhotoStorageService = profilePhotoStorageService;
        this.problemRepository = problemRepository;
        this.submissionRepository = submissionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Retrieves the profile of a student by their username.
     * 
     * @param username The authenticated student's username (from SecurityContext)
     * @return UserResponse containing safe student profile data (no passwords/hashes)
     * @throws InvalidCredentialsException if the student record does not exist
     */
    @Transactional(readOnly = true)
    public UserResponse getProfile(String username) {
        if (username == null || username.isBlank()) {
            throw new InvalidCredentialsException("Invalid authentication principal.");
        }

        return UserResponse.fromEntity(findStudent(username), "Student profile retrieved successfully.");
    }

    /**
     * Updates editable profile fields (fullName and email) for the authenticated student.
     * Identity, role, username, passwordHash, createdAt, and profile photo are preserved.
     *
     * @param username Authenticated student's username (from SecurityContext)
     * @param request Validated UpdateProfileRequest DTO
     * @return Updated safe UserResponse DTO
     */
    @Transactional
    public UserResponse updateProfile(String username, UpdateProfileRequest request) {
        if (request == null) {
            throw new ValidationException("Profile update request is required.");
        }

        String fullName = (request.getFullName() != null) ? request.getFullName().trim() : "";
        String email = (request.getEmail() != null) ? request.getEmail().trim() : "";

        if (fullName.isEmpty()) {
            throw new ValidationException("Full name is required.");
        }
        if (fullName.length() > 100) {
            throw new ValidationException("Full name must not exceed 100 characters.");
        }
        if (email.isEmpty()) {
            throw new ValidationException("Email is required.");
        }
        if (email.length() > 150) {
            throw new ValidationException("Email must not exceed 150 characters.");
        }

        User student = findStudent(username);
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, student.getId())) {
            throw new DuplicateResourceException("An account with this email address already exists.");
        }

        student.setFullName(fullName);
        student.setEmail(email);

        User savedStudent = userRepository.save(student);
        return UserResponse.fromEntity(savedStudent, "Student profile updated successfully.");
    }

    /**
     * Changes the password for the authenticated student after verifying the current password
     * and enforcing the same password rules used during registration.
     *
     * @param username Authenticated student's username (from SecurityContext)
     * @param request Validated ChangePasswordRequest DTO
     * @return Safe UserResponse DTO (never exposes password hashes)
     */
    @Transactional
    public UserResponse changePassword(String username, ChangePasswordRequest request) {
        if (request == null) {
            throw new ValidationException("Password change request is required.");
        }
        String currentPassword = request.getCurrentPassword();
        String newPassword = request.getNewPassword();
        String confirmPassword = request.getConfirmPassword();

        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new ValidationException("Current password is required.");
        }
        if (newPassword == null || newPassword.isEmpty()) {
            throw new ValidationException("New password is required.");
        }
        if (newPassword.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters long.");
        }
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            throw new ValidationException("Confirmation password is required.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ValidationException("Passwords do not match.");
        }

        User student = findStudent(username);
        if (!passwordEncoder.matches(currentPassword, student.getPasswordHash())) {
            throw new ValidationException("Current password is incorrect.");
        }
        if (newPassword.equals(currentPassword) || passwordEncoder.matches(newPassword, student.getPasswordHash())) {
            throw new ValidationException("New password must be different from your current password.");
        }

        student.setPasswordHash(passwordEncoder.encode(newPassword));
        User savedStudent = userRepository.save(student);
        return UserResponse.fromEntity(savedStudent, "Password updated successfully.");
    }

    /**
     * Computes comprehensive dashboard statistics for the authenticated student.
     *
     * @param username Authenticated student's username
     * @return StudentDashboardStatsResponse containing problem counts, submission metrics, streak, and recent history
     */
    @Transactional(readOnly = true)
    public StudentDashboardStatsResponse getDashboardStatistics(String username) {
        User student = findStudent(username);
        Long userId = student.getId();

        // 1. Problem catalog counts
        long totalProblems = problemRepository.count();
        long totalEasy = problemRepository.countByDifficulty(ProblemDifficulty.EASY);
        long totalMedium = problemRepository.countByDifficulty(ProblemDifficulty.MEDIUM);
        long totalHard = problemRepository.countByDifficulty(ProblemDifficulty.HARD);

        // 2. Distinct problems solved
        List<Long> solvedProblemIds = submissionRepository.findDistinctSolvedProblemIdsByUserId(userId);
        long distinctProblemsSolved = solvedProblemIds.size();

        // 3. Difficulty breakdown of solved problems
        long easySolved = 0L;
        long mediumSolved = 0L;
        long hardSolved = 0L;
        if (!solvedProblemIds.isEmpty()) {
            List<Problem> solvedProblems = problemRepository.findAllById(solvedProblemIds);
            for (Problem p : solvedProblems) {
                if (p.getDifficulty() == ProblemDifficulty.EASY) {
                    easySolved++;
                } else if (p.getDifficulty() == ProblemDifficulty.MEDIUM) {
                    mediumSolved++;
                } else if (p.getDifficulty() == ProblemDifficulty.HARD) {
                    hardSolved++;
                }
            }
        }
        DifficultyStatsDto difficulty = new DifficultyStatsDto(
                easySolved, totalEasy, mediumSolved, totalMedium, hardSolved, totalHard
        );

        // 4. Submissions metrics
        long totalSubmissions = submissionRepository.countByUserId(userId);
        long acceptedSubmissions = submissionRepository.countByUserIdAndStatus(userId, "ACCEPTED");
        long wrongAnswerSubmissions = submissionRepository.countByUserIdAndStatus(userId, "WRONG_ANSWER");
        long otherErrorSubmissions = submissionRepository.countOtherErrorsByUserId(userId);

        // 5. Success rate (completed submissions only, excluding in-flight PENDING/RUNNING)
        long completedSubmissions = acceptedSubmissions + wrongAnswerSubmissions + otherErrorSubmissions;
        Double successRate = 0.0;
        if (completedSubmissions > 0) {
            double rawRate = ((double) acceptedSubmissions / (double) completedSubmissions) * 100.0;
            successRate = BigDecimal.valueOf(rawRate).setScale(1, RoundingMode.HALF_UP).doubleValue();
        }

        // 6. Current learning streak (consecutive calendar days ending today or yesterday)
        List<LocalDateTime> submissionDates = submissionRepository.findSubmissionDatesByUserId(userId);
        int currentStreakDays = calculateStreak(submissionDates, LocalDate.now());

        // 7. Recent submissions (up to 5)
        List<Submission> recentEntities = submissionRepository.findTop5ByUserIdOrderBySubmittedAtDescIdDesc(userId);
        List<RecentSubmissionDto> recentSubmissions = buildRecentSubmissions(recentEntities);

        return new StudentDashboardStatsResponse(
                totalProblems,
                distinctProblemsSolved,
                totalSubmissions,
                acceptedSubmissions,
                wrongAnswerSubmissions,
                otherErrorSubmissions,
                successRate,
                currentStreakDays,
                difficulty,
                recentSubmissions
        );
    }

    public UserResponse updateProfilePhoto(String username, MultipartFile photo) {
        User user = findStudent(username);
        String oldReference = user.getProfilePhotoPath();
        String newReference = profilePhotoStorageService.store(photo);
        user.setProfilePhotoPath(newReference);

        try {
            User savedUser = userRepository.save(user);
            deleteOldPhoto(oldReference);
            return UserResponse.fromEntity(savedUser, "Profile photo updated successfully.");
        } catch (RuntimeException ex) {
            try {
                profilePhotoStorageService.delete(newReference);
            } catch (RuntimeException cleanupException) {
                log.error("Unable to clean up an unreferenced profile photo for student {}", user.getId(), cleanupException);
            }
            throw ex;
        }
    }

    public UserResponse removeProfilePhoto(String username) {
        User user = findStudent(username);
        String oldReference = user.getProfilePhotoPath();
        user.setProfilePhotoPath(null);
        User savedUser = userRepository.save(user);
        deleteOldPhoto(oldReference);
        return UserResponse.fromEntity(savedUser, "Profile photo removed successfully.");
    }

    @Transactional(readOnly = true)
    public Optional<ProfilePhotoStorageService.StoredPhoto> getProfilePhoto(String username) {
        User user = findStudent(username);
        if (user.getProfilePhotoPath() == null) {
            return Optional.empty();
        }
        return Optional.of(profilePhotoStorageService.read(user.getProfilePhotoPath()));
    }

    private User findStudent(String username) {
        if (username == null || username.isBlank()) {
            throw new InvalidCredentialsException("Invalid authentication principal.");
        }
        return userRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Student account not found."));
    }

    private void deleteOldPhoto(String oldReference) {
        if (oldReference == null) {
            return;
        }
        try {
            profilePhotoStorageService.delete(oldReference);
        } catch (RuntimeException ex) {
            log.warn("Unable to remove a superseded profile photo reference {}", oldReference, ex);
        }
    }

    private List<RecentSubmissionDto> buildRecentSubmissions(List<Submission> submissions) {
        if (submissions == null || submissions.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> problemIds = submissions.stream()
                .map(Submission::getProblemId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, Problem> problemMap = problemIds.isEmpty()
                ? Collections.emptyMap()
                : problemRepository.findAllById(problemIds).stream()
                        .collect(Collectors.toMap(Problem::getId, Function.identity(), (p1, p2) -> p1));

        return submissions.stream().map(s -> {
            Problem problem = problemMap.get(s.getProblemId());
            String title = (problem != null && problem.getTitle() != null)
                    ? problem.getTitle()
                    : "Problem #" + s.getProblemId();
            String diff = (problem != null && problem.getDifficulty() != null)
                    ? problem.getDifficulty().name()
                    : "UNKNOWN";

            return new RecentSubmissionDto(
                    s.getId(),
                    s.getProblemId(),
                    title,
                    diff,
                    s.getLanguage(),
                    s.getStatus(),
                    s.getExecutionTimeMs(),
                    s.getMemoryKb(),
                    s.getSubmittedAt()
            );
        }).collect(Collectors.toList());
    }

    int calculateStreak(List<LocalDateTime> submissionDates, LocalDate referenceDate) {
        if (submissionDates == null || submissionDates.isEmpty() || referenceDate == null) {
            return 0;
        }

        Set<LocalDate> dates = submissionDates.stream()
                .filter(Objects::nonNull)
                .map(LocalDateTime::toLocalDate)
                .collect(Collectors.toSet());

        if (dates.isEmpty()) {
            return 0;
        }

        int streak = 0;
        LocalDate cursor;

        if (dates.contains(referenceDate)) {
            streak = 1;
            cursor = referenceDate.minusDays(1);
        } else if (dates.contains(referenceDate.minusDays(1))) {
            streak = 1;
            cursor = referenceDate.minusDays(2);
        } else {
            return 0;
        }

        while (dates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }

        return streak;
    }
}
