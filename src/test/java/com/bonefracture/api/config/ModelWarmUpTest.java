package com.bonefracture.api.config;

import com.bonefracture.cache.CacheRegistry;
import com.bonefracture.detection.AnalysisResult;
import com.bonefracture.detection.DetectionModel;
import com.bonefracture.detection.ModelRegistry;
import com.bonefracture.performance.PerformanceMonitor;
import com.bonefracture.xray.XRayImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ModelWarmUpTest {

    @BeforeEach
    void emptyCache() {
        CacheRegistry.clearAll();
    }

    @Test
    void mainModelRunsOnceOnABlankImage() {
        WarmUpModel model = new WarmUpModel(false);
        new ModelWarmUp(registryWith(model)).run(null);

        assertEquals(1, model.calls);
        assertEquals(640, model.width);
        assertFalse(new File(model.path).exists());
    }

    @Test
    void statsOfTheWarmUpAreCleared() {
        PerformanceMonitor.record("warm-up test", 1_000_000, false);
        new ModelWarmUp(registryWith(new WarmUpModel(false))).run(null);

        assertTrue(PerformanceMonitor.get("warm-up test").isEmpty());
    }

    @Test
    void failedWarmUpDoesNotStopTheApp() {
        WarmUpModel model = new WarmUpModel(true);
        assertDoesNotThrow(() -> new ModelWarmUp(registryWith(model)).run(null));
        assertFalse(new File(model.path).exists());
    }

    private static ModelRegistry registryWith(DetectionModel model) {
        model.setMain(true);
        ModelRegistry registry = new ModelRegistry();
        registry.register(model);
        return registry;
    }

    private static class WarmUpModel extends DetectionModel {
        private final boolean fail;
        int calls;
        int width;
        String path;

        WarmUpModel(boolean fail) {
            super("warm-up", fail ? "broken" : "ok");
            this.fail = fail;
        }

        @Override
        public AnalysisResult detect(XRayImage image) {
            calls++;
            path = image.getPath();
            if (fail) {
                throw new IllegalStateException("cannot load the model");
            }
            try {
                BufferedImage picture = ImageIO.read(new File(path));
                width = picture.getWidth();
            } catch (IOException e) {
                fail(e);
            }
            return new AnalysisResult(this);
        }
    }
}
