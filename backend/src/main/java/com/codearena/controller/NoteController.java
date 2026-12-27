package com.codearena.controller;

import com.codearena.dto.NoteRequest;
import com.codearena.dto.NoteResponse;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.NoteService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * NoteController
 *
 * Manages private per-student notes tied to coding problems.
 * Strictly requires ROLE_STUDENT and derives identity exclusively from SecurityContext.
 */
@RestController
@RequestMapping("/api/student/notes")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @GetMapping
    public ResponseEntity<List<NoteResponse>> getAllNotes(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(noteService.getAllNotes(authentication.getName()));
    }

    @GetMapping("/{problemId}")
    public ResponseEntity<NoteResponse> getNote(
            Authentication authentication,
            @PathVariable Long problemId
    ) {
        requireStudent(authentication);
        return noteService.getNote(authentication.getName(), problemId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/{problemId}")
    public ResponseEntity<NoteResponse> saveNote(
            Authentication authentication,
            @PathVariable Long problemId,
            @Valid @RequestBody NoteRequest request
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(noteService.saveNote(authentication.getName(), problemId, request));
    }

    @DeleteMapping("/{problemId}")
    public ResponseEntity<Void> deleteNote(
            Authentication authentication,
            @PathVariable Long problemId
    ) {
        requireStudent(authentication);
        noteService.deleteNote(authentication.getName(), problemId);
        return ResponseEntity.noContent().build();
    }

    private void requireStudent(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can manage personal notes.");
        }
    }
}
