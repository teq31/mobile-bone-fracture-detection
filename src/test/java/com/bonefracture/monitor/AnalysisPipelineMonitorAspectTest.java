package com.bonefracture.monitor;

import com.bonefracture.analysis.FractureAnalysisFacade;
import com.bonefracture.analysis.XRayAnalysisService;
import com.bonefracture.detection.FractureDetector;
import com.bonefracture.detection.HeatmapGenerator;
import com.bonefracture.detection.ModelRegistry;
import com.bonefracture.detection.YoloModel;
import com.bonefracture.history.HistoryRepository;
import com.bonefracture.monitor.AnalysisPipelineMonitor.Step;
import com.bonefracture.user.Student;
import com.bonefracture.xray.BodyPart;
import com.bonefracture.xray.FileFormat;
import com.bonefracture.xray.ImagePreprocessor;
import com.bonefracture.xray.adapter.ImageFileAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// real classes only: the aspect is woven into the main code (needs mvn test)
class AnalysisPipelineMonitorAspectTest {

    private final AnalysisPipelineMonitor monitor = AnalysisPipelineMonitorAspect.monitor();
    private final Student student = new Student("Ana Pop", "ana@student.com");
    private XRayAnalysisService service;
    private File folder;

    @BeforeEach
    void setUp() throws IOException {
        monitor.reset();
        folder = Files.createTempDirectory("pipeline-monitor").toFile();
        YoloModel yolo = new YoloModel("v8", "yolov8.onnx");
        yolo.setMain(true);
        ModelRegistry models = new ModelRegistry();
        models.register(yolo);
        service = new FractureAnalysisFacade(new ImagePreprocessor(), models, new FractureDetector(yolo),
                new HeatmapGenerator(), new HistoryRepository());
    }

    @AfterEach
    void tearDown() {
        AnalysisPipelineMonitorAspect.end();
    }

    // a new picture each time, so the cache never answers instead of the model
    private File xrayFile() throws IOException {
        BufferedImage pixels = new BufferedImage(320, 240, BufferedImage.TYPE_BYTE_GRAY);
        pixels.getRaster().setSample(0, 0, 0, (int) (System.nanoTime() % 256));
        pixels.getRaster().setSample(1, 0, 0, (int) (Math.random() * 256));
        File file = File.createTempFile("wrist", ".png", folder);
        ImageIO.write(pixels, "png", file);
        return file;
    }

    @Test
    void aRealAnalysisFollowsThePipeline() throws IOException {
        service.analyzeXRay(student, new ImageFileAdapter(xrayFile(), FileFormat.PNG), BodyPart.WRIST);

        assertEquals(1, monitor.getValidations());
        assertEquals(0, monitor.getViolations());
        assertEquals(MonitorState.OK, monitor.getState());
    }

    @Test
    void everyAnalysisIsCheckedOnItsOwn() throws IOException {
        service.analyzeXRay(student, new ImageFileAdapter(xrayFile(), FileFormat.PNG), BodyPart.WRIST);
        service.analyzeXRay(student, new ImageFileAdapter(xrayFile(), FileFormat.PNG), BodyPart.WRIST);

        assertEquals(2, monitor.getValidations());
    }

    @Test
    void aMissingFileAbortsTheAnalysisWithoutAViolation() {
        ImageFileAdapter missing = new ImageFileAdapter(new File(folder, "missing.png"), FileFormat.PNG);

        assertThrows(IllegalArgumentException.class, () -> service.analyzeXRay(student, missing, BodyPart.WRIST));

        assertEquals(1, monitor.getAborted());
        assertEquals(0, monitor.getViolations());
    }

    @Test
    void historyReadsAreNotAnalyses() {
        service.getHistory(student);

        assertEquals(0, monitor.getValidations());
        assertEquals(0, monitor.getViolations());
    }

    @Test
    void aStepOutOfOrderIsBlocked() {
        AnalysisPipelineMonitorAspect.begin();
        AnalysisPipelineMonitorAspect.step(Step.CONVERT);
        AnalysisPipelineMonitorAspect.step(Step.VALIDATE);

        MonitorViolationException blocked = assertThrows(MonitorViolationException.class,
                () -> AnalysisPipelineMonitorAspect.step(Step.SAVE));

        assertTrue(blocked.getMessage().contains("SAVE"));
        assertEquals(1, monitor.getViolations());
        assertEquals(MonitorState.VIOLATED, monitor.getState());
    }

    @Test
    void theMonitorIsListedInTheRegistry() {
        assertTrue(MonitorRegistry.statuses().stream().anyMatch(s -> s.name().equals("analysis-pipeline")));
    }
}
