package com.bonefracture.practice;

import com.bonefracture.xray.BodyPart;

import java.awt.Rectangle;
import java.util.List;

/**
 * An X-ray to practise on and its answer: the fracture boxes, in the pixels of the image.
 * An empty list means there is no fracture.
 */
public record PracticeCase(String id, String image, BodyPart bodyPart, int width, int height,
                           List<Rectangle> fractures) {

    public PracticeCase {
        fractures = List.copyOf(fractures);
    }
}
