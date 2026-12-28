package com.bonefracture.practice;

import com.bonefracture.detection.composite.DetectionGroup;

import java.awt.Rectangle;
import java.time.LocalDateTime;

/**
 * One answer of a student for a practice case: the box drawn around the fracture, or null for
 * "no fracture". The overlap is the IoU with the closest correct box.
 */
public class PracticeAttempt {

    private final PracticeCase practiceCase;
    private final Rectangle studentMark;
    private final float overlap;
    private final LocalDateTime date;

    public PracticeAttempt(PracticeCase practiceCase, Rectangle studentMark) {
        this.practiceCase = practiceCase;
        this.studentMark = studentMark == null ? null : insideImage(practiceCase, studentMark);
        this.overlap = score();
        this.date = LocalDateTime.now();
    }

    private static Rectangle insideImage(PracticeCase practiceCase, Rectangle mark) {
        Rectangle visible = mark.intersection(new Rectangle(0, 0, practiceCase.width(), practiceCase.height()));
        if (mark.isEmpty() || visible.isEmpty()) {
            throw new IllegalArgumentException("the box must have an area inside the image");
        }
        return visible;
    }

    private float score() {
        if (studentMark == null) {
            return practiceCase.fractures().isEmpty() ? 1 : 0;
        }
        float best = 0;
        for (Rectangle fracture : practiceCase.fractures()) {
            best = Math.max(best, DetectionGroup.intersectionOverUnion(studentMark, fracture));
        }
        return best;
    }

    public PracticeCase getPracticeCase() { return practiceCase; }

    public Rectangle getStudentMark() { return studentMark; }

    public float getOverlap() { return overlap; }

    public Verdict getVerdict() { return Verdict.forOverlap(overlap); }

    public LocalDateTime getDate() { return date; }
}
