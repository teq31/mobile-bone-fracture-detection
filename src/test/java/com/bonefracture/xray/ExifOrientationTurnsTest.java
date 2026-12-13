package com.bonefracture.xray;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// the mirrored and turned orientations (2, 4, 5, 7, 8) and EXIF blocks that are broken or say nothing
class ExifOrientationTurnsTest {

    // 200 x 100, left half red, right half blue
    private static BufferedImage redLeftBlueRight() {
        BufferedImage image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 100, 100);
        g.setColor(Color.BLUE);
        g.fillRect(100, 0, 100, 100);
        g.dispose();
        return image;
    }

    private static boolean red(int rgb) {
        return ((rgb >> 16) & 0xFF) > 150 && (rgb & 0xFF) < 100;
    }

    private static BufferedImage uprightOf(int orientation) throws IOException {
        File photo = Files.createTempFile("phone", ".jpg").toFile();
        photo.deleteOnExit();
        Files.write(photo.toPath(), PhonePhoto.jpeg(redLeftBlueRight(), orientation));
        assertTrue(ExifOrientation.makeUpright(photo));
        return ImageIO.read(photo);
    }

    // SOI, an APP1 "Exif" block holding the given TIFF bytes, EOI
    private static byte[] jpegWithExif(byte[] tiff) {
        int length = 2 + 6 + tiff.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(0xD8);
        out.write(0xFF);
        out.write(0xE1);
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes(new byte[]{'E', 'x', 'i', 'f', 0, 0});
        out.writeBytes(tiff);
        out.write(0xFF);
        out.write(0xD9);
        return out.toByteArray();
    }

    @Test
    void mirroredPhotoIsFlippedLeftToRight() throws IOException {
        BufferedImage image = uprightOf(2);

        assertEquals(200, image.getWidth());
        assertFalse(red(image.getRGB(20, 50)));
        assertTrue(red(image.getRGB(180, 50)));
    }

    @Test
    void mirroredUpsideDownPhotoIsFlippedTopToBottom() throws IOException {
        BufferedImage image = uprightOf(4);

        assertEquals(200, image.getWidth());
        assertTrue(red(image.getRGB(20, 50)));
    }

    @Test
    void mirroredAndTurnedPhotoIsTransposed() throws IOException {
        BufferedImage image = uprightOf(5);

        assertEquals(100, image.getWidth());
        assertEquals(200, image.getHeight());
        assertTrue(red(image.getRGB(50, 20)));
        assertFalse(red(image.getRGB(50, 180)));
    }

    @Test
    void transversePhotoHasRedAtTheBottom() throws IOException {
        BufferedImage image = uprightOf(7);

        assertEquals(100, image.getWidth());
        assertTrue(red(image.getRGB(50, 180)));
    }

    @Test
    void photoTurnedCounterclockwiseHasRedAtTheBottom() throws IOException {
        BufferedImage image = uprightOf(8);

        assertEquals(100, image.getWidth());
        assertEquals(200, image.getHeight());
        assertTrue(red(image.getRGB(50, 180)));
        assertFalse(red(image.getRGB(50, 20)));
    }

    @Test
    void anOrientationOutOfRangeMeansUpright() {
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, 9, 0, 0, 0, 0, 0, 0};

        assertEquals(1, ExifOrientation.read(jpegWithExif(tiff)));
    }

    @Test
    void littleEndianExifIsReadToo() {
        byte[] tiff = {'I', 'I', 42, 0, 8, 0, 0, 0, 1, 0, 0x12, 0x01, 3, 0, 1, 0, 0, 0, 6, 0, 0, 0, 0, 0, 0, 0};

        assertEquals(6, ExifOrientation.read(jpegWithExif(tiff)));
    }

    @Test
    void exifWithoutAnOrientationTagMeansUpright() {
        // one entry, tag 0x0110 (camera model), not the orientation
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x10, 0, 2, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0};

        assertEquals(1, ExifOrientation.read(jpegWithExif(tiff)));
    }

    @Test
    void anIfdPointingOutsideTheBlockMeansUpright() {
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0x7F, 0, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0};

        assertEquals(1, ExifOrientation.read(jpegWithExif(tiff)));
    }

    @Test
    void moreEntriesThanTheBlockHoldsAreNotRead() {
        // says 5 entries, holds one that is not the orientation
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 5, 0x01, 0x10, 0, 2, 0, 0, 0, 1, 0, 0, 0, 0};

        assertEquals(1, ExifOrientation.read(jpegWithExif(tiff)));
    }

    @Test
    void imageDataBeforeAnyExifMeansUpright() {
        // SOI then straight to start of scan
        assertEquals(1, ExifOrientation.read(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xDA, 0, 2, 0, 0}));
    }

    @Test
    void aTurnedPhotoThatCannotBeDecodedIsReported() throws IOException {
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0, 0, 0, 0, 0};
        File broken = Files.createTempFile("broken", ".jpg").toFile();
        broken.deleteOnExit();
        Files.write(broken.toPath(), jpegWithExif(tiff));

        // the EXIF says "turn it", but there is no image data to turn
        assertThrows(IOException.class, () -> ExifOrientation.makeUpright(broken));
    }
}
