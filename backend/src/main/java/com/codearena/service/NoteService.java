package com.codearena.service;

import com.codearena.dto.NoteRequest;
import com.codearena.dto.NoteResponse;
import com.codearena.entity.Problem;
import com.codearena.entity.StudentProblemNote;
import com.codearena.entity.User;
import com.codearena.exception.InvalidCredentialsException;
import com.codearena.exception.ProblemNotFoundException;
import com.codearena.exception.ValidationException;
import com.codearena.repository.ProblemRepository;
import com.codearena.repository.StudentProblemNoteRepository;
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
public class NoteService {

    private final UserRepository userRepository;
    private final ProblemRepository problemRepository;
    private final StudentProblemNoteRepository noteRepository;

    public NoteService(
            UserRepository userRepository,
            ProblemRepository problemRepository,
            StudentProblemNoteRepository noteRepository
    ) {
        this.userRepository = userRepository;
        this.problemRepository = problemRepository;
        this.noteRepository = noteRepository;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> getAllNotes(String authenticatedUsername) {
        User student = requireStudent(authenticatedUsername);
        List<StudentProblemNote> notes =
                noteRepository.findAllByStudentIdOrderByUpdatedAtDescIdDesc(student.getId());
        if (notes.isEmpty()) {
            return List.of();
        }

        List<Long> problemIds = notes.stream()
                .map(StudentProblemNote::getProblemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, Problem> problemsById = problemRepository.findAllById(problemIds).stream()
                .collect(Collectors.toMap(Problem::getId, p -> p, (p1, p2) -> p1));

        return notes.stream()
                .map(note -> {
                    Problem problem = problemsById.get(note.getProblemId());
                    return problem != null ? NoteResponse.from(note, problem) : null;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<NoteResponse> getNote(String authenticatedUsername, Long problemId) {
        User student = requireStudent(authenticatedUsername);
        requireValidProblemId(problemId);

        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));

        return noteRepository.findByStudentIdAndProblemId(student.getId(), problem.getId())
                .map(note -> NoteResponse.from(note, problem));
    }

    @Transactional
    public NoteResponse saveNote(String authenticatedUsername, Long problemId, NoteRequest request) {
        User student = requireStudent(authenticatedUsername);
        requireValidProblemId(problemId);
        String content = validateContent(request);

        Problem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new ProblemNotFoundException(problemId));

        Optional<StudentProblemNote> existing =
                noteRepository.findByStudentIdAndProblemId(student.getId(), problem.getId());
        if (existing.isPresent()) {
            StudentProblemNote note = existing.get();
            note.setContent(content);
            StudentProblemNote saved = noteRepository.saveAndFlush(note);
            return NoteResponse.from(saved, problem);
        }

        try {
            StudentProblemNote created = noteRepository.saveAndFlush(
                    new StudentProblemNote(student.getId(), problem.getId(), content)
            );
            return NoteResponse.from(created, problem);
        } catch (DataIntegrityViolationException ex) {
            StudentProblemNote concurrent = noteRepository
                    .findByStudentIdAndProblemId(student.getId(), problem.getId())
                    .orElseThrow(() -> ex);
            concurrent.setContent(content);
            StudentProblemNote saved = noteRepository.saveAndFlush(concurrent);
            return NoteResponse.from(saved, problem);
        }
    }

    @Transactional
    public void deleteNote(String authenticatedUsername, Long problemId) {
        User student = requireStudent(authenticatedUsername);
        requireValidProblemId(problemId);
        noteRepository.deleteByStudentIdAndProblemId(student.getId(), problemId);
    }

    private String validateContent(NoteRequest request) {
        if (request == null || request.getContent() == null) {
            throw new ValidationException("Note content is required.");
        }
        String content = request.getContent();
        if (content.isBlank()) {
            throw new ValidationException("Note content cannot be empty.");
        }
        if (content.length() > NoteRequest.MAX_CONTENT_LENGTH) {
            throw new ValidationException("Note content must not exceed 20,000 characters.");
        }
        return content;
    }

    private User requireStudent(String authenticatedUsername) {
        if (authenticatedUsername == null || authenticatedUsername.isBlank()) {
            throw new InvalidCredentialsException("Authentication is required to manage personal notes.");
        }
        User student = userRepository.findByUsernameIgnoreCase(authenticatedUsername.trim())
                .orElseThrow(() -> new InvalidCredentialsException("Authenticated student account was not found."));
        if (!"STUDENT".equalsIgnoreCase(student.getRole())) {
            throw new AccessDeniedException("Only authenticated students can manage personal notes.");
        }
        return student;
    }

    private void requireValidProblemId(Long problemId) {
        if (problemId == null || problemId <= 0) {
            throw new ValidationException("Problem ID must be a positive integer.");
        }
    }
}
