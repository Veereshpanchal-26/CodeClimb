package com.codearena.service;

import com.codearena.exception.ProfilePhotoNotFoundException;
import com.codearena.exception.ValidationException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProfilePhotoStorageService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private final Path storageDirectory;

    public ProfilePhotoStorageService(@Value("${codeclimb.profile-photo.storage-dir:uploads/profile-photos}") String storageDirectory) {
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ValidationException("Choose a profile photo to upload.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ValidationException("Profile photos must be 5 MB or smaller.");
        }

        try {
            byte[] content = file.getBytes();
            PhotoFormat format = detectFormat(content);
            String declaredType = file.getContentType();
            if (declaredType != null && !declaredType.equalsIgnoreCase(format.mediaType().toString())) {
                throw new ValidationException("The selected file type does not match its image content.");
            }

            Files.createDirectories(storageDirectory);
            String reference = UUID.randomUUID() + format.extension();
            Path destination = resolveReference(reference);
            Path temporaryFile = Files.createTempFile(storageDirectory, ".profile-photo-", ".tmp");
            try {
                Files.write(temporaryFile, content);
                try {
                    Files.move(temporaryFile, destination, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(temporaryFile, destination);
                }
            } finally {
                Files.deleteIfExists(temporaryFile);
            }
            return reference;
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to store the profile photo.", ex);
        }
    }

    public StoredPhoto read(String reference) {
        Path photoPath = resolveReference(reference);
        try {
            byte[] content = Files.readAllBytes(photoPath);
            PhotoFormat format = detectFormat(content);
            return new StoredPhoto(content, format.mediaType());
        } catch (NoSuchFileException ex) {
            throw new ProfilePhotoNotFoundException();
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read the profile photo.", ex);
        }
    }

    public void delete(String reference) {
        if (reference == null || reference.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolveReference(reference));
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to remove the profile photo.", ex);
        }
    }

    private Path resolveReference(String reference) {
        if (reference == null || !reference.matches("[0-9a-fA-F-]{36}\\.(jpg|png|webp)")) {
            throw new ValidationException("Invalid stored profile photo reference.");
        }
        Path resolvedPath = storageDirectory.resolve(reference).normalize();
        if (!storageDirectory.equals(resolvedPath.getParent())) {
            throw new ValidationException("Invalid stored profile photo reference.");
        }
        return resolvedPath;
    }

    private PhotoFormat detectFormat(byte[] content) {
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xFF
                && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF) {
            return new PhotoFormat(".jpg", MediaType.IMAGE_JPEG);
        }
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89
                && content[1] == 'P'
                && content[2] == 'N'
                && content[3] == 'G'
                && content[4] == 0x0D
                && content[5] == 0x0A
                && content[6] == 0x1A
                && content[7] == 0x0A) {
            return new PhotoFormat(".png", MediaType.IMAGE_PNG);
        }
        if (content.length >= 12
                && content[0] == 'R'
                && content[1] == 'I'
                && content[2] == 'F'
                && content[3] == 'F'
                && content[8] == 'W'
                && content[9] == 'E'
                && content[10] == 'B'
                && content[11] == 'P') {
            return new PhotoFormat(".webp", MediaType.parseMediaType("image/webp"));
        }
        throw new ValidationException("Profile photo must be a valid JPG, PNG, or WEBP image.");
    }

    private record PhotoFormat(String extension, MediaType mediaType) {
    }

    public record StoredPhoto(byte[] content, MediaType mediaType) {
    }
}
