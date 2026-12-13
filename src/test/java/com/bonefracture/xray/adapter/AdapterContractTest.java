package com.bonefracture.xray.adapter;

import com.bonefracture.xray.BodyPart;
import com.bonefracture.xray.FileFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// what every adapter tells about its source, the error paths and the placeholders for the real libraries
class AdapterContractTest {

    private File folder;

    @BeforeEach
    void setUp() throws IOException {
        folder = Files.createTempDirectory("adapters").toFile();
    }

    private File file(String name) throws IOException {
        File file = new File(folder, name);
        Files.write(file.toPath(), new byte[]{1, 2, 3});
        return file;
    }

    // a page count the placeholder cannot give yet
    private static PdfDocument pdfWithPages(File file, int pages) {
        return new PdfDocument(file) {
            @Override
            public int getPageCount() { return pages; }
        };
    }

    @Test
    void eachAdapterReportsTheFormatItReads() throws IOException {
        assertEquals(FileFormat.PNG, new ImageFileAdapter(file("a.png"), FileFormat.PNG).getFormat());
        assertEquals(FileFormat.JPG, new ImageFileAdapter(file("a.jpg"), FileFormat.JPG).getFormat());
        assertEquals(FileFormat.PDF, new PdfXRayAdapter(pdfWithPages(file("a.pdf"), 1)).getFormat());
        assertEquals(FileFormat.DICOM, new DicomXRayAdapter(new DicomFile(file("a.dcm"))).getFormat());
        assertEquals(FileFormat.JPG,
                new CameraXRayAdapter(new CameraCapture(new byte[]{1}, 1, 1), folder.getPath()).getFormat());
    }

    @Test
    void onlyTheCameraAdapterSaysTheXRayWasPhotographed() throws IOException {
        assertTrue(new CameraXRayAdapter(new CameraCapture(new byte[]{1}, 1, 1), folder.getPath()).isTakenWithCamera());
        assertFalse(new ImageFileAdapter(file("a.png"), FileFormat.PNG).isTakenWithCamera());
        assertFalse(new PdfXRayAdapter(pdfWithPages(file("a.pdf"), 1)).isTakenWithCamera());
        assertFalse(new DicomXRayAdapter(new DicomFile(file("a.dcm"))).isTakenWithCamera());
    }

    @Test
    void cameraCaptureKeepsThePhotoAndItsSize() {
        byte[] jpeg = {9, 8, 7};
        CameraCapture capture = new CameraCapture(jpeg, 640, 480);

        assertSame(jpeg, capture.getJpegBytes());
        assertEquals(640, capture.getWidth());
        assertEquals(480, capture.getHeight());
    }

    @Test
    void cameraPhotoThatCannotBeSavedIsReported() {
        File noSuchFolder = new File(folder, "missing/deeper");
        CameraXRayAdapter adapter = new CameraXRayAdapter(new CameraCapture(new byte[]{1, 2}, 1, 1), noSuchFolder.getPath());

        assertThrows(UncheckedIOException.class, () -> adapter.toXRayImage(BodyPart.WRIST));
    }

    @Test
    void pngThatCannotBeSavedIsReported() {
        File target = new File(folder, "missing/out.png");

        assertThrows(UncheckedIOException.class,
                () -> AdapterSupport.savePng(new BufferedImage(2, 2, BufferedImage.TYPE_BYTE_GRAY), target));
    }

    @Test
    void dicomPixelsThatDoNotMatchTheSizeAreRejected() throws IOException {
        DicomFile wrongSize = new DicomFile(file("a.dcm")) {
            @Override public int getRows() { return 2; }
            @Override public int getColumns() { return 2; }
            @Override public short[] readPixelData() { return new short[]{1, 2, 3}; }
        };

        assertThrows(IllegalArgumentException.class, () -> new DicomXRayAdapter(wrongSize).toXRayImage(BodyPart.WRIST));
    }

    @Test
    void dicomWithoutBodyPartNeedsOneChosenByHand() throws IOException {
        DicomFile noBodyPart = new DicomFile(file("a.dcm")) {
            @Override public String getBodyPartExamined() { return " "; }
        };

        assertThrows(IllegalArgumentException.class, () -> new DicomXRayAdapter(noBodyPart).toXRayImage(null));
    }

    @Test
    void placeholderPdfHasNoPagesYet() throws IOException {
        File pdfFile = file("scan.pdf");
        PdfDocument pdf = new PdfDocument(pdfFile);

        assertSame(pdfFile, pdf.getFile());
        assertEquals(0, pdf.getPageCount());
        assertNull(pdf.renderPage(0, 300));
        assertThrows(IllegalArgumentException.class, () -> new PdfXRayAdapter(pdf));
    }

    @Test
    void placeholderDicomHasNoDataYet() throws IOException {
        File dcm = file("study.dcm");
        DicomFile dicom = new DicomFile(dcm);

        assertSame(dcm, dicom.getFile());
        assertNull(dicom.readPixelData());
        assertEquals(0, dicom.getRows());
        assertEquals(0, dicom.getColumns());
        assertNull(dicom.getBodyPartExamined());
        assertNull(dicom.getPatientId());
        assertThrows(IllegalArgumentException.class, () -> new DicomXRayAdapter(dicom).toXRayImage(BodyPart.WRIST));
    }
}
