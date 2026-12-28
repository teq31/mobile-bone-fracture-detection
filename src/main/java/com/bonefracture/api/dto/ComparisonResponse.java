package com.bonefracture.api.dto;

import com.bonefracture.detection.DetectionModel;
import com.bonefracture.detection.composite.AgreementLevel;
import com.bonefracture.detection.composite.DetectionComponent;
import com.bonefracture.detection.composite.DetectionGroup;
import com.bonefracture.service.ModelComparisonService;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// findings: the boxes the models agree on (Composite); models: what each model found on its own,
// in registration order, so the app draws every model in its own colour
public record ComparisonResponse(int totalModels, List<FindingDto> findings, List<ModelResultDto> models) {

    public static ComparisonResponse from(DetectionGroup view, ModelComparisonService service) {
        Map<String, List<ModelDetectionDto>> byModel = new LinkedHashMap<>();
        for (String name : service.getRegisteredModelNames()) {
            byModel.put(name, new ArrayList<>());
        }
        if (view == null) {
            return new ComparisonResponse(service.getRegisteredModelCount(), List.of(), results(byModel));
        }
        List<FindingDto> findings = view.getChildren().stream()
                .map(child -> FindingDto.from(child, service))
                .toList();
        for (DetectionComponent finding : view.getChildren()) {
            collect(finding, byModel);
        }
        return new ComparisonResponse(service.getRegisteredModelCount(), findings, results(byModel));
    }

    // a leaf is one detection of one model; a group holds the leaves of the models that agree
    private static void collect(DetectionComponent component, Map<String, List<ModelDetectionDto>> byModel) {
        if (component.getChildren().isEmpty()) {
            for (DetectionModel model : component.getModels()) {
                byModel.computeIfAbsent(model.getName(), name -> new ArrayList<>())
                        .add(new ModelDetectionDto(component.getLabel(), component.getConfidence(), boxOf(component)));
            }
            return;
        }
        for (DetectionComponent child : component.getChildren()) {
            collect(child, byModel);
        }
    }

    private static List<ModelResultDto> results(Map<String, List<ModelDetectionDto>> byModel) {
        return byModel.entrySet().stream()
                .map(entry -> new ModelResultDto(entry.getKey(), List.copyOf(entry.getValue())))
                .toList();
    }

    private static AnalysisResponse.BoundingBoxDto boxOf(DetectionComponent component) {
        Rectangle box = component.getBoundingBox();
        return box == null ? null : new AnalysisResponse.BoundingBoxDto(box.x, box.y, box.width, box.height);
    }

    public record ModelResultDto(String name, List<ModelDetectionDto> detections) {
    }

    public record ModelDetectionDto(String label, float confidence, AnalysisResponse.BoundingBoxDto boundingBox) {
    }

    public record FindingDto(String label,
                             float confidence,
                             AnalysisResponse.BoundingBoxDto boundingBox,
                             AgreementLevel agreementLevel,
                             int agreementCount,
                             List<String> models) {

        public static FindingDto from(DetectionComponent finding, ModelComparisonService service) {
            AnalysisResponse.BoundingBoxDto boundingBox = boxOf(finding);
            List<String> modelNames = finding.getModels().stream()
                    .map(DetectionModel::getName)
                    .toList();
            return new FindingDto(
                    finding.getLabel(),
                    finding.getConfidence(),
                    boundingBox,
                    service.getAgreementLevel(finding),
                    finding.getAgreementCount(),
                    modelNames);
        }
    }
}
