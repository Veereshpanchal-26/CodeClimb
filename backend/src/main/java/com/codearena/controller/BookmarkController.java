package com.codearena.controller;

import com.codearena.dto.BookmarkResponse;
import com.codearena.dto.BookmarkStatusResponse;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.service.BookmarkService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * BookmarkController
 *
 * Manages per-student bookmarked problems strictly using the authenticated SecurityContext principal.
 */
@RestController
@RequestMapping("/api/student/bookmarks")
public class BookmarkController {

    private final BookmarkService bookmarkService;

    public BookmarkController(BookmarkService bookmarkService) {
        this.bookmarkService = bookmarkService;
    }

    @PostMapping("/{problemId}")
    public ResponseEntity<BookmarkResponse> addBookmark(
            Authentication authentication,
            @PathVariable Long problemId
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(bookmarkService.addBookmark(authentication.getName(), problemId));
    }

    @DeleteMapping("/{problemId}")
    public ResponseEntity<Void> removeBookmark(
            Authentication authentication,
            @PathVariable Long problemId
    ) {
        requireStudent(authentication);
        bookmarkService.removeBookmark(authentication.getName(), problemId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<List<BookmarkResponse>> getBookmarks(Authentication authentication) {
        requireStudent(authentication);
        return ResponseEntity.ok(bookmarkService.getBookmarks(authentication.getName()));
    }

    @GetMapping("/{problemId}/status")
    public ResponseEntity<BookmarkStatusResponse> getBookmarkStatus(
            Authentication authentication,
            @PathVariable Long problemId
    ) {
        requireStudent(authentication);
        return ResponseEntity.ok(bookmarkService.getBookmarkStatus(authentication.getName(), problemId));
    }

    private void requireStudent(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new InvalidCredentialsException("Authentication required. Please provide a valid Bearer token.");
        }
        boolean isStudent = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority()));
        if (!isStudent) {
            throw new AccessDeniedException("Only authenticated students can manage bookmarked problems.");
        }
    }
}
