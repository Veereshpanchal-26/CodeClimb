package com.codearena.service;

import com.codearena.dto.BookmarkResponse;
import com.codearena.dto.BookmarkStatusResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.StudentBookmark;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.StudentBookmarkRepository;
import com.codearena.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookmarkService {

    private final UserRepository userRepository;
    private final ProblemRepository problemRepository;
    private final StudentBookmarkRepository bookmarkRepository;

    public BookmarkService(
            UserRepository userRepository,
            ProblemRepository problemRepository,
            StudentBookmarkRepository bookmarkRepository
    ) {
        this.userRepository = userRepository;
        this.problemRepository = problemRepository;
        this.bookmarkRepository = bookmarkRepository;
    }

    @Transactional
    public BookmarkResponse addBookmark(String authenticatedUsername, Long problemId) {
        User student = requireStudent(authenticatedUsername);
        requireValidProblemId(problemId);

        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));

        Optional<StudentBookmark> existing =
                bookmarkRepository.findByStudentIdAndProblemId(student.getId(), problem.getId());
        if (existing.isPresent()) {
            return BookmarkResponse.from(existing.get(), problem);
        }

        try {
            StudentBookmark saved = bookmarkRepository.saveAndFlush(
                    new StudentBookmark(student.getId(), problem.getId())
            );
            return BookmarkResponse.from(saved, problem);
        } catch (DataIntegrityViolationException ex) {
            StudentBookmark concurrent = bookmarkRepository
                    .findByStudentIdAndProblemId(student.getId(), problem.getId())
                    .orElseThrow(() -> ex);
            return BookmarkResponse.from(concurrent, problem);
        }
    }

    @Transactional
    public void removeBookmark(String authenticatedUsername, Long problemId) {
        User student = requireStudent(authenticatedUsername);
        requireValidProblemId(problemId);
        bookmarkRepository.deleteByStudentIdAndProblemId(student.getId(), problemId);
    }

    @Transactional(readOnly = true)
    public List<BookmarkResponse> getBookmarks(String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        List<StudentBookmark> bookmarks =
                bookmarkRepository.findAllByStudentIdOrderByCreatedAtDescIdDesc(student.getId());
        if (bookmarks.isEmpty()) {
            return List.of();
        }

        List<Long> problemIds = bookmarks.stream()
                .map(StudentBookmark::getProblemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Problem> problemsById = problemRepository.findAllById(problemIds).stream()
                .collect(Collectors.toMap(Problem::getId, problem -> problem, (p1, p2) -> p1));

        return bookmarks.stream()
                .map(bookmark -> {
                    Problem problem = problemsById.get(bookmark.getProblemId());
                    return problem != null ? BookmarkResponse.from(bookmark, problem) : null;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional(readOnly = true)
    public BookmarkStatusResponse getBookmarkStatus(String authenticatedUsername, Long problemId) {
        User student = requireStudent(authenticatedUsername);
        requireValidProblemId(problemId);

        if (!problemRepository.existsById(problemId)) {
            throw new ProblemNotFoundException(problemId);
        }
        boolean bookmarked = bookmarkRepository.existsByStudentIdAndProblemId(student.getId(), problemId);
        return new BookmarkStatusResponse(problemId, bookmarked);
    }

    private User requireStudent(String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidCredentialsException("Authentication is required to manage bookmarks.");
        }
        User student = userRepository.findByUsernameIgnoreCase(authenticatedUsername.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated student account was not found."));
        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new AccessDeniedException("Only authenticated students can manage bookmarked problems.");
        }
        return student;
    }

    private void requireValidProblemId(Long problemId) {
        if (problemId == null || problemId <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
    }
}
