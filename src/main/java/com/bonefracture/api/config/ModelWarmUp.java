package com.bonefracture.api.config;

import com.bonefracture.detection.DetectionModel;
import com.bonefracture.detection.ModelRegistry;
import com.bonefracture.performance.PerformanceMonitor;
import com.bonefracture.xray.BodyPart;
import com.bonefracture.xray.FileFormat;
import com.bonefracture.xray.XRayImage;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

/**
 * Runs the main model once at startup on a blank image, so the model file is loaded
 * before the first user analysis and not during it.
 */
@Component
public class ModelWarmUp implements ApplicationRunner {

    private static final Logger LOGGER = Logger.getLogger(ModelWarmUp.class.getName());

    private final ModelRegistry modelRegistry;

    public ModelWarmUp(ModelRegistry modelRegistry) {
        this.modelRegistry = modelRegistry;
    }

    @Override
    public void run(ApplicationArguments args) {
        DetectionModel model = modelRegistry.getMainModel();
        Path blank = null;
        try {
            blank = Files.createTempFile("warm-up", ".png");
            ImageIO.write(new BufferedImage(640, 640, BufferedImage.TYPE_BYTE_GRAY), "png", blank.toFile());
            long start = System.nanoTime();
            model.detect(new XRayImage(blank.toString(), FileFormat.PNG, BodyPart.WRIST, false));
            LOGGER.info("model warmed up in " + (System.nanoTime() - start) / 1_000_000 + " ms");
        } catch (IOException | RuntimeException e) {
            LOGGER.warning("model warm-up failed: " + e.getMessage());
        } finally {
            // the stats should show only real analyses
            PerformanceMonitor.reset();
            if (blank != null) {
                blank.toFile().delete();
            }
        }
    }
}
