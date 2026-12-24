package com.codearena.dto;

/**
 * LoginRequest DTO (Data Transfer Object)
 * 
 * Encapsulates student login credentials submitted to POST /api/auth/login.
 */
public class LoginRequest {

    private String emailOrUsername;
    private String password;

    public LoginRequest() {
    }

    public LoginRequest(String emailOrUsername, String password) {
        this.emailOrUsername = emailOrUsername;
        this.password = password;
    }

    public String getEmailOrUsername() {
        return emailOrUsername;
    }

    public void setEmailOrUsername(String emailOrUsername) {
        this.emailOrUsername = emailOrUsername;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    /**
     * Safe toString() implementation that deliberately omits passwords
     * to prevent credentials from leaking into application logs.
     */
    @Override
    public String toString() {
        return "LoginRequest{" +
                "emailOrUsername='" + emailOrUsername + '\'' +
                ", password=[PROTECTED]" +
                '}';
    }
}

