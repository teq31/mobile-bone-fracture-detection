package com.bonefracture.practice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The practice cases shipped with the backend (src/main/resources/practice). A new case with a wrong
 * size, a missing image or a box outside the image fails here, not in front of a student.
 */
class PracticeCaseCatalogTest {

    private final PracticeCaseCatalog catalog = new PracticeCaseCatalog(new ObjectMapper());

    @Test
    void everyCaseMatchesItsImage() throws IOException {
        assertFalse(catalog.all().isEmpty());
        for (PracticeCase practiceCase : catalog.all()) {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(catalog.readImage(practiceCase)));
            assertEquals(image.getWidth(), practiceCase.width(), practiceCase.id());
            assertEquals(image.getHeight(), practiceCase.height(), practiceCase.id());
            Rectangle bounds = new Rectangle(0, 0, image.getWidth(), image.getHeight());
            for (Rectangle fracture : practiceCase.fractures()) {
                assertTrue(bounds.contains(fracture), practiceCase.id());
            }
        }
    }

    @Test
    void idsAreUnique() {
        Set<String> ids = new HashSet<>();
        catalog.all().forEach(practiceCase -> assertTrue(ids.add(practiceCase.id()), practiceCase.id()));
    }

    @Test
    void unknownCaseIsReported() {
        assertEquals("wrist-1", catalog.get("wrist-1").id());
        assertThrows(PracticeCaseNotFoundException.class, () -> catalog.get("missing"));
    }
}
