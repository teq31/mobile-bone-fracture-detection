package com.bonefracture.xray;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XRayImageTest {

    private static File nonEmptyFile() throws IOException {
        File file = Files.createTempFile("xray", ".png").toFile();
        Files.write(file.toPath(), new byte[]{1});
        file.deleteOnExit();
        return file;
    }

    @Test
    void aNonEmptyFileWithFormatAndBodyPartIsValid() throws IOException {
        assertTrue(new XRayImage(nonEmptyFile().getPath(), FileFormat.PNG, BodyPart.WRIST, false).validate());
    }

    @Test
    void missingPathFormatOrBodyPartIsNotValid() throws IOException {
        String path = nonEmptyFile().getPath();

        assertFalse(new XRayImage(null, FileFormat.PNG, BodyPart.WRIST, false).validate());
        assertFalse(new XRayImage(" ", FileFormat.PNG, BodyPart.WRIST, false).validate());
        assertFalse(new XRayImage(path, null, BodyPart.WRIST, false).validate());
        assertFalse(new XRayImage(path, FileFormat.PNG, null, false).validate());
    }

    @Test
    void anEmptyFileIsNotValid() throws IOException {
        File empty = Files.createTempFile("empty", ".png").toFile();
        empty.deleteOnExit();

        assertFalse(new XRayImage(empty.getPath(), FileFormat.PNG, BodyPart.WRIST, false).validate());
    }

    @Test
    void theUploadDateIsSetWhenTheImageIsCreated() {
        LocalDateTime before = LocalDateTime.now();
        XRayImage image = new XRayImage("a.png", FileFormat.PNG, BodyPart.WRIST, true);

        assertNotNull(image.getUploadDate());
        assertFalse(image.getUploadDate().isBefore(before));
        assertTrue(image.isTakenWithCamera());
    }
}
