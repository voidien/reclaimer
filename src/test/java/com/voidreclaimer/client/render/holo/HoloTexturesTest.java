package com.voidreclaimer.client.render.holo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The holo textures' points the renderers draw flat colour from: a new panel texture (an art drop) must keep them. */
class HoloTexturesTest {
    @Test
    void theGlobesMarksSampleAnOpaqueWhiteTexel() throws IOException {
        BufferedImage panel = read("/assets/void_reclaimer/textures/holo/panel.png");
        int x = Math.min(panel.getWidth() - 1, (int) (HoloGlobeRenderer.FLAT_U * panel.getWidth()));
        int y = Math.min(panel.getHeight() - 1, (int) (HoloGlobeRenderer.FLAT_V * panel.getHeight()));
        int argb = panel.getRGB(x, y);
        assertEquals(0xFF, argb >>> 24, "the marks' texel (" + x + ", " + y + ") of panel.png is not opaque");
        assertEquals(0xFFFFFF, argb & 0xFFFFFF, "the marks' texel (" + x + ", " + y + ") of panel.png is not white, so it would tint them");
    }

    private static BufferedImage read(String path) throws IOException {
        try (InputStream in = HoloTexturesTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return ImageIO.read(in);
        }
    }
}
