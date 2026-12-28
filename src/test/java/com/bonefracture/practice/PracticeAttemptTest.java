package com.bonefracture.practice;

import com.bonefracture.xray.BodyPart;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The score of one attempt: the overlap (IoU) with the correct box and the verdict.
 */
class PracticeAttemptTest {

    private static final Rectangle FRACTURE = new Rectangle(100, 100, 100, 100);

    private static PracticeCase caseWith(Rectangle... fractures) {
        return new PracticeCase("case", "case.png", BodyPart.WRIST, 400, 400, List.of(fractures));
    }

    private static PracticeAttempt attempt(Rectangle mark) {
        return new PracticeAttempt(caseWith(FRACTURE), mark);
    }

    @Test
    void theSameBoxIsCorrect() {
        PracticeAttempt attempt = attempt(new Rectangle(100, 100, 100, 100));

        assertEquals(1f, attempt.getOverlap(), 0.001f);
        assertEquals(Verdict.CORRECT, attempt.getVerdict());
    }

    @Test
    void halfOverlapIsStillCorrect() {
        // inside the fracture, half of its area: IoU = 0.5
        PracticeAttempt attempt = attempt(new Rectangle(100, 100, 50, 100));

        assertEquals(0.5f, attempt.getOverlap(), 0.001f);
        assertEquals(Verdict.CORRECT, attempt.getVerdict());
    }

    @Test
    void smallerOverlapIsClose() {
        PracticeAttempt attempt = attempt(new Rectangle(100, 100, 40, 100));

        assertEquals(0.4f, attempt.getOverlap(), 0.001f);
        assertEquals(Verdict.CLOSE, attempt.getVerdict());
    }

    @Test
    void theLimitsOfTheVerdicts() {
        assertEquals(Verdict.CORRECT, Verdict.forOverlap(0.5f));
        assertEquals(Verdict.CLOSE, Verdict.forOverlap(0.499f));
        assertEquals(Verdict.CLOSE, Verdict.forOverlap(0.3f));
        assertEquals(Verdict.WRONG, Verdict.forOverlap(0.299f));
    }

    @Test
    void aBoxSomewhereElseIsWrong() {
        PracticeAttempt attempt = attempt(new Rectangle(300, 300, 50, 50));

        assertEquals(0f, attempt.getOverlap());
        assertEquals(Verdict.WRONG, attempt.getVerdict());
    }

    @Test
    void withSeveralFracturesTheBestMatchCounts() {
        PracticeAttempt attempt = new PracticeAttempt(
                caseWith(FRACTURE, new Rectangle(250, 250, 50, 50)), new Rectangle(250, 250, 50, 50));

        assertEquals(1f, attempt.getOverlap(), 0.001f);
    }

    @Test
    void sayingNoFractureIsCorrectOnlyWhenThereIsNone() {
        PracticeAttempt right = new PracticeAttempt(caseWith(), null);
        PracticeAttempt missed = attempt(null);

        assertEquals(1f, right.getOverlap());
        assertEquals(Verdict.CORRECT, right.getVerdict());
        assertEquals(0f, missed.getOverlap());
        assertEquals(Verdict.WRONG, missed.getVerdict());
    }

    @Test
    void markingAFractureOnAHealthyXRayIsWrong() {
        assertEquals(Verdict.WRONG, new PracticeAttempt(caseWith(), new Rectangle(10, 10, 20, 20)).getVerdict());
    }

    @Test
    void theBoxIsCutAtTheEdgeOfTheImage() {
        PracticeAttempt attempt = new PracticeAttempt(
                caseWith(new Rectangle(300, 300, 100, 100)), new Rectangle(300, 300, 500, 500));

        assertEquals(new Rectangle(300, 300, 100, 100), attempt.getStudentMark());
        assertEquals(1f, attempt.getOverlap(), 0.001f);
    }

    @Test
    void aBoxOutsideTheImageOrWithoutAreaIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> attempt(new Rectangle(500, 500, 10, 10)));
        assertThrows(IllegalArgumentException.class, () -> attempt(new Rectangle(10, 10, 0, 10)));
    }
}
