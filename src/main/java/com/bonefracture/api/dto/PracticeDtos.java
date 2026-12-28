package com.bonefracture.api.dto;

import com.bonefracture.api.dto.AnalysisResponse.BoundingBoxDto;
import com.bonefracture.persistence.PracticeAttemptEntity;
import com.bonefracture.practice.PracticeCase;
import com.bonefracture.practice.Verdict;
import com.bonefracture.xray.BodyPart;

import java.awt.Rectangle;
import java.time.Instant;
import java.util.List;

/**
 * Request and response bodies of /api/practice (docs/api/practice-api.md). Boxes are in the pixels of the original image.
 */
public final class PracticeDtos {

    private PracticeDtos() {
    }

    /** A case to solve. It must never contain the answer. */
    public record CaseResponse(Long caseId, BodyPart bodyPart, String imageUrl) {

        public static CaseResponse from(PracticeCase practiceCase) {
            return new CaseResponse(practiceCase.id(), practiceCase.bodyPart(),
                    "/api/practice/" + practiceCase.id() + "/image");
        }
    }

    /** Either a box or noFracture = true, never both. */
    public record AttemptRequest(boolean noFracture, BoundingBoxDto boundingBox) {

        /** The box of the student, or null for "no fracture". */
        public Rectangle toMark() {
            if (noFracture == (boundingBox != null)) {
                throw new IllegalArgumentException("send either a boundingBox or noFracture = true");
            }
            return boundingBox == null ? null
                    : new Rectangle(boundingBox.x(), boundingBox.y(), boundingBox.width(), boundingBox.height());
        }
    }

    public record AttemptResponse(Long attemptId, Long caseId, float iou, Verdict verdict, boolean fractureExpected,
                                  List<BoundingBoxDto> expected, BoundingBoxDto studentBox) {

        public static AttemptResponse from(PracticeAttemptEntity attempt, PracticeCase practiceCase) {
            return new AttemptResponse(attempt.getId(), attempt.getCaseId(), attempt.getOverlap(),
                    attempt.getVerdict(), !practiceCase.fractures().isEmpty(),
                    practiceCase.fractures().stream().map(PracticeDtos::toBox).toList(),
                    toBox(attempt.getStudentMark()));
        }
    }

    public record AttemptItem(Long attemptId, Long caseId, Verdict verdict, float iou, Instant createdAt) {

        static AttemptItem from(PracticeAttemptEntity attempt) {
            return new AttemptItem(attempt.getId(), attempt.getCaseId(), attempt.getVerdict(),
                    attempt.getOverlap(), attempt.getCreatedAt());
        }
    }

    /** averageIou is 0 when there are no attempts yet. */
    public record ProgressResponse(int total, long correct, double averageIou, List<AttemptItem> attempts) {

        public static ProgressResponse from(List<PracticeAttemptEntity> attempts) {
            double average = attempts.stream().mapToDouble(PracticeAttemptEntity::getOverlap).average().orElse(0);
            long correct = attempts.stream().filter(attempt -> attempt.getVerdict() == Verdict.CORRECT).count();
            return new ProgressResponse(attempts.size(), correct, average,
                    attempts.stream().map(AttemptItem::from).toList());
        }
    }

    private static BoundingBoxDto toBox(Rectangle box) {
        return box == null ? null : new BoundingBoxDto(box.x, box.y, box.width, box.height);
    }
}
