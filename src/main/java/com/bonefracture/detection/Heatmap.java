package com.bonefracture.detection;

import java.awt.Image;
import java.util.function.Supplier;

public class Heatmap {

    private Supplier<Image> drawing;

    public Heatmap(Image image) {
        this.drawing = () -> image;
    }

    private Heatmap(Supplier<Image> drawing) {
        this.drawing = drawing;
    }

    // drawn only when asked for: a kept result (history, cache) must not hold a whole image
    public static Heatmap drawnWhenAsked(Supplier<Image> drawing) {
        return new Heatmap(drawing);
    }

    public Image getImage() { return drawing.get(); }
}
