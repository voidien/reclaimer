package com.voidreclaimer.client.render.ar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The order a Holo Projector's scene is drawn in ({@code holo-scene-batches}). */
class ScenePassTest {
    private static ArShape shape(ArShape.Form form, boolean through) {
        return new ArShape(form, 0xFFFFFF, 1f, through, false);
    }

    /** What the shared buffers see: a run of the same kind is one draw call, so a scene of labelled boxes costs four and not one a shape. */
    @Test
    void aSceneOfLabelledBoxesIsFourRunsOfOneKind() {
        List<ArShape> scene = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            scene.add(shape(new ArShape.Box(i, 0, 0, 1, 1, 1), i % 2 == 0));
            scene.add(shape(new ArShape.Text(i, 1, 0, "box " + i, 0.25), i % 3 == 0));
        }
        List<String> runs = new ArrayList<>();
        int drawn = 0;
        for (int pass = 0; pass < ScenePass.COUNT; pass++) {
            for (ArShape shape : scene) {
                if (ScenePass.of(shape) == pass) {
                    drawn++;
                    String kind = (shape.form() instanceof ArShape.Text ? "text" : "shape") + (shape.through() ? " over" : " behind");
                    if (runs.isEmpty() || !runs.getLast().equals(kind)) {
                        runs.add(kind);
                    }
                }
            }
        }
        assertEquals(scene.size(), drawn, "each shape is drawn once");
        assertEquals(List.of("shape behind", "shape over", "text behind", "text over"), runs);
    }
}
