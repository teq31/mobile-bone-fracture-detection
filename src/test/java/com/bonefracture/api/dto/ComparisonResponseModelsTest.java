package com.bonefracture.api.dto;

import com.bonefracture.detection.AnalysisResult;
import com.bonefracture.detection.Detection;
import com.bonefracture.detection.DetectionModel;
import com.bonefracture.detection.ModelRegistry;
import com.bonefracture.service.ModelComparisonService;
import com.bonefracture.xray.BodyPart;
import com.bonefracture.xray.FileFormat;
import com.bonefracture.xray.XRayImage;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

// the comparison also sends what each model found on its own, so the app can draw every model in its colour
class ComparisonResponseModelsTest {

    // a model that always finds the same detections
    private static DetectionModel model(String name, Detection... detections) {
        return new DetectionModel(name, "test") {
            @Override
            public AnalysisResult detect(XRayImage image) {
                AnalysisResult result = new AnalysisResult(this);
                for (Detection detection : detections) {
                    result.addDetection(detection);
                }
                return result;
            }
        };
    }

    private static Detection fracture(float confidence, Rectangle box) {
        return new Detection("fracture", confidence, box, null);
    }

    private static ComparisonResponse compare(DetectionModel... models) {
        ModelRegistry registry = new ModelRegistry();
        for (DetectionModel model : models) {
            registry.register(model);
        }
        ModelComparisonService service = new ModelComparisonService(registry, 0.5f);
        // the validation aspect wants an image and at least two models
        return ComparisonResponse.from(service.compareModels(new XRayImage("wrist.png", FileFormat.PNG, BodyPart.WRIST, false)), service);
    }

    @Test
    void everyModelIsListedInTheOrderItWasRegistered() {
        ComparisonResponse response = compare(model("YOLO"), model("YOLOv8n"), model("FCE-YOLOv8"));

        assertEquals(List.of("YOLO", "YOLOv8n", "FCE-YOLOv8"),
                response.models().stream().map(ComparisonResponse.ModelResultDto::name).toList());
    }

    @Test
    void eachModelKeepsItsOwnBoxesEvenWhenTheModelsAgree() {
        ComparisonResponse response = compare(
                model("YOLO", fracture(0.9f, new Rectangle(10, 10, 50, 50)), fracture(0.4f, new Rectangle(300, 300, 20, 20))),
                model("YOLOv8n", fracture(0.7f, new Rectangle(12, 11, 50, 48))));

        ComparisonResponse.ModelResultDto yolo = response.models().get(0);
        ComparisonResponse.ModelResultDto small = response.models().get(1);
        assertEquals(2, yolo.detections().size());
        assertEquals(1, small.detections().size());
        assertEquals(12, small.detections().get(0).boundingBox().x());
        assertEquals(0.7f, small.detections().get(0).confidence());
        // the two overlapping boxes are still one finding for the agreement
        assertEquals(2, response.findings().size());
    }

    @Test
    void aModelThatFoundNothingIsListedWithNoDetections() {
        ComparisonResponse response = compare(model("YOLO", fracture(0.9f, new Rectangle(10, 10, 50, 50))), model("RF-DETR"));

        assertTrue(response.models().get(1).detections().isEmpty());
    }

    @Test
    void withoutAComparisonEveryModelIsListedEmpty() {
        ModelRegistry registry = new ModelRegistry();
        registry.register(model("YOLO"));
        registry.register(model("RF-DETR"));

        ComparisonResponse response = ComparisonResponse.from(null, new ModelComparisonService(registry, 0.5f));

        assertEquals(2, response.models().size());
        assertTrue(response.models().get(0).detections().isEmpty());
    }

    @Test
    void aDetectionWithoutABoxHasANullBox() {
        ComparisonResponse response = compare(model("YOLO", fracture(0.6f, null)), model("RF-DETR"));

        assertNull(response.models().get(0).detections().get(0).boundingBox());
    }
}
