package com.bonefracture.practice;

import com.bonefracture.persistence.PracticeAttemptEntity;
import com.bonefracture.persistence.PracticeAttemptRepository;
import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Rectangle;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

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
        Map<String, Long> tries = history(studentId).stream()
                .collect(Collectors.groupingBy(PracticeAttemptEntity::getCaseId, Collectors.counting()));
        long fewest = catalog.all().stream()
                .mapToLong(practiceCase -> tries.getOrDefault(practiceCase.id(), 0L))
                .min()
                .orElseThrow(() -> new IllegalStateException("There are no practice cases"));
        List<PracticeCase> candidates = catalog.all().stream()
                .filter(practiceCase -> tries.getOrDefault(practiceCase.id(), 0L) == fewest)
                .toList();
        return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
    }

    @Override
    public PracticeCase getCase(String caseId) {
        return catalog.get(caseId);
    }

    @Override
    public byte[] readImage(String caseId) {
        return catalog.readImage(catalog.get(caseId));
    }

    @Override
    public PracticeAttemptEntity attempt(Long studentId, String caseId, Rectangle mark) {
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
