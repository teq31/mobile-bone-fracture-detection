package com.bonefracture.service;

import com.bonefracture.detection.DetectionModel;
import com.bonefracture.detection.ModelRegistry;
import com.bonefracture.detection.composite.AgreementLevel;
import com.bonefracture.detection.composite.AgreementView;
import com.bonefracture.detection.composite.DetectionComponent;
import com.bonefracture.detection.composite.DetectionGroup;
import com.bonefracture.xray.XRayImage;

import java.util.List;

public class ModelComparisonService {

    private final ModelRegistry registry;
    private final AgreementView agreementView;

    public ModelComparisonService(ModelRegistry registry, float minIou) {
        this.registry = registry;
        this.agreementView = new AgreementView(registry, minIou);
    }

    public DetectionGroup compareModels(XRayImage image) {
        return agreementView.buildView(agreementView.runAllModels(image));
    }

    public AgreementLevel getAgreementLevel(DetectionComponent finding) {
        return agreementView.getLevel(finding);
    }

    public int getRegisteredModelCount() {
        return registry.getAllModels().size();
    }

    // in the order they were registered, so each model keeps the same colour in the app
    public List<String> getRegisteredModelNames() {
        return registry.getAllModels().stream().map(DetectionModel::getName).toList();
    }
}
