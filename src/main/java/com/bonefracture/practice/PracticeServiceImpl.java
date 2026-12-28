package com.bonefracture.practice;

import com.bonefracture.persistence.PracticeAttemptEntity;
import com.bonefracture.persistence.PracticeAttemptRepository;
import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Rectangle;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * SOA: implementation of PracticeService.
 */
@Service
@Transactional
public class PracticeServiceImpl implements PracticeService {

    private final PracticeCaseCatalog catalog;
    private final PracticeAttemptRepository attemptRepository;
    private final UserRepository userRepository;

    public PracticeServiceImpl(PracticeCaseCatalog catalog, PracticeAttemptRepository attemptRepository,
                               UserRepository userRepository) {
        this.catalog = catalog;
        this.attemptRepository = attemptRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PracticeCase next(Long studentId) {
        // newest first, so the first position of a case is its latest answer
        List<Long> answered = history(studentId).stream().map(PracticeAttemptEntity::getCaseId).toList();
        List<PracticeCase> unanswered = catalog.all().stream()
                .filter(practiceCase -> !answered.contains(practiceCase.id()))
                .toList();
        if (!unanswered.isEmpty()) {
            return unanswered.get(ThreadLocalRandom.current().nextInt(unanswered.size()));
        }
        return catalog.all().stream()
                .max(Comparator.comparingInt(practiceCase -> answered.indexOf(practiceCase.id())))
                .orElseThrow(() -> new PracticeCaseNotFoundException("There are no practice cases"));
    }

    @Override
    public PracticeCase getCase(Long caseId) {
        return catalog.get(caseId);
    }

    @Override
    public byte[] readImage(Long caseId) {
        return catalog.readImage(catalog.get(caseId));
    }

    @Override
    public PracticeAttemptEntity attempt(Long studentId, Long caseId, Rectangle mark) {
        PracticeAttempt attempt = new PracticeAttempt(catalog.get(caseId), mark);
        UserEntity student = userRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown user " + studentId));
        return attemptRepository.save(new PracticeAttemptEntity(student, attempt));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PracticeAttemptEntity> history(Long studentId) {
        return attemptRepository.findByStudentIdOrderByCreatedAtDescIdDesc(studentId);
    }
}
