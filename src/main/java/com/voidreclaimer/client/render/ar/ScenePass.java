package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArShape;

/**
 * The order a Holo Projector's scene is drawn in: every shape behind blocks, every shape over them, then the text behind and the text over,
 * as the world display's. The shared buffers send what they hold to the screen each time the kind of drawing changes, so a scene costs a few
 * draw calls and not one for each shape beside a text.
 */
public final class ScenePass {
    public static final int COUNT = 4;

    private ScenePass() {}

    /** The pass, from 0 to {@link #COUNT} - 1, that draws {@code shape}. */
    public static int of(ArShape shape) {
        return (shape.form() instanceof ArShape.Text ? 2 : 0) + (shape.through() ? 1 : 0);
    }
}
