package com.bonefracture.practice;

import com.bonefracture.persistence.PracticeAttemptEntity;

import java.awt.Rectangle;
import java.util.List;

/**
 * SOA: practice for students. They look for the fracture on an X-ray and get a score.
 */
public interface PracticeService {

    /** A case the student has not answered yet, or the one answered longest ago when all are done. */
    PracticeCase next(Long studentId);

    PracticeCase getCase(Long caseId);

    byte[] readImage(Long caseId);

    /** Scores the answer and saves it. mark is null when the student says there is no fracture. */
    PracticeAttemptEntity attempt(Long studentId, Long caseId, Rectangle mark);

    /** Newest first. */
    List<PracticeAttemptEntity> history(Long studentId);
}
