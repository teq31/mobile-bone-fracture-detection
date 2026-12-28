package com.bonefracture.practice;

import com.bonefracture.persistence.PracticeAttemptEntity;

import java.awt.Rectangle;
import java.util.List;

/**
 * SOA: practice for students. They look for the fracture on an X-ray and get a score.
 */
public interface PracticeService {

    /** One of the cases this student tried the fewest times, so every case comes before one repeats. */
    PracticeCase next(Long studentId);

    PracticeCase getCase(String caseId);

    byte[] readImage(String caseId);

    /** Scores the answer and saves it. mark is null when the student says there is no fracture. */
    PracticeAttemptEntity attempt(Long studentId, String caseId, Rectangle mark);

    /** Newest first. */
    List<PracticeAttemptEntity> history(Long studentId);
}
