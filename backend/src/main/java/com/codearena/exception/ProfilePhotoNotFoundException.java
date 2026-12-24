package com.codearena.exception;

/**
 * Thrown when a student's database record references a profile photo
 * that is no longer present in storage.
 */
public class ProfilePhotoNotFoundException extends RuntimeException {

    public ProfilePhotoNotFoundException() {
        super("Profile photo was not found.");
    }
}
