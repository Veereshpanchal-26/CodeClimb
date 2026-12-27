package com.codearena.controller;

import com.codearena.dto.ActivityCalendarResponse;
import com.codearena.dto.ChangePasswordRequest;
import com.codearena.dto.StudentDashboardStatsResponse;
import com.codearena.dto.UpdateProfileRequest;
import com.codearena.dto.UserResponse;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.ProfilePhotoStorageService;
import com.codearena.service.StudentService;
import jakarta.validation.Valid;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * StudentController
 * 
 * Exposes protected endpoints for authenticated students.
 * Base path: /api/student
 * 
 * Security:
 * - All endpoints require a valid JWT Bearer token via Spring Security.
 * - Identity is derived solely from the authenticated SecurityContext principal.
 * - Never accepts a student ID parameter to determine profile ownership.
 */
@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    /**
     * Retrieves the profile of the currently authenticated student.
     * 
     * Endpoint: GET /api/student/me
     * Header: Authorization: Bearer <valid_jwt>
     * 
     * @param authentication Injected by Spring Security from the verified JWT
     * @return HTTP 200 with safe UserResponse (no passwords or hashes)
     * @throws InvalidCredentialsException if authentication context is missing
     */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentStudentProfile(Authentication authentication) {
        requireAuthenticated(authentication);

        String username = authentication.getName();
        UserResponse response = studentService.getProfile(username);
        return ResponseEntity.ok(response);
    }

    /**
     * Updates editable profile fields (fullName and email) for the currently authenticated student.
     *
     * Endpoint: PUT /api/student/me
     * Header: Authorization: Bearer <valid_jwt>
     */
    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateCurrentStudentProfile(
            Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        requireAuthenticated(authentication);
        UserResponse response = studentService.updateProfile(authentication.getName(), request);
        return ResponseEntity.ok(response);
    }

    /**
     * Changes the password for the currently authenticated student.
     *
     * Endpoint: PUT /api/student/me/password
     * Header: Authorization: Bearer <valid_jwt>
     */
    @PutMapping("/me/password")
    public ResponseEntity<UserResponse> changeCurrentStudentPassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        requireAuthenticated(authentication);
        UserResponse response = studentService.changePassword(authentication.getName(), request);
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves dashboard statistics for the currently authenticated student.
     * 
     * Endpoint: GET /api/student/dashboard-stats
     * Header: Authorization: Bearer <valid_jwt>
     * 
     * @param authentication Injected by Spring Security from the verified JWT
     * @return HTTP 200 with StudentDashboardStatsResponse
     * @throws InvalidCredentialsException if authentication context is missing
     */
    @GetMapping("/dashboard-stats")
    public ResponseEntity<StudentDashboardStatsResponse> getDashboardStats(Authentication authentication) {
        requireAuthenticated(authentication);

        String username = authentication.getName();
        StudentDashboardStatsResponse response = studentService.getDashboardStatistics(username);
        return ResponseEntity.ok(response);
    }

    /**
     * Retrieves the Coding Activity Calendar for the currently authenticated student.
     *
     * Endpoint: GET /api/student/activity-calendar?year=2026
     */
    @GetMapping("/activity-calendar")
    public ResponseEntity<ActivityCalendarResponse> getActivityCalendar(
            Authentication authentication,
            @RequestParam(value = "year", required = false) Integer year
    ) {
        requireAuthenticated(authentication);
        ActivityCalendarResponse response = studentService.getActivityCalendar(authentication.getName(), year);
        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UserResponse> uploadCurrentStudentPhoto(
            Authentication authentication,
            @RequestPart("file") MultipartFile file
    ) {
        requireAuthenticated(authentication);
        return ResponseEntity.ok(studentService.updateProfilePhoto(authentication.getName(), file));
    }

    @DeleteMapping("/me/photo")
    public ResponseEntity<UserResponse> removeCurrentStudentPhoto(Authentication authentication) {
        requireAuthenticated(authentication);
        return ResponseEntity.ok(studentService.removeProfilePhoto(authentication.getName()));
    }

    @GetMapping("/me/photo")
    public ResponseEntity<byte[]> getCurrentStudentPhoto(Authentication authentication) {
        requireAuthenticated(authentication);
        Optional<ProfilePhotoStorageService.StoredPhoto> photo =
                studentService.getProfilePhoto(authentication.getName());
        if (photo.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        ProfilePhotoStorageService.StoredPhoto storedPhoto = photo.get();
        return ResponseEntity.ok()
                .contentType(storedPhoto.mediaType())
                .cacheControl(CacheControl.noCache().cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(storedPhoto.content());
    }

    private void requireAuthenticated(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can manage their student profile.");
        }
    }
}
