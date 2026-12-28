package com.bonefracture.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PracticeAttemptRepository extends JpaRepository<PracticeAttemptEntity, Long> {

    /** Newest first, as shown in the app. */
    List<PracticeAttemptEntity> findByStudentIdOrderByCreatedAtDescIdDesc(Long studentId);
}
