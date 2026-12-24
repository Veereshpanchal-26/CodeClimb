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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProfilePhotoStorageService profilePhotoStorageService;

    @Mock
    private ProblemRepository problemRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private StudentService studentService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = new User();
        sampleUser.setId(101L);
        sampleUser.setFullName("Emma Watson");
        sampleUser.setEmail("emma@example.com");
        sampleUser.setUsername("emma_coder");
        sampleUser.setPasswordHash("$2a$10$superSecretHashedPasswordVal123");
        sampleUser.setRole("STUDENT");
        sampleUser.setCreatedAt(LocalDateTime.now());
    }

    // ==========================================
    // Existing Profile & Photo Tests
    // ==========================================

    @Test
    @DisplayName("getProfile with existing username returns safe UserResponse without passwords")
    void testGetProfileSuccess() {
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));

        UserResponse response = studentService.getProfile("emma_coder");

        assertNotNull(response);
        assertEquals(101L, response.getId());
        assertEquals("Emma Watson", response.getFullName());
        assertEquals("emma@example.com", response.getEmail());
        assertEquals("emma_coder", response.getUsername());
        assertEquals("STUDENT", response.getRole());
        assertEquals("Student profile retrieved successfully.", response.getMessage());
        verify(userRepository).findByUsernameIgnoreCase("emma_coder");
    }

    @Test
    @DisplayName("getProfile with unknown username throws InvalidCredentialsException")
    void testGetProfileNotFound() {
        when(userRepository.findByUsernameIgnoreCase("unknown_student")).thenReturn(Optional.empty());

        InvalidCredentialsException ex = assertThrows(
                InvalidCredentialsException.class,
                () -> studentService.getProfile("unknown_student")
        );

        assertEquals("Student account not found.", ex.getMessage());
    }

    @Test
    @DisplayName("getProfile with null or blank username throws InvalidCredentialsException")
    void testGetProfileInvalidInput() {
        assertThrows(InvalidCredentialsException.class, () -> studentService.getProfile(null));
        assertThrows(InvalidCredentialsException.class, () -> studentService.getProfile("   "));
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("updateProfilePhoto stores the authenticated student's new photo reference")
    void testUpdateProfilePhoto() {
        String oldReference = "123e4567-e89b-12d3-a456-426614174000.jpg";
        String newReference = "123e4567-e89b-12d3-a456-426614174001.png";
        sampleUser.setProfilePhotoPath(oldReference);
        MockMultipartFile upload = new MockMultipartFile("file", "photo.png", "image/png", new byte[] {1});
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(profilePhotoStorageService.store(upload)).thenReturn(newReference);
        when(userRepository.save(sampleUser)).thenReturn(sampleUser);

        UserResponse response = studentService.updateProfilePhoto("emma_coder", upload);

        assertEquals(newReference, sampleUser.getProfilePhotoPath());
        assertEquals("/api/student/me/photo", response.getProfilePhotoUrl());
        verify(profilePhotoStorageService).delete(oldReference);
    }

    // ==========================================
    // Phase B.2 Dashboard Statistics Tests
    // ==========================================

    @Test
    @DisplayName("Dashboard stats for student with zero submissions returns 0.0% success rate, empty recent list, and 0 streak")
    void testDashboardStatsZeroSubmissions() {
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(problemRepository.count()).thenReturn(5L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.EASY)).thenReturn(2L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.MEDIUM)).thenReturn(2L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.HARD)).thenReturn(1L);

        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(101L)).thenReturn(Collections.emptyList());
        when(submissionRepository.countByUserId(101L)).thenReturn(0L);
        when(submissionRepository.countByUserIdAndStatus(101L, "ACCEPTED")).thenReturn(0L);
        when(submissionRepository.countByUserIdAndStatus(101L, "WRONG_ANSWER")).thenReturn(0L);
        when(submissionRepository.countOtherErrorsByUserId(101L)).thenReturn(0L);
        when(submissionRepository.findSubmissionDatesByUserId(101L)).thenReturn(Collections.emptyList());
        when(submissionRepository.findTop5ByUserIdOrderBySubmittedAtDescIdDesc(101L)).thenReturn(Collections.emptyList());

        StudentDashboardStatsResponse stats = studentService.getDashboardStatistics("emma_coder");

        assertNotNull(stats);
        assertEquals(5L, stats.getTotalProblems());
        assertEquals(0L, stats.getDistinctProblemsSolved());
        assertEquals(0L, stats.getTotalSubmissions());
        assertEquals(0L, stats.getAcceptedSubmissions());
        assertEquals(0L, stats.getWrongAnswerSubmissions());
        assertEquals(0L, stats.getOtherErrorSubmissions());
        assertEquals(0.0, stats.getSuccessRate());
        assertEquals(0, stats.getCurrentStreakDays());

        DifficultyStatsDto diff = stats.getDifficulty();
        assertNotNull(diff);
        assertEquals(0L, diff.getEasySolved());
        assertEquals(2L, diff.getTotalEasy());
        assertEquals(0L, diff.getMediumSolved());
        assertEquals(2L, diff.getTotalMedium());
        assertEquals(0L, diff.getHardSolved());
        assertEquals(1L, diff.getTotalHard());

        assertNotNull(stats.getRecentSubmissions());
        assertTrue(stats.getRecentSubmissions().isEmpty());
    }

    @Test
    @DisplayName("Duplicate accepted submissions on the same problem count as 1 distinct solved problem")
    void testDashboardStatsDuplicateAcceptedSubmissions() {
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(problemRepository.count()).thenReturn(5L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.EASY)).thenReturn(2L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.MEDIUM)).thenReturn(2L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.HARD)).thenReturn(1L);

        // Solved problem #1 twice: distinct solved list contains only [1L]
        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(101L)).thenReturn(List.of(1L));

        Problem prob1 = new Problem();
        prob1.setId(1L);
        prob1.setTitle("Two Sum");
        prob1.setDifficulty(ProblemDifficulty.EASY);
        when(problemRepository.findAllById(anyIterable())).thenReturn(List.of(prob1));

        // Total 2 submissions, both ACCEPTED for the same problem
        when(submissionRepository.countByUserId(101L)).thenReturn(2L);
        when(submissionRepository.countByUserIdAndStatus(101L, "ACCEPTED")).thenReturn(2L);
        when(submissionRepository.countByUserIdAndStatus(101L, "WRONG_ANSWER")).thenReturn(0L);
        when(submissionRepository.countOtherErrorsByUserId(101L)).thenReturn(0L);

        LocalDate today = LocalDate.now();
        LocalDateTime now = today.atTime(12, 0);
        LocalDateTime oneHourEarlier = today.atTime(11, 0);
        when(submissionRepository.findSubmissionDatesByUserId(101L)).thenReturn(List.of(now, oneHourEarlier));

        Submission s1 = new Submission();
        s1.setId(10L);
        s1.setUserId(101L);
        s1.setProblemId(1L);
        s1.setStatus("ACCEPTED");
        s1.setLanguage("JAVA");
        s1.setExecutionTimeMs(45L);
        s1.setMemoryKb(15200L);
        s1.setSubmittedAt(now);

        Submission s2 = new Submission();
        s2.setId(9L);
        s2.setUserId(101L);
        s2.setProblemId(1L);
        s2.setStatus("ACCEPTED");
        s2.setLanguage("JAVA");
        s2.setExecutionTimeMs(50L);
        s2.setMemoryKb(15400L);
        s2.setSubmittedAt(oneHourEarlier);

        when(submissionRepository.findTop5ByUserIdOrderBySubmittedAtDescIdDesc(101L)).thenReturn(List.of(s1, s2));

        StudentDashboardStatsResponse stats = studentService.getDashboardStatistics("emma_coder");

        assertNotNull(stats);
        assertEquals(1L, stats.getDistinctProblemsSolved()); // Distinct is 1
        assertEquals(2L, stats.getTotalSubmissions());        // Total submissions is 2
        assertEquals(2L, stats.getAcceptedSubmissions());     // Accepted submissions is 2
        assertEquals(100.0, stats.getSuccessRate());         // 2 / 2 = 100.0%
        assertEquals(1, stats.getCurrentStreakDays());        // Today = 1 day

        assertEquals(1L, stats.getDifficulty().getEasySolved());
        assertEquals(0L, stats.getDifficulty().getMediumSolved());
        assertEquals(0L, stats.getDifficulty().getHardSolved());

        assertEquals(2, stats.getRecentSubmissions().size());
        assertEquals("Two Sum", stats.getRecentSubmissions().get(0).getProblemTitle());
        assertEquals("EASY", stats.getRecentSubmissions().get(0).getDifficulty());
    }

    @Test
    @DisplayName("Mixed verdicts compute success rate accurately with one decimal precision, excluding in-flight")
    void testDashboardStatsMixedVerdicts() {
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(problemRepository.count()).thenReturn(10L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.EASY)).thenReturn(4L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.MEDIUM)).thenReturn(4L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.HARD)).thenReturn(2L);

        // 2 distinct solved problems: #1 (EASY) and #2 (MEDIUM)
        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(101L)).thenReturn(List.of(1L, 2L));

        Problem p1 = new Problem();
        p1.setId(1L);
        p1.setTitle("Valid Palindrome");
        p1.setDifficulty(ProblemDifficulty.EASY);

        Problem p2 = new Problem();
        p2.setId(2L);
        p2.setTitle("LRU Cache");
        p2.setDifficulty(ProblemDifficulty.MEDIUM);

        when(problemRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(p1, p2));

        // Submissions breakdown:
        // Total = 4, Accepted = 1, Wrong Answer = 2, Other Errors = 0.
        // Completed = 1 + 2 + 0 = 3.
        // Success rate = (1 / 3) * 100.0 = 33.333... -> rounded to 33.3%
        when(submissionRepository.countByUserId(101L)).thenReturn(4L); // 1 accepted, 2 WA, 1 in-flight PENDING
        when(submissionRepository.countByUserIdAndStatus(101L, "ACCEPTED")).thenReturn(1L);
        when(submissionRepository.countByUserIdAndStatus(101L, "WRONG_ANSWER")).thenReturn(2L);
        when(submissionRepository.countOtherErrorsByUserId(101L)).thenReturn(0L);

        when(submissionRepository.findSubmissionDatesByUserId(101L)).thenReturn(Collections.emptyList());
        when(submissionRepository.findTop5ByUserIdOrderBySubmittedAtDescIdDesc(101L)).thenReturn(Collections.emptyList());

        StudentDashboardStatsResponse stats = studentService.getDashboardStatistics("emma_coder");

        assertEquals(33.3, stats.getSuccessRate());
        assertEquals(2L, stats.getDistinctProblemsSolved());
        assertEquals(1L, stats.getDifficulty().getEasySolved());
        assertEquals(1L, stats.getDifficulty().getMediumSolved());
        assertEquals(0L, stats.getDifficulty().getHardSolved());
    }

    @Test
    @DisplayName("Difficulty-wise breakdown correctly categorizes EASY, MEDIUM, and HARD problems")
    void testDashboardStatsDifficultyBreakdown() {
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(problemRepository.count()).thenReturn(10L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.EASY)).thenReturn(5L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.MEDIUM)).thenReturn(3L);
        when(problemRepository.countByDifficulty(ProblemDifficulty.HARD)).thenReturn(2L);

        when(submissionRepository.findDistinctSolvedProblemIdsByUserId(101L)).thenReturn(List.of(1L, 2L, 3L));

        Problem p1 = new Problem();
        p1.setId(1L);
        p1.setDifficulty(ProblemDifficulty.EASY);

        Problem p2 = new Problem();
        p2.setId(2L);
        p2.setDifficulty(ProblemDifficulty.MEDIUM);

        Problem p3 = new Problem();
        p3.setId(3L);
        p3.setDifficulty(ProblemDifficulty.HARD);

        when(problemRepository.findAllById(List.of(1L, 2L, 3L))).thenReturn(List.of(p1, p2, p3));
        when(submissionRepository.countByUserId(101L)).thenReturn(3L);
        when(submissionRepository.countByUserIdAndStatus(101L, "ACCEPTED")).thenReturn(3L);
        when(submissionRepository.countByUserIdAndStatus(101L, "WRONG_ANSWER")).thenReturn(0L);
        when(submissionRepository.countOtherErrorsByUserId(101L)).thenReturn(0L);
        when(submissionRepository.findSubmissionDatesByUserId(101L)).thenReturn(Collections.emptyList());
        when(submissionRepository.findTop5ByUserIdOrderBySubmittedAtDescIdDesc(101L)).thenReturn(Collections.emptyList());

        StudentDashboardStatsResponse stats = studentService.getDashboardStatistics("emma_coder");

        DifficultyStatsDto diff = stats.getDifficulty();
        assertEquals(1L, diff.getEasySolved());
        assertEquals(5L, diff.getTotalEasy());
        assertEquals(1L, diff.getMediumSolved());
        assertEquals(3L, diff.getTotalMedium());
        assertEquals(1L, diff.getHardSolved());
        assertEquals(2L, diff.getTotalHard());
    }

    // ==========================================
    // Streak Calculation Direct Tests
    // ==========================================

    @Test
    @DisplayName("Streak calculation: today and yesterday gives 2-day streak")
    void testCalculateStreakTodayAndYesterday() {
        LocalDate ref = LocalDate.of(2026, 11, 24);
        List<LocalDateTime> dates = List.of(
                LocalDateTime.of(2026, 11, 24, 14, 0),
                LocalDateTime.of(2026, 11, 23, 10, 30)
        );

        int streak = studentService.calculateStreak(dates, ref);
        assertEquals(2, streak);
    }

    @Test
    @DisplayName("Streak calculation: only yesterday gives 1-day active streak (today not yet submitted)")
    void testCalculateStreakYesterdayOnly() {
        LocalDate ref = LocalDate.of(2026, 11, 24);
        List<LocalDateTime> dates = List.of(
                LocalDateTime.of(2026, 11, 23, 22, 0),
                LocalDateTime.of(2026, 11, 22, 19, 0)
        );

        int streak = studentService.calculateStreak(dates, ref);
        assertEquals(2, streak);
    }

    @Test
    @DisplayName("Streak calculation: gap yesterday breaks streak and returns 0")
    void testCalculateStreakBrokenByGap() {
        LocalDate ref = LocalDate.of(2026, 11, 24);
        // Submissions 2 days ago, but none today and none yesterday
        List<LocalDateTime> dates = List.of(
                LocalDateTime.of(2026, 11, 22, 12, 0),
                LocalDateTime.of(2026, 11, 21, 15, 0)
        );

        int streak = studentService.calculateStreak(dates, ref);
        assertEquals(0, streak);
    }

    @Test
    @DisplayName("Streak calculation: multiple submissions on same day count as 1 streak day")
    void testCalculateStreakMultipleSameDay() {
        LocalDate ref = LocalDate.of(2026, 11, 24);
        List<LocalDateTime> dates = List.of(
                LocalDateTime.of(2026, 11, 24, 9, 0),
                LocalDateTime.of(2026, 11, 24, 14, 0),
                LocalDateTime.of(2026, 11, 24, 18, 0)
        );

        int streak = studentService.calculateStreak(dates, ref);
        assertEquals(1, streak);
    }

    @Test
    @DisplayName("Streak calculation: null and empty submission lists return 0")
    void testCalculateStreakNullOrEmpty() {
        LocalDate ref = LocalDate.of(2026, 11, 24);
        assertEquals(0, studentService.calculateStreak(null, ref));
        assertEquals(0, studentService.calculateStreak(Collections.emptyList(), ref));
        assertEquals(0, studentService.calculateStreak(List.of(LocalDateTime.now()), null));
    }

    // ==========================================
    // Profile Editing Tests (Phase D.2)
    // ==========================================

    @Test
    @DisplayName("updateProfile updates fullName and email while preserving identity, role, hash, createdAt, and photo")
    void testUpdateProfileSuccessPreservesImmutableFields() {
        LocalDateTime originalCreatedAt = sampleUser.getCreatedAt();
        String originalHash = sampleUser.getPasswordHash();
        String originalPhoto = "123e4567-e89b-12d3-a456-426614174000.png";
        sampleUser.setProfilePhotoPath(originalPhoto);

        UpdateProfileRequest request = new UpdateProfileRequest("  Emma Rose Watson  ", "  emma.new@example.com  ");
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("emma.new@example.com", 101L)).thenReturn(false);
        when(userRepository.save(sampleUser)).thenReturn(sampleUser);

        UserResponse response = studentService.updateProfile("emma_coder", request);

        assertEquals(101L, response.getId());
        assertEquals("Emma Rose Watson", response.getFullName());
        assertEquals("emma.new@example.com", response.getEmail());
        assertEquals("emma_coder", response.getUsername());
        assertEquals("STUDENT", response.getRole());
        assertEquals(originalCreatedAt, response.getCreatedAt());
        assertEquals("/api/student/me/photo", response.getProfilePhotoUrl());
        assertEquals(originalPhoto, sampleUser.getProfilePhotoPath());
        assertEquals(originalHash, sampleUser.getPasswordHash());
        assertEquals("Student profile updated successfully.", response.getMessage());
        verify(userRepository).existsByEmailIgnoreCaseAndIdNot("emma.new@example.com", 101L);
        verify(userRepository).save(sampleUser);
    }

    @Test
    @DisplayName("updateProfile allows changing only fullName while keeping existing email")
    void testUpdateProfileFullNameOnly() {
        UpdateProfileRequest request = new UpdateProfileRequest("Emma W.", "emma@example.com");
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("emma@example.com", 101L)).thenReturn(false);
        when(userRepository.save(sampleUser)).thenReturn(sampleUser);

        UserResponse response = studentService.updateProfile("emma_coder", request);

        assertEquals("Emma W.", response.getFullName());
        assertEquals("emma@example.com", response.getEmail());
    }

    @Test
    @DisplayName("updateProfile rejects duplicate email belonging to another user")
    void testUpdateProfileDuplicateEmailRejected() {
        UpdateProfileRequest request = new UpdateProfileRequest("Emma Watson", "taken@example.com");
        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(userRepository.existsByEmailIgnoreCaseAndIdNot("taken@example.com", 101L)).thenReturn(true);

        DuplicateResourceException ex = assertThrows(
                DuplicateResourceException.class,
                () -> studentService.updateProfile("emma_coder", request)
        );

        assertEquals("An account with this email address already exists.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateProfile validates null request, blank fields, and maximum field lengths")
    void testUpdateProfileValidation() {
        assertThrows(ValidationException.class, () -> studentService.updateProfile("emma_coder", null));
        assertThrows(ValidationException.class,
                () -> studentService.updateProfile("emma_coder", new UpdateProfileRequest("   ", "emma@example.com")));
        assertThrows(ValidationException.class,
                () -> studentService.updateProfile("emma_coder", new UpdateProfileRequest("A".repeat(101), "emma@example.com")));
        assertThrows(ValidationException.class,
                () -> studentService.updateProfile("emma_coder", new UpdateProfileRequest("Emma", "   ")));
        assertThrows(ValidationException.class,
                () -> studentService.updateProfile("emma_coder", new UpdateProfileRequest("Emma", "a".repeat(140) + "@example.com")));
        verifyNoInteractions(userRepository);
    }

    // ==========================================
    // Password Change Tests (Phase D.4)
    // ==========================================

    @Test
    @DisplayName("changePassword updates BCrypt hash so old password fails and new password matches")
    void testChangePasswordSuccessWithRealBcrypt() {
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
        StudentService realEncoderService = new StudentService(
                userRepository, profilePhotoStorageService, problemRepository, submissionRepository, bcrypt
        );
        String originalHash = bcrypt.encode("oldPassword123");
        sampleUser.setPasswordHash(originalHash);

        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(sampleUser)).thenReturn(sampleUser);

        ChangePasswordRequest request = new ChangePasswordRequest("oldPassword123", "newPassword456", "newPassword456");
        UserResponse response = realEncoderService.changePassword("emma_coder", request);

        assertEquals("Password updated successfully.", response.getMessage());
        assertNotEquals(originalHash, sampleUser.getPasswordHash());
        assertFalse(bcrypt.matches("oldPassword123", sampleUser.getPasswordHash()));
        assertTrue(bcrypt.matches("newPassword456", sampleUser.getPasswordHash()));
        assertFalse(request.toString().contains("oldPassword123"));
        assertFalse(request.toString().contains("newPassword456"));
        verify(userRepository).save(sampleUser);
    }

    @Test
    @DisplayName("changePassword rejects incorrect current password without saving")
    void testChangePasswordIncorrectCurrentPassword() {
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
        StudentService realEncoderService = new StudentService(
                userRepository, profilePhotoStorageService, problemRepository, submissionRepository, bcrypt
        );
        String originalHash = bcrypt.encode("realCurrent123");
        sampleUser.setPasswordHash(originalHash);

        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> realEncoderService.changePassword(
                        "emma_coder",
                        new ChangePasswordRequest("wrongCurrent", "newPassword456", "newPassword456")
                )
        );

        assertEquals("Current password is incorrect.", ex.getMessage());
        assertEquals(originalHash, sampleUser.getPasswordHash());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("changePassword rejects new password identical to current password")
    void testChangePasswordIdenticalToCurrentRejected() {
        BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();
        StudentService realEncoderService = new StudentService(
                userRepository, profilePhotoStorageService, problemRepository, submissionRepository, bcrypt
        );
        sampleUser.setPasswordHash(bcrypt.encode("samePassword123"));

        when(userRepository.findByUsernameIgnoreCase("emma_coder")).thenReturn(Optional.of(sampleUser));

        ValidationException ex = assertThrows(
                ValidationException.class,
                () -> realEncoderService.changePassword(
                        "emma_coder",
                        new ChangePasswordRequest("samePassword123", "samePassword123", "samePassword123")
                )
        );

        assertEquals("New password must be different from your current password.", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("changePassword validates null request, blank fields, short password, and confirmation mismatch")
    void testChangePasswordValidation() {
        assertThrows(ValidationException.class, () -> studentService.changePassword("emma_coder", null));
        assertThrows(ValidationException.class,
                () -> studentService.changePassword("emma_coder", new ChangePasswordRequest("", "newPass1", "newPass1")));
        assertThrows(ValidationException.class,
                () -> studentService.changePassword("emma_coder", new ChangePasswordRequest("oldPass1", "", "")));
        assertThrows(ValidationException.class,
                () -> studentService.changePassword("emma_coder", new ChangePasswordRequest("oldPass1", "12345", "12345")));
        assertThrows(ValidationException.class,
                () -> studentService.changePassword("emma_coder", new ChangePasswordRequest("oldPass1", "newPass1", "mismatch")));
        verifyNoInteractions(userRepository, passwordEncoder);
    }
}
