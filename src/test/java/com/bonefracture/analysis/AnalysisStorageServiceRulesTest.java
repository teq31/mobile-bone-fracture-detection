package com.bonefracture.analysis;

import com.bonefracture.detection.AnalysisResult;
import com.bonefracture.detection.Detection;
import com.bonefracture.detection.YoloModel;
import com.bonefracture.detection.composite.DetectionGroup;
import com.bonefracture.persistence.AnalysisEntity;
import com.bonefracture.persistence.DetectionEntity;
import com.bonefracture.persistence.UserEntity;
import com.bonefracture.persistence.UserRepository;
import com.bonefracture.service.ModelComparisonService;
import com.bonefracture.user.Role;
import com.bonefracture.xray.BodyPart;
import com.bonefracture.xray.FileFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// the rules of AnalysisStorageService: what is accepted, what is stored, who may read and compare
class AnalysisStorageServiceRulesTest {

    private static final long PATIENT = 1L, DOCTOR = 2L, UNVERIFIED_DOCTOR = 3L, UNKNOWN = 9L;

    private final ModelComparisonService comparison = mock(ModelComparisonService.class);
    private final InMemoryAnalysisHistoryService history = new InMemoryAnalysisHistoryService();
    private AnalysisStorageService storage;

    @BeforeEach
    void setUp() throws IOException {
        UserRepository users = mock(UserRepository.class);
        UserEntity doctor = new UserEntity("Dan", "dan@clinic.com", "hash", Role.DOCTOR);
        doctor.setVerified(true);
        when(users.findById(PATIENT)).thenReturn(Optional.of(new UserEntity("Ion", "ion@mail.com", "hash", Role.PATIENT)));
        when(users.findById(DOCTOR)).thenReturn(Optional.of(doctor));
        when(users.findById(UNVERIFIED_DOCTOR)).thenReturn(Optional.of(new UserEntity("Ana", "ana@clinic.com", "hash", Role.DOCTOR)));
        when(users.findById(UNKNOWN)).thenReturn(Optional.empty());

        AnalysisResult result = new AnalysisResult(new YoloModel("v8", "yolov8.onnx"));
        result.addDetection(new Detection("fracture", 0.9f, new Rectangle(10, 20, 30, 40), null));
        result.addDetection(new Detection("text", 0.5f, null, null));
        XRayAnalysisService analysis = mock(XRayAnalysisService.class);
        when(analysis.analyzeXRay(any(), any(), any())).thenReturn(result);
        when(comparison.compareModels(any())).thenReturn(new DetectionGroup());

        String uploads = Files.createTempDirectory("uploads").toString();
        storage = new AnalysisStorageService(analysis, comparison, history, users, uploads);
    }

    private static MockMultipartFile upload(String name) {
        return new MockMultipartFile("image", name, "application/octet-stream", new byte[]{1, 2, 3});
    }

    @Test
    void anUploadIsRequired() {
        assertThrows(IllegalArgumentException.class, () -> storage.analyze(PATIENT, null, BodyPart.WRIST));
        assertThrows(IllegalArgumentException.class,
                () -> storage.analyze(PATIENT, new MockMultipartFile("image", "x.png", "image/png", new byte[0]), BodyPart.WRIST));
    }

    @Test
    void aBodyPartIsRequired() {
        assertThrows(IllegalArgumentException.class, () -> storage.analyze(PATIENT, upload("x.png"), null));
    }

    @Test
    void onlyKnownImageTypesAreAccepted() {
        assertThrows(IllegalArgumentException.class, () -> storage.analyze(PATIENT, upload("x.gif"), BodyPart.WRIST));
        assertThrows(IllegalArgumentException.class, () -> storage.analyze(PATIENT, upload("xray"), BodyPart.WRIST));
    }

    @Test
    void everyDetectionIsStoredEvenWithoutABox() {
        AnalysisEntity saved = storage.analyze(PATIENT, upload("wrist.png"), BodyPart.WRIST);

        assertEquals(2, saved.getDetections().size());
        DetectionEntity boxed = saved.getDetections().get(0);
        assertEquals(10, boxed.getBoxX());
        assertEquals(40, boxed.getBoxHeight());
        DetectionEntity noBox = saved.getDetections().get(1);
        assertEquals(0, noBox.getBoxWidth());
        assertEquals(new YoloModel("v8", "yolov8.onnx").getName(), saved.getModel());
    }

    @Test
    void jpegAndDicomExtensionsAreRecognised() {
        assertEquals(FileFormat.JPG, storage.analyze(PATIENT, upload("photo.jpeg"), BodyPart.WRIST).getFormat());
        assertEquals(FileFormat.DICOM, storage.analyze(PATIENT, upload("study.dcm"), BodyPart.ELBOW).getFormat());
        assertEquals(FileFormat.DICOM, storage.analyze(PATIENT, upload("study.DICOM"), BodyPart.ANKLE).getFormat());
    }

    @Test
    void aPdfIsRejectedWhilePdfPagesCannotBeRead() {
        // PdfDocument is still a placeholder with 0 pages, so PdfXRayAdapter refuses it
        assertThrows(IllegalArgumentException.class, () -> storage.analyze(PATIENT, upload("scan.pdf"), BodyPart.WRIST));
    }

    @Test
    void anUnknownUserCannotAnalyze() {
        assertThrows(NoSuchElementException.class, () -> storage.analyze(UNKNOWN, upload("wrist.png"), BodyPart.WRIST));
    }

    @Test
    void anUploadThatCannotBeStoredIsReported() {
        MockMultipartFile failing = new MockMultipartFile("image", "wrist.png", "image/png", new byte[]{1}) {
            @Override
            public void transferTo(File dest) throws IOException {
                throw new IOException("disk full");
            }
        };

        assertThrows(UncheckedIOException.class, () -> storage.analyze(PATIENT, failing, BodyPart.WRIST));
    }

    @Test
    void historyHasOnlyTheUsersOwnAnalyses() {
        storage.analyze(PATIENT, upload("a.png"), BodyPart.WRIST);
        storage.analyze(PATIENT, upload("b.png"), BodyPart.WRIST);
        storage.analyze(DOCTOR, upload("c.png"), BodyPart.WRIST);

        assertEquals(2, storage.history(PATIENT).size());
        assertEquals(1, storage.history(DOCTOR).size());
    }

    @Test
    void anotherUsersAnalysisLooksLikeItDoesNotExist() {
        long id = storage.analyze(PATIENT, upload("a.png"), BodyPart.WRIST).getId();

        assertEquals(id, storage.get(PATIENT, id).getId());
        assertThrows(NoSuchElementException.class, () -> storage.get(DOCTOR, id));
        assertThrows(NoSuchElementException.class, () -> storage.get(PATIENT, 999L));
    }

    @Test
    void onlyAVerifiedDoctorComparesModels() {
        long patients = storage.analyze(PATIENT, upload("a.png"), BodyPart.WRIST).getId();
        long unverified = storage.analyze(UNVERIFIED_DOCTOR, upload("b.png"), BodyPart.WRIST).getId();
        long doctors = storage.analyze(DOCTOR, upload("c.png"), BodyPart.WRIST).getId();

        assertThrows(NotAllowedToCompareException.class, () -> storage.compare(PATIENT, patients));
        assertThrows(NotAllowedToCompareException.class, () -> storage.compare(UNVERIFIED_DOCTOR, unverified));
        assertEquals(0, storage.compare(DOCTOR, doctors).getAgreementCount());
        assertSame(comparison, storage.modelComparison());
    }

    @Test
    void comparingForAnUnknownAccountIsRefused() {
        AnalysisEntity orphan = history.save(new AnalysisEntity(UNKNOWN, "a.png", FileFormat.PNG, BodyPart.WRIST, "YOLO"));

        assertThrows(NoSuchElementException.class, () -> storage.compare(UNKNOWN, orphan.getId()));
    }

    @Test
    void theStoredImageIsReadBack() {
        AnalysisEntity saved = storage.analyze(PATIENT, upload("a.png"), BodyPart.WRIST);

        assertArrayEquals(new byte[]{1, 2, 3}, storage.readImage(saved));
    }

    @Test
    void aMissingImageFileIsReported() {
        AnalysisEntity gone = new AnalysisEntity(PATIENT, "does/not/exist.png", FileFormat.PNG, BodyPart.WRIST, "YOLO");

        assertThrows(UncheckedIOException.class, () -> storage.readImage(gone));
    }
}
