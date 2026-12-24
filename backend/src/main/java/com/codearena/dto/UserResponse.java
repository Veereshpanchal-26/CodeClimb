package com.codearena.dto;

import com.codearena.entity.User;
import java.time.LocalDateTime;

/**
 * UserResponse DTO
 * 
 * Safe representation of a registered user returned to the caller.
 * Deliberately excludes sensitive fields like passwordHash.
 */
public class UserResponse {

    private Long id;
    private String fullName;
    private String email;
    private String username;
    private String role;
    private LocalDateTime createdAt;
    private String profilePhotoUrl;
    private String message;

    public UserResponse() {
    }

    public UserResponse(Long id, String fullName, String email, String username, String role, LocalDateTime createdAt, String message) {
        this(id, fullName, email, username, role, createdAt, null, message);
    }

    public UserResponse(Long id, String fullName, String email, String username, String role, LocalDateTime createdAt, String profilePhotoUrl, String message) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.username = username;
        this.role = role;
        this.createdAt = createdAt;
        this.profilePhotoUrl = profilePhotoUrl;
        this.message = message;
    }

    /**
     * Factory method to convert a User entity into a safe UserResponse DTO.
     */
    public static UserResponse fromEntity(User user, String message) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getUsername(),
                user.getRole(),
                user.getCreatedAt(),
                user.getProfilePhotoPath() == null ? null : "/api/student/me/photo",
                message
        );
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getProfilePhotoUrl() {
        return profilePhotoUrl;
    }

    public void setProfilePhotoUrl(String profilePhotoUrl) {
        this.profilePhotoUrl = profilePhotoUrl;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    @Override
    public String toString() {
        return "UserResponse{" +
                "id=" + id +
                ", fullName='" + fullName + '\'' +
                ", email='" + email + '\'' +
                ", username='" + username + '\'' +
                ", role='" + role + '\'' +
                ", createdAt=" + createdAt +
                ", profilePhotoUrl='" + profilePhotoUrl + '\'' +
                ", message='" + message + '\'' +
                '}';
    }
}
