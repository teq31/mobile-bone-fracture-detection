package com.bonefracture.practice;

import com.bonefracture.xray.BodyPart;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Rectangle;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/**
 * The practice cases packed in the jar (src/main/resources/practice): cases.json and the images.
 * A new case is one entry in cases.json and one PNG next to it, no code.
 */
@Component
public class PracticeCaseCatalog {

    private static final String FOLDER = "practice/";

    private final List<PracticeCase> cases;

    public PracticeCaseCatalog(ObjectMapper objectMapper) {
        try (InputStream json = new ClassPathResource(FOLDER + "cases.json").getInputStream()) {
            List<CaseJson> entries = objectMapper.readValue(json, new TypeReference<List<CaseJson>>() { });
            this.cases = entries.stream().map(CaseJson::toCase).toList();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the practice cases", e);
        }
    }

    public List<PracticeCase> all() {
        return cases;
    }

    public PracticeCase get(Long caseId) {
        return cases.stream()
                .filter(practiceCase -> practiceCase.id().equals(caseId))
                .findFirst()
                .orElseThrow(() -> new PracticeCaseNotFoundException("Practice case not found: " + caseId));
    }

    public byte[] readImage(PracticeCase practiceCase) {
        try (InputStream image = new ClassPathResource(FOLDER + practiceCase.image()).getInputStream()) {
            return image.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read the image of practice case " + practiceCase.id(), e);
        }
    }

    private record BoxJson(int x, int y, int width, int height) {
    }

    private record CaseJson(Long id, String image, BodyPart bodyPart, int width, int height,
                            List<BoxJson> fractures) {

        PracticeCase toCase() {
            List<Rectangle> boxes = fractures.stream()
                    .map(box -> new Rectangle(box.x(), box.y(), box.width(), box.height()))
                    .toList();
            return new PracticeCase(id, image, bodyPart, width, height, boxes);
        }
    }
}
