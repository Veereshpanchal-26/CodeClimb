package com.codearena.service;

import com.codearena.exception.ProfilePhotoNotFoundException;
import com.codearena.exception.ValidationException;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class ProfilePhotoStorageServiceTest {

    @TempDir
    Path tempDirectory;

    private ProfilePhotoStorageService storageService;

    @BeforeEach
    void setUp() {
        storageService = new ProfilePhotoStorageService(tempDirectory.toString());
    }

    @Test
    @DisplayName("Stores validated PNG data using a generated reference and reads it back")
    void storesAndReadsPng() {
        byte[] image = new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3
        };
        MockMultipartFile upload = new MockMultipartFile("file", "../../student.png", "image/png", image);

        String reference = storageService.store(upload);

        assertTrue(reference.matches("[0-9a-fA-F-]{36}\\.png"));
        assertArrayEquals(image, storageService.read(reference).content());
        assertEquals("image/png", storageService.read(reference).mediaType().toString());
    }

    @Test
    @DisplayName("Rejects files that do not contain a supported image signature")
    void rejectsUnsupportedContent() {
        MockMultipartFile upload = new MockMultipartFile("file", "photo.jpg", "image/jpeg", "not an image".getBytes());

        assertThrows(ValidationException.class, () -> storageService.store(upload));
    }

    @Test
    @DisplayName("Rejects an image whose declared MIME type does not match its signature")
    void rejectsMismatchedMimeType() {
        byte[] png = new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };
        MockMultipartFile upload = new MockMultipartFile("file", "photo.webp", "image/webp", png);

        assertThrows(ValidationException.class, () -> storageService.store(upload));
    }

    @Test
    @DisplayName("Rejects uploads larger than 5 MB")
    void rejectsOversizedFile() {
        byte[] oversized = Arrays.copyOf(new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        }, 5 * 1024 * 1024 + 1);
        MockMultipartFile upload = new MockMultipartFile("file", "photo.png", "image/png", oversized);

        assertThrows(ValidationException.class, () -> storageService.store(upload));
    }

    @Test
    @DisplayName("Rejects path traversal in stored photo references")
    void rejectsTraversalReference() {
        assertThrows(ValidationException.class, () -> storageService.read("../../photo.png"));
        assertThrows(ValidationException.class, () -> storageService.delete("..\\photo.png"));
    }

    @Test
    @DisplayName("Deletes a stored photo")
    void deletesStoredPhoto() {
        byte[] image = new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A
        };
        String reference = storageService.store(new MockMultipartFile("file", "photo.png", "image/png", image));

        storageService.delete(reference);

        assertFalse(tempDirectory.resolve(reference).toFile().exists());
    }

    @Test
    @DisplayName("Throws ProfilePhotoNotFoundException without exposing path when file is missing")
    void throwsNotFoundWhenPhotoFileMissing() {
        String missingReference = "123e4567-e89b-12d3-a456-426614174099.png";

        ProfilePhotoNotFoundException ex = assertThrows(
                ProfilePhotoNotFoundException.class,
                () -> storageService.read(missingReference)
        );

        assertEquals("Profile photo was not found.", ex.getMessage());
        assertFalse(ex.getMessage().contains(tempDirectory.toString()));
        assertFalse(ex.getMessage().contains(missingReference));
    }
}
