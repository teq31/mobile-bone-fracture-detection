package com.bonefracture.api.dto;

import com.bonefracture.api.dto.AnalysisResponse.BoundingBoxDto;
import com.bonefracture.persistence.PracticeAttemptEntity;
import com.bonefracture.practice.PracticeCase;
import com.bonefracture.practice.Verdict;
import com.bonefracture.xray.BodyPart;

import java.awt.Rectangle;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Request and response bodies of /api/practice. Boxes are in the pixels of the original image.
 */
public final class PracticeDtos {

    private PracticeDtos() {
    }

    /** A case to solve. It must never contain the answer. */
    public record CaseResponse(String caseId, BodyPart bodyPart, String imageUrl, int width, int height) {

        public static CaseResponse from(PracticeCase practiceCase) {
            return new CaseResponse(practiceCase.id(), practiceCase.bodyPart(),
                    "/api/practice/" + practiceCase.id() + "/image", practiceCase.width(), practiceCase.height());
        }
    }

    /** Either a box or noFracture = true, never both. */
    public record AttemptRequest(boolean noFracture, BoundingBoxDto box) {

        /** The box of the student, or null for "no fracture". */
        public Rectangle toMark() {
            if (noFracture == (box != null)) {
                throw new IllegalArgumentException("send either a box or noFracture = true");
            }
            return box == null ? null : new Rectangle(box.x(), box.y(), box.width(), box.height());
        }
    }

    public record AttemptResponse(Long attemptId, String caseId, float iou, Verdict verdict,
                                  BoundingBoxDto studentBox, List<BoundingBoxDto> correctBoxes,
                                  LocalDateTime createdAt) {

        public static AttemptResponse from(PracticeAttemptEntity attempt, PracticeCase practiceCase) {
            return new AttemptResponse(attempt.getId(), attempt.getCaseId(), attempt.getOverlap(),
                    attempt.getVerdict(), toBox(attempt.getStudentMark()),
                    practiceCase.fractures().stream().map(PracticeDtos::toBox).toList(), attempt.getCreatedAt());
        }
    }

    public record AttemptItem(Long attemptId, String caseId, float iou, Verdict verdict,
                              BoundingBoxDto studentBox, LocalDateTime createdAt) {

        static AttemptItem from(PracticeAttemptEntity attempt) {
            return new AttemptItem(attempt.getId(), attempt.getCaseId(), attempt.getOverlap(),
                    attempt.getVerdict(), toBox(attempt.getStudentMark()), attempt.getCreatedAt());
        }
    }

    /** averageIou is 0 when there are no attempts yet. */
    public record AttemptsResponse(int totalAttempts, double averageIou, long correct, long close, long wrong,
                                   List<AttemptItem> items) {

        public static AttemptsResponse from(List<PracticeAttemptEntity> attempts) {
            double average = attempts.stream().mapToDouble(PracticeAttemptEntity::getOverlap).average().orElse(0);
            return new AttemptsResponse(attempts.size(), average, count(attempts, Verdict.CORRECT),
                    count(attempts, Verdict.CLOSE), count(attempts, Verdict.WRONG),
                    attempts.stream().map(AttemptItem::from).toList());
        }

        private static long count(List<PracticeAttemptEntity> attempts, Verdict verdict) {
            return attempts.stream().filter(attempt -> attempt.getVerdict() == verdict).count();
        }
    }

    private static BoundingBoxDto toBox(Rectangle box) {
        return box == null ? null : new BoundingBoxDto(box.x, box.y, box.width, box.height);
    }
}
